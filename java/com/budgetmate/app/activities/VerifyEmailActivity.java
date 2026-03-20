package com.budgetmate.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.budgetmate.app.databinding.ActivityVerifyEmailBinding;
import com.budgetmate.app.utils.PinManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class VerifyEmailActivity extends AppCompatActivity {

    private ActivityVerifyEmailBinding binding;
    private FirebaseAuth auth;
    private String email;
    private String password;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityVerifyEmailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        auth = FirebaseAuth.getInstance();

        email    = getIntent().getStringExtra("email");
        password = getIntent().getStringExtra("password");

        if (email != null) {
            binding.tvVerifyEmail.setText("A verification link has been sent to:\n" + email);
        }

        binding.btnCheckVerified.setOnClickListener(v -> checkVerification());
        binding.btnResend.setOnClickListener(v -> resendEmail());
        binding.btnBackToLogin.setOnClickListener(v -> {
            auth.signOut();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void checkVerification() {
        if (email == null || password == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        binding.btnCheckVerified.setEnabled(false);
        binding.btnCheckVerified.setText("Checking…");

        // Sign in temporarily to check verification status
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener(result -> {
                FirebaseUser user = result.getUser();
                // Reload to get fresh verification status from server
                user.reload().addOnSuccessListener(unused -> {
                    if (user.isEmailVerified()) {
                        Toast.makeText(this, "Email verified! Setting up your account…", Toast.LENGTH_SHORT).show();
                        new PinManager(this).setLoggedIn(true);
                        startActivity(new Intent(this, PinSetupActivity.class));
                        finish();
                    } else {
                        auth.signOut();
                        binding.btnCheckVerified.setEnabled(true);
                        binding.btnCheckVerified.setText("I've Verified My Email");
                        Toast.makeText(this, "Email not verified yet. Please click the link in your inbox.", Toast.LENGTH_LONG).show();
                    }
                }).addOnFailureListener(e -> {
                    auth.signOut();
                    binding.btnCheckVerified.setEnabled(true);
                    binding.btnCheckVerified.setText("I've Verified My Email");
                    Toast.makeText(this, "Could not check status. Please try again.", Toast.LENGTH_SHORT).show();
                });
            })
            .addOnFailureListener(e -> {
                binding.btnCheckVerified.setEnabled(true);
                binding.btnCheckVerified.setText("I've Verified My Email");
                Toast.makeText(this, "Could not check verification. Try again.", Toast.LENGTH_SHORT).show();
            });
    }

    private void resendEmail() {
        if (email == null || password == null) return;

        binding.btnResend.setEnabled(false);
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener(result -> {
                result.getUser().sendEmailVerification()
                    .addOnSuccessListener(unused -> {
                        auth.signOut();
                        binding.btnResend.setEnabled(true);
                        Toast.makeText(this, "Verification email resent! Check your inbox.", Toast.LENGTH_LONG).show();
                    })
                    .addOnFailureListener(e -> {
                        auth.signOut();
                        binding.btnResend.setEnabled(true);
                        Toast.makeText(this, "Failed to resend: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
            })
            .addOnFailureListener(e -> {
                binding.btnResend.setEnabled(true);
                Toast.makeText(this, "Failed to resend. Try again.", Toast.LENGTH_SHORT).show();
            });
    }
}
