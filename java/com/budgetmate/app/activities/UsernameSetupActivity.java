package com.budgetmate.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.budgetmate.app.databinding.ActivityUsernameSetupBinding;
import com.budgetmate.app.utils.PinManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

public class UsernameSetupActivity extends AppCompatActivity {

    private ActivityUsernameSetupBinding binding;
    private PinManager pinManager;
    private String uid;
    private boolean setupCompleted = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding    = ActivityUsernameSetupBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        pinManager = new PinManager(this);
        uid        = getIntent().getStringExtra("uid");
        binding.btnContinue.setOnClickListener(v -> saveDetails());
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!setupCompleted) {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user != null) {
                user.delete(); // Remove the incomplete Firebase account entirely
            }
            FirebaseAuth.getInstance().signOut();
            pinManager.logout();
        }
    }

    @Override
    public void onBackPressed() {
        setupCompleted = false;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            user.delete();
        }
        FirebaseAuth.getInstance().signOut();
        pinManager.logout();
        super.onBackPressed();
    }

    private void saveDetails() {
        String username        = binding.etUsername.getText().toString().trim();
        String password        = binding.etPassword.getText().toString().trim();
        String confirmPassword = binding.etConfirmPassword.getText().toString().trim();

        if (TextUtils.isEmpty(username)) {
            Toast.makeText(this, "Please enter a username", Toast.LENGTH_SHORT).show(); return;
        }
        if (username.length() < 4) {
            Toast.makeText(this, "Username must be at least 4 characters", Toast.LENGTH_SHORT).show(); return;
        }
        if (username.length() > 16) {
            Toast.makeText(this, "Username must be at most 16 characters", Toast.LENGTH_SHORT).show(); return;
        }
        if (!username.matches("[a-zA-Z0-9]+")) {
            Toast.makeText(this, "Username must contain letters and numbers only", Toast.LENGTH_SHORT).show(); return;
        }
        if (TextUtils.isEmpty(password)) {
            Toast.makeText(this, "Please enter a password", Toast.LENGTH_SHORT).show(); return;
        }
        if (password.length() < 8) {
            Toast.makeText(this, "Password must be at least 8 characters", Toast.LENGTH_SHORT).show(); return;
        }
        if (!password.matches("[a-zA-Z0-9]+")) {
            Toast.makeText(this, "Password must not contain special characters", Toast.LENGTH_SHORT).show(); return;
        }
        if (!password.equals(confirmPassword)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show(); return;
        }

        binding.btnContinue.setEnabled(false);
        binding.btnContinue.setText("Saving…");

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Session expired. Please sign in again.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        user.updatePassword(password)
            .addOnSuccessListener(unused -> {
                setupCompleted = true;
                pinManager.saveUsername(username);
                java.util.Map<String, Object> data = new java.util.HashMap<>();
                data.put("username", username);
                FirebaseFirestore.getInstance()
                    .collection("users").document(uid)
                    .collection("profile").document("data")
                    .set(data, SetOptions.merge())
                    .addOnCompleteListener(task -> {
                        startActivity(new Intent(this, PinSetupActivity.class));
                        finish();
                    });
            })
            .addOnFailureListener(e -> {
                binding.btnContinue.setEnabled(true);
                binding.btnContinue.setText("Continue");
                Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            });
    }
}
