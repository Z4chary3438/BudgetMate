package com.budgetmate.app.activities;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.budgetmate.app.R;
import com.budgetmate.app.adapters.TransactionAdapter;
import com.budgetmate.app.adapters.SavingGoalAdapter;
import com.budgetmate.app.databinding.FragmentDashboardBinding;
import com.budgetmate.app.models.Budget;
import com.budgetmate.app.models.SavingGoal;
import com.budgetmate.app.models.Transaction;
import com.budgetmate.app.utils.BadgeManager;
import com.budgetmate.app.utils.CurrencyFormatter;
import com.budgetmate.app.utils.PinManager;
import com.budgetmate.app.viewmodels.DashboardViewModel;
import com.budgetmate.app.viewmodels.SavingGoalViewModel;
import com.budgetmate.app.viewmodels.TransactionViewModel;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DashboardFragment extends Fragment {

    private FragmentDashboardBinding binding;
    private DashboardViewModel viewModel;
    private SavingGoalViewModel goalViewModel;
    private TransactionViewModel transactionViewModel;
    private TransactionAdapter transactionAdapter;
    private SavingGoalAdapter goalAdapter;

    // Keep the latest alerts so the bell can show them anytime
    private List<Budget> latestAlerts;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel            = new ViewModelProvider(this).get(DashboardViewModel.class);
        goalViewModel        = new ViewModelProvider(this).get(SavingGoalViewModel.class);
        transactionViewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

        // Greeting
        PinManager pm = new PinManager(requireContext());
        String username    = pm.getUsername();
        String displayName = !username.isEmpty() ? username : pm.getUserName();
        String timeGreeting = getTimeGreeting();
        binding.tvGreeting.setText(timeGreeting + ", " + displayName + "!");

        // Adapters
        transactionAdapter = new TransactionAdapter();
        transactionAdapter.setOnClickListener(txn -> showTransactionDetail(txn));
        binding.rvRecentTransactions.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRecentTransactions.setAdapter(transactionAdapter);

        // Fully wired saving goal adapter — identical capabilities to SavingGoalsFragment
        goalAdapter = new SavingGoalAdapter(
                (goal, refund) -> goalViewModel.deleteGoalWithRefundChoice(goal, refund),
                (goal, amount, source) -> goalViewModel.addAmountToGoal(goal, amount, source),
                goalId -> goalViewModel.getDepositsForGoal(goalId),
                goal -> goalViewModel.completeGoal(goal),
                goal -> showEditGoalDialog(goal),
                (goal, amount) -> goalViewModel.withdrawFromGoal(goal, amount),
                getViewLifecycleOwner()
        );
        binding.rvSavingGoals.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSavingGoals.setAdapter(goalAdapter);

        // Observe goal completed event — show congratulations popup
        goalViewModel.getGoalCompletedEvent().observe(getViewLifecycleOwner(), goalName -> {
            if (goalName != null) showGoalCompletedDialog(goalName);
        });

        // Observe new badge event — show badge popup after goal popup
        goalViewModel.getNewBadgeEvent().observe(getViewLifecycleOwner(), badgeIndex -> {
            if (badgeIndex != null) {
                binding.getRoot().postDelayed(() -> showNewBadgeDialog(badgeIndex), 600);
            }
        });

        // Balance observers
        viewModel.getTotalBalance().observe(getViewLifecycleOwner(), balance -> {
            binding.tvTotalBalance.setText(CurrencyFormatter.format(balance != null ? balance : 0));
            goalAdapter.setBalance(balance != null ? balance : 0);
        });

        viewModel.getTotalIncome().observe(getViewLifecycleOwner(), income ->
                binding.tvTotalIncome.setText(CurrencyFormatter.format(income != null ? income : 0)));

        viewModel.getTotalExpenses().observe(getViewLifecycleOwner(), expenses ->
                binding.tvTotalExpenses.setText(CurrencyFormatter.format(expenses != null ? expenses : 0)));

        viewModel.getRecentTransactions().observe(getViewLifecycleOwner(), transactions ->
                transactionAdapter.setTransactions(transactions));

        viewModel.getRecentGoals().observe(getViewLifecycleOwner(), goals ->
                goalAdapter.setGoals(goals));

        // ── Budget Alert Banner + Bell ────────────────────────────────────────
        viewModel.getBudgetAlerts().observe(getViewLifecycleOwner(), alerts -> {
            latestAlerts = alerts;

            if (alerts == null || alerts.isEmpty()) {
                binding.layoutBudgetAlert.setVisibility(View.GONE);
                binding.btnNotifications.clearColorFilter();
                return;
            }

            int exceeded = 0, near = 0;
            for (Budget b : alerts) {
                if (b.isExceeded()) exceeded++;
                else near++;
            }

            // Red banner
            binding.layoutBudgetAlert.setVisibility(View.VISIBLE);
            String alertText;
            if (exceeded > 0 && near > 0) {
                alertText = exceeded + " exceeded, " + near + " near limit";
            } else if (exceeded > 0) {
                alertText = exceeded + " budget limit(s) exceeded!";
            } else {
                alertText = near + " budget(s) near limit (80%+)";
            }
            binding.tvBudgetAlert.setText(alertText);

            // Bell turns red
            binding.btnNotifications.setColorFilter(
                    android.graphics.Color.parseColor("#FF6B6B"),
                    android.graphics.PorterDuff.Mode.SRC_IN
            );
        });

        // Banner tap → Budget page
        binding.layoutBudgetAlert.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.budgetFragment));

        // Bell tap → show bottom sheet with the alert list
        binding.btnNotifications.setOnClickListener(v -> showNotificationSheet());

        // Quick Actions
        binding.btnAddIncome.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("type", "income");
            Navigation.findNavController(v).navigate(R.id.action_dashboard_to_addTransaction, args);
        });
        binding.btnAddExpense.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("type", "expense");
            Navigation.findNavController(v).navigate(R.id.action_dashboard_to_addTransaction, args);
        });
        binding.btnBudgetLimit.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.budgetFragment));
        binding.btnSavingGoal.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.savingGoalsFragment));
        binding.btnSummary.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.summaryFragment));

        binding.tvSeeAllTransactions.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.transactionsFragment));
        binding.tvSeeAllGoals.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.savingGoalsFragment));

        binding.btnMenu.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openDrawer();
            }
        });
    }

    private void showGoalCompletedDialog(String goalName) {
        if (getContext() == null) return;
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_goal_completed, null);
        TextView tvGoalName = dialogView.findViewById(R.id.tvCompletedGoalName);
        tvGoalName.setText("\"" + goalName + "\"");
        new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                .setView(dialogView)
                .setCancelable(true)
                .setPositiveButton("Awesome!", null)
                .show();
    }

    private void showNewBadgeDialog(int badgeIndex) {
        if (getContext() == null) return;
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_new_badge, null);
        ImageView ivBadge = dialogView.findViewById(R.id.ivBadgeImage);
        TextView  tvBadge = dialogView.findViewById(R.id.tvBadgeName);
        TextView  tvDesc  = dialogView.findViewById(R.id.tvBadgeDesc);
        ivBadge.setImageResource(BadgeManager.BADGE_IMAGES[badgeIndex]);
        tvBadge.setText(BadgeManager.BADGE_NAMES[badgeIndex]);
        tvDesc.setText("You've earned the " + BadgeManager.BADGE_NAMES[badgeIndex] + " badge!");
        new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                .setView(dialogView)
                .setCancelable(true)
                .setPositiveButton("Claim Badge!", null)
                .show();
    }

    private void showEditGoalDialog(SavingGoal goal) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_goal, null);
        android.widget.EditText etName     = dialogView.findViewById(R.id.etEditGoalName);
        android.widget.EditText etTarget   = dialogView.findViewById(R.id.etEditTargetAmount);
        android.widget.TextView tvDeadline = dialogView.findViewById(R.id.tvEditDeadlineDisplay);
        android.widget.ImageView btnPick   = dialogView.findViewById(R.id.btnEditPickDate);

        // Source selector
        View btnWallet             = dialogView.findViewById(R.id.btnEditSourceWallet);
        View btnBank               = dialogView.findViewById(R.id.btnEditSourceBank);
        android.widget.TextView tvWallet = dialogView.findViewById(R.id.tvEditWalletLabel);
        android.widget.TextView tvBank   = dialogView.findViewById(R.id.tvEditBankLabel);

        final String[] selectedSource = {goal.getSource() != null ? goal.getSource() : "Wallet"};
        applySourceUI(btnWallet, btnBank, tvWallet, tvBank, selectedSource[0]);
        btnWallet.setOnClickListener(v -> { selectedSource[0] = "Wallet"; applySourceUI(btnWallet, btnBank, tvWallet, tvBank, "Wallet"); });
        btnBank.setOnClickListener(v   -> { selectedSource[0] = "Bank";   applySourceUI(btnWallet, btnBank, tvWallet, tvBank, "Bank");   });

        etName.setText(goal.getName());
        etTarget.setText(String.valueOf(goal.getTargetAmount()));

        final long[] selectedDeadline = {goal.getDeadline()};
        tvDeadline.setText(new java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.getDefault())
                .format(new java.util.Date(goal.getDeadline())));
        tvDeadline.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary));

        View.OnClickListener pickDate = v -> {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.setTimeInMillis(selectedDeadline[0]);
            new android.app.DatePickerDialog(requireContext(),
                    (picker, year, month, day) -> {
                        java.util.Calendar chosen = java.util.Calendar.getInstance();
                        chosen.set(year, month, day, 23, 59, 59);
                        selectedDeadline[0] = chosen.getTimeInMillis();
                        tvDeadline.setText(String.format("%02d/%02d/%04d", month + 1, day, year));
                        tvDeadline.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary));
                    },
                    cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH), cal.get(java.util.Calendar.DAY_OF_MONTH)
            ).show();
        };
        tvDeadline.setOnClickListener(pickDate);
        btnPick.setOnClickListener(pickDate);

        new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                .setTitle("Edit Goal")
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    String name      = etName.getText().toString().trim();
                    String targetStr = etTarget.getText().toString().trim();
                    if (name.isEmpty() || targetStr.isEmpty()) {
                        android.widget.Toast.makeText(requireContext(), "Please fill all fields", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double target;
                    try { target = Double.parseDouble(targetStr); }
                    catch (NumberFormatException e) {
                        android.widget.Toast.makeText(requireContext(), "Invalid amount", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    goalViewModel.editGoal(goal, name, target, selectedDeadline[0], selectedSource[0]);
                    android.widget.Toast.makeText(requireContext(), "Goal updated!", android.widget.Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applySourceUI(View btnWallet, View btnBank,
                               android.widget.TextView tvWallet, android.widget.TextView tvBank,
                               String source) {
        boolean dark = new PinManager(requireContext()).isDarkMode();
        int white = android.graphics.Color.parseColor("#FFFFFF");
        int muted = android.graphics.Color.parseColor(dark ? "#6B7A99" : "#4A7A62");
        boolean isWallet = "Wallet".equals(source);
        btnWallet.setBackgroundResource(isWallet  ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
        btnBank.setBackgroundResource(!isWallet   ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
        tvWallet.setTextColor(isWallet  ? white : muted);
        tvBank.setTextColor(!isWallet   ? white : muted);
    }

    /**
     * Shows the notification bottom sheet listing all near/exceeded budgets.
     */
    private void showNotificationSheet() {
        if (!isAdded() || getParentFragmentManager() == null) return;
        BudgetNotifBottomSheet.newInstance(latestAlerts)
                .show(getParentFragmentManager(), "notif_sheet");
    }

    private String getTimeGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }

    private void showTransactionDetail(Transaction txn) {
        if (!isAdded() || getContext() == null) return;

        View sheetView = LayoutInflater.from(requireContext())
                .inflate(R.layout.bottom_sheet_transaction_detail, null);

        BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
        sheet.setContentView(sheetView);

        ImageView ivIcon         = sheetView.findViewById(R.id.ivDetailIcon);
        TextView tvTitle         = sheetView.findViewById(R.id.tvDetailTitle);
        TextView tvType          = sheetView.findViewById(R.id.tvDetailType);
        TextView tvCategory      = sheetView.findViewById(R.id.tvDetailCategory);
        TextView tvAmount        = sheetView.findViewById(R.id.tvDetailAmount);
        TextView tvDate          = sheetView.findViewById(R.id.tvDetailDate);
        TextView tvDateAdded     = sheetView.findViewById(R.id.tvDetailDateAdded);
        LinearLayout layoutNotes = sheetView.findViewById(R.id.layoutDetailNotes);
        TextView tvNotes         = sheetView.findViewById(R.id.tvDetailNotes);
        Button btnEdit           = sheetView.findViewById(R.id.btnDetailEdit);
        Button btnDelete         = sheetView.findViewById(R.id.btnDetailDelete);

        ivIcon.setImageResource(getCategoryDrawable(txn.getCategory(), txn.getType()));
        tvTitle.setText(txn.getTitle());
        tvType.setText("income".equals(txn.getType()) ? "Income" : "Expense");
        tvCategory.setText(txn.getCategory());

        String amountStr = ("income".equals(txn.getType()) ? "+" : "-")
                + CurrencyFormatter.format(txn.getAmount());
        tvAmount.setText(amountStr);
        tvAmount.setTextColor("income".equals(txn.getType())
                ? Color.parseColor("#00E5A0") : Color.parseColor("#FF6B6B"));

        SimpleDateFormat dateFmt = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault());
        SimpleDateFormat timeFmt = new SimpleDateFormat("MMM d, yyyy  hh:mm a", Locale.getDefault());
        tvDate.setText(dateFmt.format(new Date(txn.getDate())));
        tvDateAdded.setText("( Add " + timeFmt.format(new Date(txn.getDate())) + " )");

        if (txn.getNote() != null && !txn.getNote().trim().isEmpty()) {
            layoutNotes.setVisibility(View.VISIBLE);
            tvNotes.setText(txn.getNote().trim());
        } else {
            layoutNotes.setVisibility(View.GONE);
        }

        btnEdit.setOnClickListener(v -> {
            sheet.dismiss();
            showEditTransactionDialog(txn);
        });

        btnDelete.setOnClickListener(v ->
                new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                        .setTitle("Delete Transaction")
                        .setMessage("Delete \"" + txn.getTitle() + "\"? This cannot be undone.")
                        .setPositiveButton("Delete", (d, w) -> {
                            transactionViewModel.delete(txn);
                            sheet.dismiss();
                            Toast.makeText(requireContext(), "Transaction deleted", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show()
        );

        sheet.show();
    }

    private void showEditTransactionDialog(Transaction txn) {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_edit_transaction, null);

        EditText etTitle  = dialogView.findViewById(R.id.etEditTxnTitle);
        EditText etAmount = dialogView.findViewById(R.id.etEditTxnAmount);
        EditText etNote   = dialogView.findViewById(R.id.etEditTxnNote);

        etTitle.setText(txn.getTitle());
        etAmount.setText(String.valueOf(txn.getAmount()));
        etNote.setText(txn.getNote() != null ? txn.getNote() : "");

        new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                .setTitle("Edit Transaction")
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    String title  = etTitle.getText().toString().trim();
                    String amtStr = etAmount.getText().toString().trim();
                    String note   = etNote.getText().toString().trim();
                    if (title.isEmpty() || amtStr.isEmpty()) {
                        Toast.makeText(requireContext(), "Title and amount are required", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double amount;
                    try { amount = Double.parseDouble(amtStr); }
                    catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Invalid amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    txn.setTitle(title);
                    txn.setAmount(amount);
                    txn.setNote(note);
                    transactionViewModel.update(txn);
                    Toast.makeText(requireContext(), "Transaction updated", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int getCategoryDrawable(String category, String type) {
        if (category == null) return R.drawable.ic_cat_other;
        switch (category) {
            case "Housing":        return R.drawable.ic_cat_housing;
            case "Food & Dining":  return R.drawable.ic_cat_food;
            case "Transportation": return R.drawable.ic_cat_transport;
            case "Education":      return R.drawable.ic_cat_education;
            case "Health":         return R.drawable.ic_cat_health;
            case "Subscriptions":  return R.drawable.ic_cat_subscriptions;
            case "Utilities":      return R.drawable.ic_cat_utilities;
            case "Shopping":       return R.drawable.ic_cat_shopping;
            case "Salary":         return R.drawable.ic_cat_salary;
            case "Investments":    return R.drawable.ic_cat_investments;
            case "Part Time":      return R.drawable.ic_cat_parttime;
            case "Bonus":          return R.drawable.ic_cat_bonus;
            case "Allowance":      return R.drawable.ic_cat_allowance;
            case "Saving Goal":    return R.drawable.ic_cat_salary;
            case "Refund":         return R.drawable.ic_refund;
            default:
                return "income".equals(type) ? R.drawable.ic_cat_income_other : R.drawable.ic_cat_other;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}