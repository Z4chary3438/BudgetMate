package com.budgetmate.app.activities;

import android.graphics.Color;
import android.widget.ImageView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.budgetmate.app.R;
import com.budgetmate.app.adapters.SavingGoalAdapter;
import com.budgetmate.app.databinding.FragmentSavingGoalsBinding;
import com.budgetmate.app.models.SavingGoal;
import com.budgetmate.app.utils.BadgeManager;
import com.budgetmate.app.utils.PinManager;
import com.budgetmate.app.viewmodels.DashboardViewModel;
import com.budgetmate.app.viewmodels.SavingGoalViewModel;
import java.util.Calendar;

public class SavingGoalsFragment extends Fragment {

    private FragmentSavingGoalsBinding binding;
    private SavingGoalViewModel viewModel;
    private SavingGoalAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSavingGoalsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SavingGoalViewModel.class);

        adapter = new SavingGoalAdapter(
                (goal, refund) -> viewModel.deleteGoalWithRefundChoice(goal, refund),
                (goal, amount, source) -> viewModel.addAmountToGoal(goal, amount, source),
                goalId -> viewModel.getDepositsForGoal(goalId),
                goal -> viewModel.completeGoal(goal),
                goal -> showEditGoalDialog(goal),
                (goal, amount) -> viewModel.withdrawFromGoal(goal, amount),
                getViewLifecycleOwner()
        );

        binding.rvGoals.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvGoals.setAdapter(adapter);

        // ── Real-time fix: observe goals with getViewLifecycleOwner ──────────
        viewModel.getAllGoals().observe(getViewLifecycleOwner(), goals -> adapter.setGoals(goals));

        new ViewModelProvider(this).get(DashboardViewModel.class)
                .getTotalBalance().observe(getViewLifecycleOwner(),
                        balance -> adapter.setBalance(balance != null ? balance : 0));

        viewModel.getGoalCompletedEvent().observe(getViewLifecycleOwner(), goalName -> {
            if (goalName != null) showGoalCompletedDialog(goalName);
        });

        viewModel.getNewBadgeEvent().observe(getViewLifecycleOwner(), badgeIndex -> {
            if (badgeIndex != null) {
                binding.getRoot().postDelayed(() -> showNewBadgeDialog(badgeIndex), 600);
            }
        });

        binding.btnAddGoal.setOnClickListener(v -> showAddGoalDialog());
    }

    private void showGoalCompletedDialog(String goalName) {
        if (getContext() == null) return;
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_goal_completed, null);
        TextView tvGoalName = dialogView.findViewById(R.id.tvCompletedGoalName);
        tvGoalName.setText("\"" + goalName + "\"");
        new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                .setView(dialogView).setCancelable(true)
                .setPositiveButton("Awesome!", null).show();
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
                .setView(dialogView).setCancelable(true)
                .setPositiveButton("Claim Badge!", null).show();
    }

    public void openAddGoalDialog() { showAddGoalDialog(); }

    // ── Edit goal dialog — includes source selector ───────────────────────────

    private void showEditGoalDialog(SavingGoal goal) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_goal, null);
        EditText etName     = dialogView.findViewById(R.id.etEditGoalName);
        EditText etTarget   = dialogView.findViewById(R.id.etEditTargetAmount);
        TextView tvDeadline = dialogView.findViewById(R.id.tvEditDeadlineDisplay);
        View btnPickDate    = dialogView.findViewById(R.id.btnEditPickDate);

        // Source selector views
        View btnWallet   = dialogView.findViewById(R.id.btnEditSourceWallet);
        View btnBank     = dialogView.findViewById(R.id.btnEditSourceBank);
        TextView tvWallet = dialogView.findViewById(R.id.tvEditWalletLabel);
        TextView tvBank   = dialogView.findViewById(R.id.tvEditBankLabel);

        etName.setText(goal.getName());
        etTarget.setText(String.valueOf(goal.getTargetAmount()));

        // Pre-select current source
        final String[] selectedSource = {goal.getSource() != null ? goal.getSource() : "Wallet"};
        applySourceUI(btnWallet, btnBank, tvWallet, tvBank, selectedSource[0]);

        btnWallet.setOnClickListener(v -> {
            selectedSource[0] = "Wallet";
            applySourceUI(btnWallet, btnBank, tvWallet, tvBank, "Wallet");
        });
        btnBank.setOnClickListener(v -> {
            selectedSource[0] = "Bank";
            applySourceUI(btnWallet, btnBank, tvWallet, tvBank, "Bank");
        });

        final long[] selectedDeadline = {goal.getDeadline()};
        tvDeadline.setText(new java.text.SimpleDateFormat("MM/dd/yyyy", java.util.Locale.getDefault())
                .format(new java.util.Date(goal.getDeadline())));
        tvDeadline.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary));

        View.OnClickListener pickDate = v -> {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(selectedDeadline[0]);
            new DatePickerDialog(requireContext(),
                    (picker, year, month, day) -> {
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(year, month, day, 23, 59, 59);
                        selectedDeadline[0] = chosen.getTimeInMillis();
                        tvDeadline.setText(String.format("%02d/%02d/%04d", month + 1, day, year));
                        tvDeadline.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary));
                    },
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
            ).show();
        };
        tvDeadline.setOnClickListener(pickDate);
        btnPickDate.setOnClickListener(pickDate);

        new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                .setTitle("Edit Goal")
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    String name      = etName.getText().toString().trim();
                    String targetStr = etTarget.getText().toString().trim();
                    if (name.isEmpty() || targetStr.isEmpty()) {
                        Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double target;
                    try { target = Double.parseDouble(targetStr); }
                    catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Invalid amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    viewModel.editGoal(goal, name, target, selectedDeadline[0], selectedSource[0]);
                    Toast.makeText(requireContext(), "Goal updated!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Add goal dialog — includes source selector ────────────────────────────

    public void showAddGoalDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_goal, null);
        EditText etName     = dialogView.findViewById(R.id.etGoalName);
        EditText etTarget   = dialogView.findViewById(R.id.etTargetAmount);
        TextView tvDeadline = dialogView.findViewById(R.id.tvDeadlineDisplay);
        View btnPickDate    = dialogView.findViewById(R.id.btnPickDate);

        // Source selector views
        View btnWallet    = dialogView.findViewById(R.id.btnSourceWallet);
        View btnBank      = dialogView.findViewById(R.id.btnSourceBank);
        TextView tvWallet = dialogView.findViewById(R.id.tvWalletLabel);
        TextView tvBank   = dialogView.findViewById(R.id.tvBankLabel);

        final String[] selectedSource = {"Wallet"};
        applySourceUI(btnWallet, btnBank, tvWallet, tvBank, "Wallet");

        btnWallet.setOnClickListener(v -> {
            selectedSource[0] = "Wallet";
            applySourceUI(btnWallet, btnBank, tvWallet, tvBank, "Wallet");
        });
        btnBank.setOnClickListener(v -> {
            selectedSource[0] = "Bank";
            applySourceUI(btnWallet, btnBank, tvWallet, tvBank, "Bank");
        });

        final long[] selectedDeadlineMs = {-1};
        View.OnClickListener pickDate = v -> {
            Calendar cal = Calendar.getInstance();
            new DatePickerDialog(requireContext(),
                    (picker, year, month, day) -> {
                        Calendar chosen = Calendar.getInstance();
                        chosen.set(year, month, day, 23, 59, 59);
                        selectedDeadlineMs[0] = chosen.getTimeInMillis();
                        tvDeadline.setText(String.format("%02d/%02d/%04d", month + 1, day, year));
                        tvDeadline.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary));
                    },
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
            ).show();
        };
        tvDeadline.setOnClickListener(pickDate);
        btnPickDate.setOnClickListener(pickDate);

        new MaterialAlertDialogBuilder(requireContext(), R.style.BudgetMate_Dialog)
                .setTitle("New Saving Goal")
                .setView(dialogView)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name      = etName.getText().toString().trim();
                    String targetStr = etTarget.getText().toString().trim();
                    if (name.isEmpty() || targetStr.isEmpty()) {
                        Toast.makeText(requireContext(), "Please fill name and target amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    double target;
                    try { target = Double.parseDouble(targetStr); }
                    catch (NumberFormatException e) {
                        Toast.makeText(requireContext(), "Invalid target amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long deadline = selectedDeadlineMs[0] > 0
                            ? selectedDeadlineMs[0]
                            : System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000);

                    SavingGoal newGoal = new SavingGoal(name, target, deadline, "");
                    newGoal.setSource(selectedSource[0]); // lock source at creation
                    viewModel.insert(newGoal);
                    Toast.makeText(requireContext(), "Goal added!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Source selector UI helper ─────────────────────────────────────────────

    private void applySourceUI(View btnWallet, View btnBank,
                               TextView tvWallet, TextView tvBank, String source) {
        boolean dark = new PinManager(requireContext()).isDarkMode();
        int white    = Color.parseColor("#FFFFFF");
        int muted    = Color.parseColor(dark ? "#6B7A99" : "#4A7A62");
        boolean isWallet = "Wallet".equals(source);

        btnWallet.setBackgroundResource(isWallet  ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
        btnBank.setBackgroundResource(!isWallet   ? R.drawable.bg_source_selected : R.drawable.bg_source_unselected);
        tvWallet.setTextColor(isWallet  ? white : muted);
        tvBank.setTextColor(!isWallet   ? white : muted);
    }

    @Override
    public void onDestroyView() { super.onDestroyView(); binding = null; }
}
