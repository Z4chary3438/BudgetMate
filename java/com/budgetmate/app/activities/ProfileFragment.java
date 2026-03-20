package com.budgetmate.app.activities;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.budgetmate.app.databinding.FragmentProfileBinding;
import com.budgetmate.app.utils.PinManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private PinManager pinManager;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        pinManager = new PinManager(requireContext());

        binding.btnBack.setOnClickListener(v -> requireActivity().onBackPressed());

        loadProfile();

        // Name is read-only — no click listener
        // Username is editable
        binding.rowUsername.setOnClickListener(v -> editUsername());
        // Email is read-only — no click listener
    }

    private void loadProfile() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        String email    = "";
        String username = pinManager.getUsername();

        if (user != null) {
            email = user.getEmail() != null ? user.getEmail() : "";
            if (!email.isEmpty()) pinManager.saveUserEmail(email);
        } else {
            email = pinManager.getUserEmail();
        }

        binding.tvUsername.setText(username.isEmpty() ? "—" : username);
        binding.tvEmail.setText(email.isEmpty()   ? "—" : email);
        binding.tvInitials.setText(getInitials(username));
    }

    private void editUsername() {
        String current = pinManager.getUsername();

        EditText et = new EditText(requireContext());
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        et.setText(current);
        et.setSelection(current.length());
        boolean isNight = (requireContext().getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        et.setTextColor(isNight ? 0xFFFFFFFF : 0xFF000000);
        et.setHintTextColor(0xFF9E9E9E);
        et.setHint("Min. 4, Max. 16 characters");
        et.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        et.setSingleLine(true);

        LinearLayout container = new LinearLayout(requireContext());
        container.setPadding(48, 16, 48, 0);
        container.addView(et);

        new AlertDialog.Builder(requireContext())
            .setTitle("Edit Username")
            .setView(container)
            .setPositiveButton("Save", (d, w) -> {
                String newUsername = et.getText().toString().trim();
                if (newUsername.isEmpty()) {
                    Toast.makeText(requireContext(), "Username cannot be empty", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (newUsername.length() < 4) {
                    Toast.makeText(requireContext(), "Username must be at least 4 characters", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (newUsername.length() > 16) {
                    Toast.makeText(requireContext(), "Username must be at most 16 characters", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!newUsername.matches("[a-zA-Z0-9]+")) {
                    Toast.makeText(requireContext(), "Username must contain letters and numbers only — no special characters", Toast.LENGTH_LONG).show();
                    return;
                }
                pinManager.saveUsername(newUsername);

                // Sync to Firestore so other devices get the update
                com.google.firebase.auth.FirebaseUser user2 =
                        com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                if (user2 != null) {
                    java.util.Map<String, Object> data = new java.util.HashMap<>();
                    data.put("username", newUsername);
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection("users").document(user2.getUid())
                        .collection("profile").document("data")
                        .set(data, com.google.firebase.firestore.SetOptions.merge());
                }
                loadProfile();
                Toast.makeText(requireContext(), "Username updated", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private String getInitials(String name) {
        if (name == null || name.isEmpty()) return "?";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return String.valueOf(parts[0].charAt(0)).toUpperCase();
        return (String.valueOf(parts[0].charAt(0)) + String.valueOf(parts[parts.length - 1].charAt(0))).toUpperCase();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
