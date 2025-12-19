package com.example.floodrescueapp;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Change Password Activity
 * Allows user to change password from profile screen
 * Requires current password for security
 */
public class ChangePasswordActivity extends AppCompatActivity {

    private TextInputLayout currentPasswordLayout, newPasswordLayout, confirmPasswordLayout;
    private TextInputEditText currentPasswordEditText, newPasswordEditText, confirmPasswordEditText;
    private Button changePasswordButton;
    private ProgressBar progressBar;

    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_change_password);

        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();

        // Safety: Agar user null hai
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupClickListeners();
    }

    private void initViews() {
        currentPasswordLayout = findViewById(R.id.current_password_layout);
        currentPasswordEditText = findViewById(R.id.current_password_edit_text);
        newPasswordLayout = findViewById(R.id.new_password_layout);
        newPasswordEditText = findViewById(R.id.new_password_edit_text);
        confirmPasswordLayout = findViewById(R.id.confirm_password_layout);
        confirmPasswordEditText = findViewById(R.id.confirm_password_edit_text);
        changePasswordButton = findViewById(R.id.change_password_button);
        progressBar = findViewById(R.id.progress_bar);
    }

    private void setupClickListeners() {
        changePasswordButton.setOnClickListener(v -> validateAndChangePassword());
    }

    private void validateAndChangePassword() {
        String currentPassword = currentPasswordEditText.getText().toString().trim();
        String newPassword = newPasswordEditText.getText().toString().trim();
        String confirmPassword = confirmPasswordEditText.getText().toString().trim();

        // Reset errors
        currentPasswordLayout.setError(null);
        newPasswordLayout.setError(null);
        confirmPasswordLayout.setError(null);

        if (TextUtils.isEmpty(currentPassword)) {
            currentPasswordLayout.setError("Enter current password");
            return;
        }

        if (TextUtils.isEmpty(newPassword) || newPassword.length() < 6) {
            newPasswordLayout.setError("Password must be at least 6 characters");
            return;
        }

        if (currentPassword.equals(newPassword)) {
            newPasswordLayout.setError("New password must be different");
            return;
        }

        if (TextUtils.isEmpty(confirmPassword)) {
            confirmPasswordLayout.setError("Confirm your new password");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            confirmPasswordLayout.setError("Passwords do not match");
            return;
        }

        changePassword(currentPassword, newPassword);
    }

    private void changePassword(String currentPassword, String newPassword) {
        showLoading(true);

        String email = currentUser.getEmail();
        if (email == null) {
            showLoading(false);
            Toast.makeText(this, "User email not found", Toast.LENGTH_SHORT).show();
            return;
        }

        AuthCredential credential = EmailAuthProvider.getCredential(email, currentPassword);

        currentUser.reauthenticate(credential)
                .addOnSuccessListener(aVoid -> updatePassword(newPassword))
                .addOnFailureListener(e -> {
                    showLoading(false);
                    currentPasswordLayout.setError("Current password is incorrect");
                    Toast.makeText(this, "Authentication failed: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void updatePassword(String newPassword) {
        currentUser.updatePassword(newPassword)
                .addOnSuccessListener(aVoid -> {
                    showLoading(false);
                    Toast.makeText(this, "Password changed successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    String error = e.getMessage() != null ? e.getMessage() : "Unknown error";
                    Toast.makeText(this, "Failed to change password: " + error, Toast.LENGTH_LONG).show();
                });
    }

    private void showLoading(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        changePasswordButton.setEnabled(!show);
        currentPasswordEditText.setEnabled(!show);
        newPasswordEditText.setEnabled(!show);
        confirmPasswordEditText.setEnabled(!show);
    }
}