package com.budgetmate.app.activities;

import android.Manifest;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.budgetmate.app.R;
import com.budgetmate.app.databinding.FragmentSettingsBinding;
import com.budgetmate.app.repositories.BudgetRepository;
import com.budgetmate.app.repositories.GoalDepositRepository;
import com.budgetmate.app.repositories.SavingGoalRepository;
import com.budgetmate.app.repositories.TransactionRepository;
import com.budgetmate.app.utils.PinManager;
import com.budgetmate.app.utils.ReminderManager;
import com.google.firebase.auth.FirebaseAuth;
import java.util.List;

public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private PinManager pinManager;
    private ReminderManager reminderManager;

    private final ActivityResultLauncher<String> notifPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) openTimePicker();
                else Toast.makeText(requireContext(),
                        "Notification permission denied. Reminders won't work.",
                        Toast.LENGTH_LONG).show();
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        pinManager      = new PinManager(requireContext());
        reminderManager = new ReminderManager(requireContext());

        binding.btnBack.setOnClickListener(v -> requireActivity().onBackPressed());

        // Dark Mode
        binding.switchDarkMode.setChecked(pinManager.isDarkMode());
        binding.switchDarkMode.setOnCheckedChangeListener((btn, checked) -> {
            pinManager.setDarkMode(checked);
            AppCompatDelegate.setDefaultNightMode(
                    checked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });

        // Budget Alerts
        binding.switchBudgetNotif.setChecked(pinManager.getBudgetNotifications());
        binding.switchBudgetNotif.setOnCheckedChangeListener((btn, checked) -> {
            pinManager.setBudgetNotifications(checked);
            Toast.makeText(requireContext(),
                    checked ? "Budget alerts enabled" : "Budget alerts disabled",
                    Toast.LENGTH_SHORT).show();
        });

        // Alarms
        renderAlarmList();
        binding.btnAddAlarm.setOnClickListener(v -> requestPermissionThenPick());

        // Reset Data
        binding.btnResetData.setOnClickListener(v -> showResetConfirmation());
    }

    // ── Alarm list rendering ──────────────────────────────────────────────────

    private void renderAlarmList() {
        if (binding == null) return;
        binding.alarmList.removeAllViews();

        List<ReminderManager.Alarm> alarms = reminderManager.getAlarms();

        if (alarms.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("No reminders set");
            empty.setTextColor(Color.parseColor("#6B7A99"));
            empty.setTextSize(13f);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            p.setMargins(dp(16), dp(8), dp(16), dp(8));
            empty.setLayoutParams(p);
            binding.alarmList.addView(empty);
            return;
        }
        for (ReminderManager.Alarm alarm : alarms) binding.alarmList.addView(buildAlarmRow(alarm));
    }

    private View buildAlarmRow(ReminderManager.Alarm alarm) {
        boolean night = isNightMode();
        View divider = new View(requireContext());
        divider.setBackgroundColor(night ? Color.parseColor("#1A2235") : Color.parseColor("#D6F0E0"));
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        divParams.setMarginStart(dp(16)); divParams.setMarginEnd(dp(16));
        divider.setLayoutParams(divParams);

        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), 0, dp(16), 0);
        row.setMinimumHeight(dp(56));
        row.setBackground(requireContext().obtainStyledAttributes(
                new int[]{android.R.attr.selectableItemBackground}).getDrawable(0));

        LinearLayout iconBg = new LinearLayout(requireContext());
        iconBg.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams iconBgParams = new LinearLayout.LayoutParams(dp(36), dp(36));
        iconBgParams.setMarginEnd(dp(14));
        iconBg.setLayoutParams(iconBgParams);
        iconBg.setBackgroundResource(R.drawable.bg_notif_icon);

        ImageView ivClock = new ImageView(requireContext());
        ivClock.setImageResource(R.drawable.ic_time);
        ivClock.setColorFilter(night ? Color.parseColor("#00E5A0") : Color.parseColor("#1B6E3E"));
        iconBg.addView(ivClock, new LinearLayout.LayoutParams(dp(18), dp(18)));

        TextView tvTime = new TextView(requireContext());
        tvTime.setText(alarm.getLabel());
        tvTime.setTextColor(night ? Color.parseColor("#F0F4FF") : Color.parseColor("#0D2B1E"));
        tvTime.setTextSize(15f);
        tvTime.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTime.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        ImageView ivDelete = new ImageView(requireContext());
        ivDelete.setImageResource(R.drawable.ic_delete);
        ivDelete.setColorFilter(Color.parseColor("#FF6B6B"));
        ivDelete.setPadding(dp(8), dp(8), dp(8), dp(8));
        ivDelete.setBackground(requireContext().obtainStyledAttributes(
                new int[]{android.R.attr.selectableItemBackgroundBorderless}).getDrawable(0));
        ivDelete.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        ivDelete.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Delete Reminder")
                        .setMessage("Remove the " + alarm.getLabel() + " daily reminder?")
                        .setPositiveButton("Delete", (d, w) -> {
                            reminderManager.removeAlarm(alarm.id);
                            renderAlarmList();
                            Toast.makeText(requireContext(),
                                    alarm.getLabel() + " reminder removed", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null).show());

        row.addView(iconBg);
        row.addView(tvTime);
        row.addView(ivDelete);

        LinearLayout wrapper = new LinearLayout(requireContext());
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(divider);
        wrapper.addView(row);
        return wrapper;
    }

    // ── Permission + time picker ──────────────────────────────────────────────

    private void requestPermissionThenPick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }
        openTimePicker();
    }

    private void openTimePicker() {
        new TimePickerDialog(requireContext(), (picker, h, m) -> {
            ReminderManager.Alarm alarm = reminderManager.addAlarm(h, m);
            renderAlarmList();
            Toast.makeText(requireContext(),
                    "Reminder added for " + alarm.getLabel() + " daily", Toast.LENGTH_SHORT).show();
        }, 20, 0, false).show();
    }

    // ── Reset helpers ─────────────────────────────────────────────────────────

    private void showResetConfirmation() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Reset All Data?")
                .setMessage("This will permanently delete ALL transactions, budgets, " +
                        "saving goals and deposit history. This cannot be undone.")
                .setPositiveButton("Continue", (d, w) -> showFinalConfirmation())
                .setNegativeButton("Cancel", null).show();
    }

    private void showFinalConfirmation() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Are you absolutely sure?")
                .setMessage("All your financial data will be erased permanently.")
                .setPositiveButton("Yes, Reset Everything", (d, w) -> resetAllData())
                .setNegativeButton("Cancel", null).show();
    }

    private void resetAllData() {
        android.app.Application app = requireActivity().getApplication();
        new TransactionRepository().deleteAll();
        new BudgetRepository().deleteAll();
        new SavingGoalRepository().deleteAll();
        new GoalDepositRepository().deleteAll();
        new com.budgetmate.app.utils.BadgeManager(requireContext()).clearAll();
        Toast.makeText(requireContext(), "All data has been reset.", Toast.LENGTH_SHORT).show();
    }

    private int dp(int dp) {
        return Math.round(dp * requireContext().getResources().getDisplayMetrics().density);
    }

    private boolean isNightMode() {
        int flags = requireContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return flags == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    public void onDestroyView() { super.onDestroyView(); binding = null; }
}
