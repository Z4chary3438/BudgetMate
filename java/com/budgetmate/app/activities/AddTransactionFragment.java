package com.budgetmate.app.activities;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import com.budgetmate.app.databinding.FragmentAddTransactionBinding;
import com.budgetmate.app.models.Budget;
import com.budgetmate.app.models.Transaction;
import com.budgetmate.app.utils.PinManager;
import com.budgetmate.app.viewmodels.BudgetViewModel;
import com.budgetmate.app.viewmodels.DashboardViewModel;
import com.budgetmate.app.viewmodels.TransactionViewModel;
import java.util.Calendar;
import java.util.List;

public class AddTransactionFragment extends Fragment {

    private FragmentAddTransactionBinding binding;
    private TransactionViewModel transactionViewModel;
    private BudgetViewModel budgetViewModel;
    private String selectedType = "income";
    private double currentBalance = 0;

    private static final double MAX_BALANCE = 1_000_000_000_000.0; // 1 trillion

    // Track whether we've already fetched budgets once so we don't
    // keep re-observing after the first call.
    private boolean budgetCheckDone = false;

    private static final String[] INCOME_CATEGORIES = {
            "Salary", "Investments", "Part Time", "Bonus", "Allowance", "Other"
    };

    private static final String[] EXPENSE_CATEGORIES = {
            "Housing", "Food & Dining", "Transportation", "Education",
            "Health", "Subscriptions", "Utilities", "Shopping", "Other"
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAddTransactionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        transactionViewModel = new ViewModelProvider(this).get(TransactionViewModel.class);
        budgetViewModel      = new ViewModelProvider(this).get(BudgetViewModel.class);
        new ViewModelProvider(this).get(DashboardViewModel.class)
                .getTotalBalance().observe(getViewLifecycleOwner(),
                        b -> currentBalance = (b != null ? b : 0));

        // Back button
        binding.btnBack.setOnClickListener(v -> navigateBack());

        // Type toggle — also refreshes the category spinner
        binding.btnTypeIncome.setOnClickListener(v -> { selectedType = "income";   updateTypeButtons(); updateCategorySpinner(); });
        binding.btnTypeExpense.setOnClickListener(v -> { selectedType = "expense"; updateTypeButtons(); updateCategorySpinner(); });

        if (getArguments() != null) {
            selectedType = getArguments().getString("type", "income");
        }
        updateTypeButtons();
        updateCategorySpinner();

        binding.btnSave.setOnClickListener(v -> saveTransaction());
    }

    /** Swaps the spinner contents to match the currently selected transaction type. */
    private void updateCategorySpinner() {
        String[] cats = "income".equals(selectedType) ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                cats
        );
        catAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerCategory.setAdapter(catAdapter);
    }

    private void saveTransaction() {
        String title     = binding.etTitle.getText().toString().trim();
        String amountStr = binding.etAmount.getText().toString().trim();
        String note      = binding.etNote.getText().toString().trim();
        String category  = binding.spinnerCategory.getSelectedItem().toString();

        if (title.isEmpty())     { binding.etTitle.setError("Please enter a title");   return; }
        if (amountStr.isEmpty()) { binding.etAmount.setError("Please enter an amount"); return; }

        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (NumberFormatException e) {
            binding.etAmount.setError("Invalid amount");
            return;
        }

        if (amount <= 0) { binding.etAmount.setError("Amount must be greater than 0"); return; }

        if (amount > MAX_BALANCE) {
            binding.etAmount.setError("Amount cannot exceed ₱1 trillion");
            return;
        }

        if ("income".equals(selectedType) && (currentBalance + amount) > MAX_BALANCE) {
            binding.etAmount.setError("Adding this would exceed the ₱1 trillion balance limit");
            return;
        }

        // 1. Save the transaction first
        Transaction transaction = new Transaction(
                title, amount, selectedType, category,
                System.currentTimeMillis(), note
        );
        transactionViewModel.insert(transaction);

        // 2. If expense → check budget and show popup BEFORE navigating away
        if ("expense".equals(selectedType)) {
            checkBudgetAndAlert(category, amount);
        } else {
            // Income — just go back immediately
            Toast.makeText(requireContext(), "Transaction saved!", Toast.LENGTH_SHORT).show();
            navigateBack();
        }
    }

    /**
     * Fetches the current month's budgets, computes the new spent total
     * for the affected category, and shows an alert dialog in this fragment
     * BEFORE navigating away. This way the user sees the popup immediately
     * after saving an expense — without having to visit the Budget page.
     */
    private void checkBudgetAndAlert(String category, double newAmount) {
        Calendar cal = Calendar.getInstance();
        int month = cal.get(Calendar.MONTH) + 1;
        int year  = cal.get(Calendar.YEAR);

        // Use a one-shot observer so it fires once then removes itself
        budgetViewModel.getBudgetsByMonth(month, year).observe(getViewLifecycleOwner(), budgets -> {
            // Guard: only process once
            if (budgetCheckDone) return;
            budgetCheckDone = true;

            if (budgets == null || budgets.isEmpty()) {
                // No budgets set — just go back
                Toast.makeText(requireContext(), "Transaction saved!", Toast.LENGTH_SHORT).show();
                navigateBack();
                return;
            }

            Budget matchedBudget = null;
            for (Budget b : budgets) {
                if (b.getCategory().equals(category)) {
                    matchedBudget = b;
                    break;
                }
            }

            if (matchedBudget == null) {
                // No budget for this category — just go back
                Toast.makeText(requireContext(), "Transaction saved!", Toast.LENGTH_SHORT).show();
                navigateBack();
                return;
            }

            // Compute the NEW spent total for this category from all transactions
            // (the transaction was already inserted above, so it's in the DB)
            double newSpent = matchedBudget.getSpentAmount() + newAmount;
            matchedBudget.setSpentAmount(newSpent);
            budgetViewModel.update(matchedBudget);

            double limit   = matchedBudget.getLimitAmount();
            int    percent = (int) ((newSpent / limit) * 100);

            if (newSpent > limit) {
                // EXCEEDED — show red alert dialog
                double over = newSpent - limit;
                showBudgetAlertDialog(
                        "⚠️ Budget Exceeded!",
                        "Your " + category + " budget has been exceeded by ₱"
                                + String.format("%,.2f", over) + ".\n\n"
                                + "Limit: ₱" + String.format("%,.2f", limit) + "\n"
                                + "Spent: ₱" + String.format("%,.2f", newSpent),
                        true
                );
            } else if (percent >= 80) {
                // NEAR LIMIT — show yellow warning dialog
                showBudgetAlertDialog(
                        "⚡ Budget Caution",
                        "You've used " + percent + "% of your " + category + " budget.\n\n"
                                + "Limit: ₱" + String.format("%,.2f", limit) + "\n"
                                + "Spent: ₱" + String.format("%,.2f", newSpent) + "\n"
                                + "Remaining: ₱" + String.format("%,.2f", limit - newSpent),
                        false
                );
            } else {
                // Under limit — just go back
                Toast.makeText(requireContext(), "Transaction saved!", Toast.LENGTH_SHORT).show();
                navigateBack();
            }
        });
    }

    /**
     * Shows an alert dialog to the user while still on this fragment.
     * Navigates back only after the user dismisses it.
     */
    private void showBudgetAlertDialog(String title, String message, boolean isExceeded) {
        if (!isAdded() || getContext() == null) return;

        // Play alert sound — keep reference so we can stop it on dismiss
        android.media.Ringtone ringtone = null;
        try {
            android.net.Uri soundUri = android.media.RingtoneManager.getDefaultUri(
                    isExceeded
                            ? android.media.RingtoneManager.TYPE_ALARM
                            : android.media.RingtoneManager.TYPE_NOTIFICATION);
            ringtone = android.media.RingtoneManager.getRingtone(requireContext(), soundUri);
            if (ringtone != null) ringtone.play();
        } catch (Exception ignored) {}

        final android.media.Ringtone finalRingtone = ringtone;

        int iconRes = isExceeded
                ? android.R.drawable.ic_dialog_alert
                : android.R.drawable.ic_dialog_info;

        new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setIcon(iconRes)
                .setPositiveButton("OK", (dialog, which) -> {
                    if (finalRingtone != null && finalRingtone.isPlaying()) finalRingtone.stop();
                    dialog.dismiss();
                    Toast.makeText(requireContext(), "Transaction saved!", Toast.LENGTH_SHORT).show();
                    navigateBack();
                })
                .setNeutralButton("View Budgets", (dialog, which) -> {
                    if (finalRingtone != null && finalRingtone.isPlaying()) finalRingtone.stop();
                    dialog.dismiss();
                    Navigation.findNavController(requireView()).navigate(
                            com.budgetmate.app.R.id.budgetFragment);
                })
                .setOnDismissListener(d -> {
                    if (finalRingtone != null && finalRingtone.isPlaying()) finalRingtone.stop();
                })
                .setCancelable(false)
                .show();
    }

    private void navigateBack() {
        if (isAdded() && getView() != null) {
            Navigation.findNavController(requireView()).navigateUp();
        }
    }

    private void updateTypeButtons() {
        boolean dark = new PinManager(requireContext()).isDarkMode();

        int activeGreen   = android.graphics.Color.parseColor(dark ? "#00E5A0" : "#1B6E3E");
        int activeRed     = android.graphics.Color.parseColor("#FF6B6B");
        int inactiveColor = android.graphics.Color.parseColor(dark ? "#1A2235" : "#D6F0E0");
        int whiteText     = android.graphics.Color.parseColor("#FFFFFF");
        int mutedText     = android.graphics.Color.parseColor(dark ? "#6B7A99" : "#4A7A62");

        boolean isIncome = "income".equals(selectedType);

        binding.btnTypeIncome.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(isIncome ? activeGreen : inactiveColor));
        binding.btnTypeIncome.setTextColor(isIncome ? whiteText : mutedText);

        binding.btnTypeExpense.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(!isIncome ? activeRed : inactiveColor));
        binding.btnTypeExpense.setTextColor(!isIncome ? whiteText : mutedText);

        binding.btnSave.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(isIncome ? activeGreen : activeRed));
        binding.btnSave.setTextColor(whiteText);
        binding.btnSave.setText(isIncome ? "Save Income" : "Save Expense");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}