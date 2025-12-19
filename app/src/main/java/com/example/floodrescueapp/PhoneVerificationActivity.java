package com.example.floodrescueapp;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.FirebaseException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class PhoneVerificationActivity extends AppCompatActivity {

    private EditText phoneEditText, otpEditText;
    private Button sendOtpButton, verifyOtpButton;
    private RadioGroup roleGroup;
    private ProgressBar progressBar;
    private TextView statusText;

    private FirebaseAuth mAuth;
    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private String userId, name, email, phoneNumber;

    private boolean isOtpSent = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_phone_verification);

        mAuth = FirebaseAuth.getInstance();

        // Get data from previous activity
        userId = getIntent().getStringExtra("userId");
        name = getIntent().getStringExtra("name");
        email = getIntent().getStringExtra("email");

        // Safety check
        if (userId == null || name == null || email == null) {
            Toast.makeText(this, "User data missing. Please try again.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupClickListeners();
    }

    private void initViews() {
        phoneEditText = findViewById(R.id.phone_edit_text);
        otpEditText = findViewById(R.id.otp_edit_text);
        sendOtpButton = findViewById(R.id.send_otp_button);
        verifyOtpButton = findViewById(R.id.verify_otp_button);
        roleGroup = findViewById(R.id.role_group);
        progressBar = findViewById(R.id.progress_bar);
        statusText = findViewById(R.id.status_text);

        // Initially hide OTP field
        otpEditText.setVisibility(View.GONE);
        verifyOtpButton.setVisibility(View.GONE);
    }

    private void setupClickListeners() {
        sendOtpButton.setOnClickListener(v -> sendPhoneOTP());
        verifyOtpButton.setOnClickListener(v -> verifyPhoneOTP());
    }

    private void sendPhoneOTP() {
        phoneNumber = phoneEditText.getText().toString().trim();

        if (TextUtils.isEmpty(phoneNumber) || phoneNumber.length() < 10) {
            Toast.makeText(this, "Enter valid 10-digit phone number", Toast.LENGTH_SHORT).show();
            return;
        }

        String formattedPhone = "+91" + phoneNumber;
        showLoading(true);
        isOtpSent = true;

        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(mAuth)
                .setPhoneNumber(formattedPhone)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {

                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {
                        showLoading(false);
                        statusText.setText("Phone verified automatically!");
                        signInWithPhoneAuthCredential(credential);
                    }

                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException e) {
                        showLoading(false);
                        isOtpSent = false;
                        String errorMsg = e.getMessage() != null ? e.getMessage() : "Unknown error";
                        Toast.makeText(PhoneVerificationActivity.this,
                                "Verification failed: " + errorMsg, Toast.LENGTH_LONG).show();

                        if (errorMsg.contains("blocked") || errorMsg.contains("quota")) {
                            statusText.setText("Too many requests. Try again later.");
                        } else {
                            statusText.setText("Failed to send OTP");
                        }
                    }

                    @Override
                    public void onCodeSent(@NonNull String s,
                                           @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        showLoading(false);
                        verificationId = s;
                        resendToken = token;
                        otpEditText.setVisibility(View.VISIBLE);
                        verifyOtpButton.setVisibility(View.VISIBLE);
                        statusText.setText("OTP sent to +91" + phoneNumber);
                        Toast.makeText(PhoneVerificationActivity.this, "OTP Sent!", Toast.LENGTH_SHORT).show();
                    }
                })
                .build();

        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void verifyPhoneOTP() {
        String code = otpEditText.getText().toString().trim();

        if (TextUtils.isEmpty(code) || code.length() != 6) {
            Toast.makeText(this, "Enter valid 6-digit OTP", Toast.LENGTH_SHORT).show();
            return;
        }

        if (verificationId == null) {
            Toast.makeText(this, "OTP not sent. Please try again.", Toast.LENGTH_SHORT).show();
            return;
        }

        showLoading(true);
        PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, code);
        signInWithPhoneAuthCredential(credential);
    }

    private void signInWithPhoneAuthCredential(PhoneAuthCredential credential) {
        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    showLoading(false);
                    if (task.isSuccessful()) {
                        statusText.setText("Phone Verified Successfully");
                        statusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                        completeRegistration();
                    } else {
                        Toast.makeText(this, "Invalid OTP. Please try again.", Toast.LENGTH_SHORT).show();
                        statusText.setText("Verification failed");
                    }
                });
    }

    private void completeRegistration() {
        int selectedRoleId = roleGroup.getCheckedRadioButtonId();
        final String role = (selectedRoleId == R.id.role_rescue_team) ? "rescue_team" : "victim";

        Map<String, Object> userData = new HashMap<>();
        userData.put("name", name);
        userData.put("email", email);
        userData.put("phone", phoneNumber);
        userData.put("role", role);
        userData.put("created_at", System.currentTimeMillis());
        userData.put("auth_provider", "phone");

        FirebaseDatabase.getInstance().getReference("users").child(userId)
                .setValue(userData)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Registration completed!", Toast.LENGTH_SHORT).show();

                    Intent intent = role.equals("rescue_team")
                            ? new Intent(this, RescueDashboardActivity.class)
                            : new Intent(this, MainActivity.class);

                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to save data: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void showLoading(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        sendOtpButton.setEnabled(!show && !isOtpSent);
        verifyOtpButton.setEnabled(!show);
    }
}