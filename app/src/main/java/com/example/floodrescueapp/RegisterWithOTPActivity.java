package com.example.floodrescueapp;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.database.FirebaseDatabase;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.security.MessageDigest;

public class RegisterWithOTPActivity extends AppCompatActivity {

    private static final String TAG = "RegisterWithOTPActivity";
    private static final int MAX_RETRIES = 3;

    private CardView step1Layout, step2Layout, step3Layout;
    private TextInputLayout nameInputLayout, phoneInputLayout, emailInputLayout, passwordInputLayout;
    private TextInputEditText nameEditText, phoneEditText, emailEditText, passwordEditText;
    private RadioGroup roleGroup;
    private Button sendPhoneOTPButton;

    private TextInputEditText phoneOTPEditText;
    private Button verifyPhoneOTPButton, resendPhoneOTPButton;
    private TextView phoneOTPStatusText;

    private TextInputEditText emailOTPEditText;
    private Button verifyEmailOTPButton, resendEmailOTPButton;
    private TextView emailOTPStatusText;

    private ProgressBar progressBar;
    private TextView backToLoginText;

    private String name, phone, email, password, role;
    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private String emailOTP;
    private int retryCount = 0;

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register_with_otp);

        mAuth = FirebaseAuth.getInstance();
        if (mAuth == null) {
            Log.e(TAG, "FirebaseAuth initialization failed!");
            Toast.makeText(this, "Firebase initialization error!", Toast.LENGTH_SHORT).show();
            return;
        }

        initViews();
        setupClickListeners();

        showStep(1);
    }

    private void initViews() {
        step1Layout = findViewById(R.id.step1_layout);
        nameInputLayout = findViewById(R.id.name_input_layout);
        nameEditText = findViewById(R.id.name_edit_text);
        phoneInputLayout = findViewById(R.id.phone_input_layout);
        phoneEditText = findViewById(R.id.phone_edit_text);
        emailInputLayout = findViewById(R.id.email_input_layout);
        emailEditText = findViewById(R.id.email_edit_text);
        passwordInputLayout = findViewById(R.id.password_input_layout);
        passwordEditText = findViewById(R.id.password_edit_text);
        roleGroup = findViewById(R.id.role_group);
        sendPhoneOTPButton = findViewById(R.id.send_phone_otp_button);

        step2Layout = findViewById(R.id.step2_layout);
        phoneOTPEditText = findViewById(R.id.phone_otp_edit_text);
        verifyPhoneOTPButton = findViewById(R.id.verify_phone_otp_button);
        resendPhoneOTPButton = findViewById(R.id.resend_phone_otp_button);
        phoneOTPStatusText = findViewById(R.id.phone_otp_status_text);

        step3Layout = findViewById(R.id.step3_layout);
        emailOTPEditText = findViewById(R.id.email_otp_edit_text);
        verifyEmailOTPButton = findViewById(R.id.verify_email_otp_button);
        resendEmailOTPButton = findViewById(R.id.resend_email_otp_button);
        emailOTPStatusText = findViewById(R.id.email_otp_status_text);

        progressBar = findViewById(R.id.progress_bar);
        backToLoginText = findViewById(R.id.back_to_login_text);

        if (sendPhoneOTPButton == null) {
            Log.e(TAG, "sendPhoneOTPButton not found in layout!");
            Toast.makeText(this, "UI initialization error!", Toast.LENGTH_SHORT).show();
        }
    }

    private void setupClickListeners() {
        sendPhoneOTPButton.setOnClickListener(v -> {
            try {
                validateAndSendPhoneOTP();
            } catch (Exception e) {
                Log.e(TAG, "Error in validateAndSendPhoneOTP: " + e.getMessage());
                Toast.makeText(this, "An error occurred: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        verifyPhoneOTPButton.setOnClickListener(v -> verifyPhoneOTP());
        resendPhoneOTPButton.setOnClickListener(v -> resendPhoneOTP());
        verifyEmailOTPButton.setOnClickListener(v -> verifyEmailOTP());
        backToLoginText.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void showStep(int step) {
        step1Layout.setVisibility(step == 1 ? View.VISIBLE : View.GONE);
        step2Layout.setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        step3Layout.setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }

    private void validateAndSendPhoneOTP() {
        if (nameEditText == null || phoneEditText == null || emailEditText == null || passwordEditText == null || roleGroup == null) {
            Log.e(TAG, "One or more views are null!");
            Toast.makeText(this, "UI error, please restart the app!", Toast.LENGTH_SHORT).show();
            return;
        }

        name = nameEditText.getText().toString().trim();
        phone = phoneEditText.getText().toString().trim();
        email = emailEditText.getText().toString().trim();
        password = passwordEditText.getText().toString().trim();

        int selectedRoleId = roleGroup.getCheckedRadioButtonId();
        role = selectedRoleId == R.id.role_victim ? "victim" : "rescue_team";

        if (TextUtils.isEmpty(name) || name.length() < 3) {
            nameInputLayout.setError("Name must be at least 3 characters");
            return;
        }

        if (TextUtils.isEmpty(phone) || phone.length() != 10) {
            phoneInputLayout.setError("Enter valid 10-digit phone number");
            return;
        }

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInputLayout.setError("Enter valid email");
            return;
        }

        if (TextUtils.isEmpty(password) || password.length() < 6) {
            passwordInputLayout.setError("Password must be at least 6 characters");
            return;
        }

        if (TextUtils.isEmpty(role)) {
            Toast.makeText(this, "Please select a role", Toast.LENGTH_SHORT).show();
            return;
        }

        // Network check
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
        if (activeNetwork == null || !activeNetwork.isConnected()) {
            Toast.makeText(this, "No internet connection. Please check your network!", Toast.LENGTH_LONG).show();
            return;
        }

        String formattedPhone = "+91" + phone;
        sendPhoneOTP(formattedPhone);
    }

    private void sendPhoneOTP(String phoneNumber) {
        showLoading(true);

        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(mAuth)
                .setPhoneNumber(phoneNumber)
                .setTimeout(90L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {
                        showLoading(false);
                        Log.d(TAG, "onVerificationCompleted: Auto-verification triggered for " + phoneNumber);
                        Toast.makeText(RegisterWithOTPActivity.this, "Phone auto-verified!", Toast.LENGTH_SHORT).show();
                        proceedToEmailVerification();
                    }

                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException e) {
                        showLoading(false);
                        Log.e(TAG, "onVerificationFailed: " + e.getMessage());
                        if (e.getMessage().contains("network") || e.getMessage().contains("host")) {
                            retryCount++;
                            if (retryCount <= MAX_RETRIES) {
                                Toast.makeText(RegisterWithOTPActivity.this, "Network error, retrying... (Attempt " + retryCount + " of " + MAX_RETRIES + ")", Toast.LENGTH_SHORT).show();
                                new Handler().postDelayed(() -> sendPhoneOTP(phoneNumber), 2000);
                            } else {
                                Toast.makeText(RegisterWithOTPActivity.this, "Max retries reached. Check your internet connection.", Toast.LENGTH_LONG).show();
                                retryCount = 0;
                            }
                        } else {
                            Toast.makeText(RegisterWithOTPActivity.this, "Verification failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onCodeSent(@NonNull String s, @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        showLoading(false);
                        verificationId = s;
                        resendToken = token;
                        showStep(2);
                        Log.d(TAG, "onCodeSent: OTP sent to " + phoneNumber);
                        Toast.makeText(RegisterWithOTPActivity.this, "OTP sent to " + phoneNumber, Toast.LENGTH_SHORT).show();
                        retryCount = 0;
                    }
                })
                .build();

        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void verifyPhoneOTP() {
        String code = phoneOTPEditText.getText().toString().trim();

        if (TextUtils.isEmpty(code) || code.length() != 6) {
            Toast.makeText(this, "Enter valid 6-digit OTP", Toast.LENGTH_SHORT).show();
            return;
        }

        showLoading(true);

        PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, code);

        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    showLoading(false);
                    if (task.isSuccessful()) {
                        phoneOTPStatusText.setText("✓ Phone Verified");
                        phoneOTPStatusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                        Toast.makeText(this, "Phone verified successfully!", Toast.LENGTH_SHORT).show();
                        mAuth.signOut();
                        proceedToEmailVerification();
                    } else {
                        Toast.makeText(this, "Invalid OTP: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void resendPhoneOTP() {
        String formattedPhone = "+91" + phone;
        sendPhoneOTP(formattedPhone);
    }

    private void proceedToEmailVerification() {
        showStep(3);
        sendEmailOTP();
    }

    private void sendEmailOTP() {
        showLoading(true);

        emailOTP = String.format("%06d", new Random().nextInt(999999));

        new Thread(() -> {
            try {
                EmailSender.sendEmail(
                        email,
                        "Flood Rescue App - Email Verification",
                        "Your OTP for email verification is: " + emailOTP +
                                "\n\nThis OTP is valid for 10 minutes.\n\nThank you for registering!"
                );

                runOnUiThread(() -> {
                    showLoading(false);
                    Toast.makeText(this, "OTP sent to " + email, Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to send email: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void verifyEmailOTP() {
        String code = emailOTPEditText.getText().toString().trim();

        if (TextUtils.isEmpty(code)) {
            Toast.makeText(this, "Enter OTP", Toast.LENGTH_SHORT).show();
            return;
        }

        if (code.equals(emailOTP)) {
            emailOTPStatusText.setText("✓ Email Verified");
            emailOTPStatusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            Toast.makeText(this, "Email verified successfully!", Toast.LENGTH_SHORT).show();
            createUserAccount();
        } else {
            Toast.makeText(this, "Invalid OTP", Toast.LENGTH_SHORT).show();
        }
    }

    private void createUserAccount() {
        showLoading(true);

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        String uid = mAuth.getCurrentUser().getUid();
                        saveUserDataToDatabase(uid);
                    } else {
                        showLoading(false);
                        Toast.makeText(this, "Account creation failed: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void saveUserDataToDatabase(String uid) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("name", name);
        userData.put("email", email);
        userData.put("phone", phone);
        userData.put("role", role);
        userData.put("created_at", System.currentTimeMillis());

        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .setValue(userData)
                .addOnCompleteListener(task -> {
                    showLoading(false);
                    if (task.isSuccessful()) {
                        Toast.makeText(this, "Registration successful!", Toast.LENGTH_SHORT).show();
                        redirectToApp();
                    } else {
                        Toast.makeText(this, "Error saving user data", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void redirectToApp() {
        Intent intent;
        if ("rescue_team".equals(role)) {
            intent = new Intent(this, RescueDashboardActivity.class);
        } else {
            intent = new Intent(this, MainActivity.class);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }


    private void showLoading(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        sendPhoneOTPButton.setEnabled(!show);
        verifyPhoneOTPButton.setEnabled(!show);
        verifyEmailOTPButton.setEnabled(!show);
    }
}