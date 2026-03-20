package com.budgetmate.app.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.budgetmate.app.R;
import com.budgetmate.app.databinding.ActivityPinLoginBinding;
import com.budgetmate.app.repositories.SavingGoalRepository;
import com.budgetmate.app.utils.PinManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class PinLoginActivity extends AppCompatActivity {

    private ActivityPinLoginBinding binding;
    private PinManager pinManager;
    private StringBuilder pinInput = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPinLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        pinManager = new PinManager(this);

        // Show current logged-in email
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getEmail() != null) {
            binding.tvLoggedInEmail.setText(user.getEmail());
            pinManager.addSavedAccount(user.getEmail()); // ensure current account is saved
        } else {
            binding.tvLoggedInEmail.setText(pinManager.getUserEmail());
        }

        // Tap email pill to open account switcher
        binding.layoutEmailPill.setOnClickListener(v -> showAccountSwitcher());

        binding.btn1.setOnClickListener(v -> onDigit("1"));
        binding.btn2.setOnClickListener(v -> onDigit("2"));
        binding.btn3.setOnClickListener(v -> onDigit("3"));
        binding.btn4.setOnClickListener(v -> onDigit("4"));
        binding.btn5.setOnClickListener(v -> onDigit("5"));
        binding.btn6.setOnClickListener(v -> onDigit("6"));
        binding.btn7.setOnClickListener(v -> onDigit("7"));
        binding.btn8.setOnClickListener(v -> onDigit("8"));
        binding.btn9.setOnClickListener(v -> onDigit("9"));
        binding.btn0.setOnClickListener(v -> onDigit("0"));
        binding.btnDelete.setOnClickListener(v -> onDelete());

        updateDots();
    }

    private void showAccountSwitcher() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View sheetView = LayoutInflater.from(this).inflate(
                android.R.layout.list_content, null);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(0, 0, 0, dp(24));

        // Header
        TextView header = new TextView(this);
        header.setText("Switch Account");
        header.setTextSize(17);
        header.setTextColor(getColor(R.color.text_primary));
        header.setTypeface(null, android.graphics.Typeface.BOLD);
        header.setPadding(dp(24), dp(20), dp(24), dp(12));
        container.addView(header);

        // Divider
        container.addView(divider());

        // Saved accounts — only show accounts that have a PIN set up on this device
        String currentEmail = pinManager.getUserEmail();
        Set<String> accounts = pinManager.getSavedAccounts();
        List<String> accountList = new ArrayList<>();
        for (String email : accounts) {
            // Always include current account, and only include others that have a PIN on this device
            if (email.equals(currentEmail) || pinManager.hasPinForEmail(email)) {
                accountList.add(email);
            }
        }
        // Remove accounts from SharedPreferences that no longer have a PIN
        Set<String> toRemove = new java.util.HashSet<>(accounts);
        toRemove.removeAll(new java.util.HashSet<>(accountList));
        for (String stale : toRemove) pinManager.removeSavedAccount(stale);

        for (String email : accountList) {
            boolean isCurrent = email.equals(currentEmail);
            View row = buildAccountRow(email, isCurrent, () -> {
                sheet.dismiss();
                if (!isCurrent) confirmSwitch(email);
            }, () -> {
                sheet.dismiss();
                confirmRemoveAccount(email);
            });
            container.addView(row);
            container.addView(divider());
        }

        // Add account option
        View addRow = buildAddAccountRow(() -> {
            sheet.dismiss();
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
        });
        container.addView(addRow);

        sheet.setContentView(container);
        sheet.show();
    }

    private View buildAccountRow(String email, boolean isCurrent,
                                  Runnable onTap, Runnable onLongPress) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(24), dp(14), dp(24), dp(14));
        row.setBackground(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_DIP, 0,
                getResources().getDisplayMetrics()) >= 0
                ? getDrawable(android.R.drawable.list_selector_background) : null);
        row.setClickable(true);
        row.setFocusable(true);

        // Avatar circle with initial
        TextView avatar = new TextView(this);
        String initial = email.isEmpty() ? "?" : String.valueOf(email.charAt(0)).toUpperCase();
        avatar.setText(initial);
        avatar.setTextColor(0xFF0D2B1E);
        avatar.setTextSize(14);
        avatar.setTypeface(null, android.graphics.Typeface.BOLD);
        avatar.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        avatarLp.setMarginEnd(dp(14));
        avatar.setLayoutParams(avatarLp);
        android.graphics.drawable.GradientDrawable circle =
                new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(0xFF2EAA5E);
        avatar.setBackground(circle);

        // Email text
        TextView tvEmail = new TextView(this);
        tvEmail.setText(email);
        tvEmail.setTextSize(14);
        tvEmail.setTextColor(getColor(R.color.text_primary));
        LinearLayout.LayoutParams emailLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tvEmail.setLayoutParams(emailLp);

        row.addView(avatar);
        row.addView(tvEmail);

        // Checkmark if current
        if (isCurrent) {
            TextView check = new TextView(this);
            check.setText("✓");
            check.setTextColor(0xFF2EAA5E);
            check.setTextSize(16);
            check.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(check);
        }

        row.setOnClickListener(v -> onTap.run());
        row.setOnLongClickListener(v -> { onLongPress.run(); return true; });

        return row;
    }

    private View buildAddAccountRow(Runnable onTap) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(24), dp(14), dp(24), dp(14));
        row.setClickable(true);
        row.setFocusable(true);

        // + circle
        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextColor(0xFF2EAA5E);
        plus.setTextSize(18);
        plus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        plusLp.setMarginEnd(dp(14));
        plus.setLayoutParams(plusLp);
        android.graphics.drawable.GradientDrawable circle =
                new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(0x1A2EAA5E);
        circle.setStroke(dp(1), 0xFF2EAA5E);
        plus.setBackground(circle);

        TextView tvAdd = new TextView(this);
        tvAdd.setText("Add account");
        tvAdd.setTextSize(14);
        tvAdd.setTextColor(getColor(R.color.primary));

        row.addView(plus);
        row.addView(tvAdd);
        row.setOnClickListener(v -> onTap.run());
        return row;
    }

    private void confirmSwitch(String email) {
        new AlertDialog.Builder(this)
            .setTitle("Switch Account")
            .setMessage("Switch to " + email + "?\nYou'll need to enter your password.")
            .setPositiveButton("Switch", (d, w) -> {
                FirebaseAuth.getInstance().signOut();
                pinManager.logout();
                SavingGoalRepository.reset();

                Intent intent = new Intent(this, LoginActivity.class);
                intent.putExtra("prefill_email", email);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void confirmRemoveAccount(String email) {
        String currentEmail = pinManager.getUserEmail();
        new AlertDialog.Builder(this)
            .setTitle("Remove Account")
            .setMessage("Remove " + email + " from this device?")
            .setPositiveButton("Remove", (d, w) -> {
                pinManager.removeSavedAccount(email);
                Toast.makeText(this, "Account removed", Toast.LENGTH_SHORT).show();
                // If removing the current account, sign out
                if (email.equals(currentEmail)) {
                    FirebaseAuth.getInstance().signOut();
                    pinManager.logout();
                    pinManager.clearPin();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private View divider() {
        View v = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.setMarginStart(dp(24));
        lp.setMarginEnd(dp(24));
        v.setLayoutParams(lp);
        v.setBackgroundColor(getColor(R.color.surface2));
        return v;
    }

    private int dp(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void onDigit(String digit) {
        if (pinInput.length() < 4) {
            pinInput.append(digit);
            updateDots();
            if (pinInput.length() == 4) verifyPin();
        }
    }

    private void onDelete() {
        if (pinInput.length() > 0) {
            pinInput.deleteCharAt(pinInput.length() - 1);
            updateDots();
        }
    }

    private void verifyPin() {
        if (pinManager.verifyPin(pinInput.toString())) {
            pinManager.setLoggedIn(true);

            // Sync PIN hash to Firestore now that we know PIN is correct
            com.google.firebase.auth.FirebaseUser user =
                    com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            if (user != null) {
                java.util.Map<String, Object> data = new java.util.HashMap<>();
                data.put("pinHash", pinManager.getPinHash());
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users").document(user.getUid())
                    .collection("profile").document("data")
                    .set(data, com.google.firebase.firestore.SetOptions.merge());
            }

            startActivity(new Intent(this, MainActivity.class));
            finish();
        } else {
            Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show();
            pinInput.setLength(0);
            updateDots();
            binding.pinDotsContainer.animate()
                .translationX(16f).setDuration(50)
                .withEndAction(() -> binding.pinDotsContainer.animate()
                    .translationX(-16f).setDuration(50)
                    .withEndAction(() -> binding.pinDotsContainer.animate()
                        .translationX(0f).setDuration(50).start())
                    .start())
                .start();
        }
    }

    private void updateDots() {
        int filled = pinInput.length();
        binding.dot1.setActivated(filled >= 1);
        binding.dot2.setActivated(filled >= 2);
        binding.dot3.setActivated(filled >= 3);
        binding.dot4.setActivated(filled >= 4);
    }
}
