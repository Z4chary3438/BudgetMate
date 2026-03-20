package com.budgetmate.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.budgetmate.app.databinding.ActivityLoginBinding;
import com.budgetmate.app.utils.PinManager;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private FirebaseAuth auth;
    private PinManager pinManager;
    private boolean isSwitching = false;
    private GoogleSignInClient googleSignInClient;

    private final ActivityResultLauncher<Intent> googleLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                try {
                    GoogleSignInAccount account = GoogleSignIn
                            .getSignedInAccountFromIntent(result.getData())
                            .getResult(ApiException.class);
                    firebaseAuthWithGoogle(account);
                } catch (ApiException e) {
                    Toast.makeText(this, "Google Sign-In failed: " + e.getStatusCode(), Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding    = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        auth       = FirebaseAuth.getInstance();
        pinManager = new PinManager(this);

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken("943705387707-rrakmrqa7bj1e8qbpisnr0deunra9bug.apps.googleusercontent.com")
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(this, gso);

        String prefillEmail = getIntent().getStringExtra("prefill_email");
        isSwitching = prefillEmail != null && !prefillEmail.isEmpty();
        if (isSwitching) {
            binding.etEmail.setText(prefillEmail);
            binding.etEmail.setEnabled(false);
            binding.etPassword.requestFocus();
        }

        binding.btnLogin.setOnClickListener(v -> attemptLogin());
        binding.btnLoginWithPin.setOnClickListener(v ->
                startActivity(new Intent(this, PinLoginActivity.class)));
        binding.btnGoogleSignIn.setOnClickListener(v -> {
            googleSignInClient.signOut().addOnCompleteListener(task ->
                    googleLauncher.launch(googleSignInClient.getSignInIntent()));
        });
    }

    private void firebaseAuthWithGoogle(GoogleSignInAccount account) {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(account.getIdToken(), null))
                .addOnSuccessListener(result -> {
                    String uid         = result.getUser().getUid();
                    String email       = result.getUser().getEmail();
                    String displayName = result.getUser().getDisplayName();

                    pinManager.saveUserEmail(email);
                    pinManager.addSavedAccount(email);
                    if (displayName != null) pinManager.saveUserName(displayName);
                    pinManager.setLoggedIn(true);

                    // Always check Firestore for username — if missing, setup is incomplete
                    FirebaseFirestore.getInstance()
                            .collection("users").document(uid)
                            .collection("profile").document("data")
                            .get()
                            .addOnSuccessListener(doc -> {
                                String username = doc.exists() ? doc.getString("username") : null;
                                if (username == null || username.isEmpty()) {
                                    // Account incomplete — go to setup
                                    java.util.Map<String, Object> profileData = new java.util.HashMap<>();
                                    profileData.put("name", displayName != null ? displayName : "");
                                    profileData.put("email", email);
                                    FirebaseFirestore.getInstance()
                                            .collection("users").document(uid)
                                            .collection("profile").document("data")
                                            .set(profileData);
                                    Intent intent = new Intent(this, UsernameSetupActivity.class);
                                    intent.putExtra("uid", uid);
                                    startActivity(intent);
                                    finish();
                                } else {
                                    // Account complete — restore and navigate
                                    pinManager.saveUsername(username);
                                    if (doc.getString("pinHash") != null)
                                        pinManager.restorePinHash(doc.getString("pinHash"));
                                    navigateAfterLogin(true);
                                }
                            })
                            .addOnFailureListener(e -> navigateAfterLogin(false));
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Sign-in failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void attemptLogin() {
        String email    = binding.etEmail.getText().toString().trim();
        String password = binding.etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show(); return;
        }
        if (password.length() < 8) {
            Toast.makeText(this, "Password must be at least 8 characters", Toast.LENGTH_SHORT).show(); return;
        }
        if (!password.matches("[a-zA-Z0-9]+")) {
            Toast.makeText(this, "Password must not contain special characters", Toast.LENGTH_SHORT).show(); return;
        }

        binding.btnLogin.setEnabled(false);
        binding.btnLogin.setText("Signing in…");

        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (!result.getUser().isEmailVerified()) {
                        result.getUser().delete().addOnCompleteListener(deleteTask -> {
                            auth.signOut();
                            binding.btnLogin.setEnabled(true);
                            binding.btnLogin.setText("Login");
                            new androidx.appcompat.app.AlertDialog.Builder(this)
                                    .setTitle("Email Not Verified")
                                    .setMessage("Your email was not verified. Your account has been removed. Please sign up again and verify your email.")
                                    .setPositiveButton("OK", null)
                                    .setNegativeButton("OK", null)
                                    .show();
                        });
                        return;
                    }

                    if (result.getUser().getDisplayName() != null
                            && !result.getUser().getDisplayName().isEmpty()) {
                        pinManager.saveUserName(result.getUser().getDisplayName());
                    }
                    pinManager.saveUserEmail(email);
                    pinManager.addSavedAccount(email);
                    pinManager.setLoggedIn(true);

                    String uid = result.getUser().getUid();
                    FirebaseFirestore.getInstance()
                            .collection("users").document(uid)
                            .collection("profile").document("data")
                            .get()
                            .addOnSuccessListener(doc -> {
                                boolean accountExistsInFirestore = false;
                                if (doc.exists()) {
                                    if (doc.getString("username") != null) {
                                        pinManager.saveUsername(doc.getString("username"));
                                        accountExistsInFirestore = true;
                                    }
                                    if (doc.getString("pinHash") != null)
                                        pinManager.restorePinHash(doc.getString("pinHash"));
                                }
                                navigateAfterLogin(accountExistsInFirestore);
                            })
                            .addOnFailureListener(e -> navigateAfterLogin(false));
                })
                .addOnFailureListener(e -> {
                    binding.btnLogin.setEnabled(true);
                    binding.btnLogin.setText("Login");
                    Toast.makeText(this, "Login failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void navigateAfterLogin(boolean accountExistsInFirestore) {
        if (isSwitching) {
            startActivity(new Intent(this, PinLoginActivity.class));
        } else if (pinManager.hasPin()) {
            startActivity(new Intent(this, PinLoginActivity.class));
        } else if (accountExistsInFirestore) {
            startActivity(new Intent(this, PinLoginActivity.class));
        } else {
            startActivity(new Intent(this, PinSetupActivity.class));
        }
        finish();
    }
}