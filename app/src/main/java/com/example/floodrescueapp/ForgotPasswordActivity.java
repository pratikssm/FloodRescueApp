package com.example.floodrescueapp;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.FirebaseException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Forgot Password Activity
 * Reset password using Phone OTP or Email OTP
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    private LinearLayout step1Layout, step2Layout, step3Layout;
    private RadioGroup methodGroup;
    private RadioButton phoneMethodRadio, emailMethodRadio;
    private EditText identifierEditText;
    private Button sendOTPButton;

    private EditText otpEditText;
    private Button verifyOTPButton, resendOTPButton;
    private TextView otpStatusText;

    private EditText newPasswordEditText, confirmPasswordEditText;
    private Button resetPasswordButton;

    private ProgressBar progressBar;
    private TextView backToLoginText;

    private String method;
    private String identifier;
    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private String emailOTP;
    private String userEmail;

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        mAuth = FirebaseAuth.getInstance();

        initViews();
        setupClickListeners();
        showStep(1);
    }

    private void initViews() {
        step1Layout = findViewById(R.id.step1_layout);
        methodGroup = findViewById(R.id.method_group);
        phoneMethodRadio = findViewById(R.id.phone_method_radio);
        emailMethodRadio = findViewById(R.id.email_method_radio);
        identifierEditText = findViewById(R.id.identifier_edit_text);
        sendOTPButton = findViewById(R.id.send_otp_button);

        step2Layout = findViewById(R.id.step2_layout);
        otpEditText = findViewById(R.id.otp_edit_text);
        verifyOTPButton = findViewById(R.id.verify_otp_button);
        resendOTPButton = findViewById(R.id.resend_otp_button);
        otpStatusText = findViewById(R.id.otp_status_text);

        step3Layout = findViewById(R.id.step3_layout);
        newPasswordEditText = findViewById(R.id.new_password_edit_text);
        confirmPasswordEditText = findViewById(R.id.confirm_password_edit_text);
        resetPasswordButton = findViewById(R.id.reset_password_button);

        progressBar = findViewById(R.id.progress_bar);
        backToLoginText = findViewById(R.id.back_to_login_text);
    }

    private void setupClickListeners() {
        sendOTPButton.setOnClickListener(v -> sendOTP());
        verifyOTPButton.setOnClickListener(v -> verifyOTP());
        resendOTPButton.setOnClickListener(v -> sendOTP());
        resetPasswordButton.setOnClickListener(v -> resetPassword());
        backToLoginText.setOnClickListener(v -> finish());

        methodGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.phone_method_radio) {
                identifierEditText.setHint("Enter your phone number");
            } else {
                identifierEditText.setHint("Enter your email");
            }
        });
    }

    private void showStep(int step) {
        step1Layout.setVisibility(step == 1 ? View.VISIBLE : View.GONE);
        step2Layout.setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        step3Layout.setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }

    private void sendOTP() {
        identifier = identifierEditText.getText().toString().trim();
        int selectedMethodId = methodGroup.getCheckedRadioButtonId();

        if (selectedMethodId == R.id.phone_method_radio) {
            method = "phone";
            if (TextUtils.isEmpty(identifier) || identifier.length() < 10) {
                Toast.makeText(this, "Enter valid phone number", Toast.LENGTH_SHORT).show();
                return;
            }
            sendPhoneOTP();
        } else {
            method = "email";
            if (TextUtils.isEmpty(identifier) || !Patterns.EMAIL_ADDRESS.matcher(identifier).matches()) {
                Toast.makeText(this, "Enter valid email", Toast.LENGTH_SHORT).show();
                return;
            }
            sendEmailOTP();
        }
    }

    private void sendPhoneOTP() {
        showLoading(true);
        String formattedPhone = "+91" + identifier;

        PhoneAuthOptions options = PhoneAuthOptions.newBuilder(mAuth)
                .setPhoneNumber(formattedPhone)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {
                        showLoading(false);
                        getUserEmailFromPhone();
                    }

                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException e) {
                        showLoading(false);
                        Toast.makeText(ForgotPasswordActivity.this,
                                "Verification failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onCodeSent(@NonNull String s, @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        showLoading(false);
                        verificationId = s;
                        resendToken = token;
                        showStep(2);
                        Toast.makeText(ForgotPasswordActivity.this,
                                "OTP sent to " + formattedPhone, Toast.LENGTH_SHORT).show();
                    }
                })
                .build();

        PhoneAuthProvider.verifyPhoneNumber(options);
    }

    private void sendEmailOTP() {
        showLoading(true);

        emailOTP = String.format("%06d", new Random().nextInt(999999));

        new Thread(() -> {
            try {
                EmailSender.sendEmail(
                        identifier,
                        "Password Reset - Flood Rescue App",
                        "Your OTP for password reset is: " + emailOTP +
                                "\n\nIf you didn't request this, please ignore this email."
                );

                runOnUiThread(() -> {
                    showLoading(false);
                    showStep(2);
                    Toast.makeText(this, "OTP sent to " + identifier, Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to send email: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void verifyOTP() {
        String code = otpEditText.getText().toString().trim();

        if (TextUtils.isEmpty(code)) {
            Toast.makeText(this, "Enter OTP", Toast.LENGTH_SHORT).show();
            return;
        }

        if (method.equals("phone")) {
            verifyPhoneOTP(code);
        } else {
            verifyEmailOTP(code);
        }
    }

    private void verifyPhoneOTP(String code) {
        showLoading(true);

        PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, code);

        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(task -> {
                    showLoading(false);
                    if (task.isSuccessful()) {
                        otpStatusText.setText("✓ OTP Verified");
                        otpStatusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                        Toast.makeText(this, "OTP verified!", Toast.LENGTH_SHORT).show();
                        getUserEmailFromPhone();
                    } else {
                        Toast.makeText(this, "Invalid OTP", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void getUserEmailFromPhone() {
        showLoading(true);

        FirebaseDatabase.getInstance().getReference("users")
                .orderByChild("phone")
                .equalTo(identifier)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                        showLoading(false);
                        if (dataSnapshot.exists()) {
                            for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                                userEmail = snapshot.child("email").getValue(String.class);
                                showStep(3);
                                break;
                            }
                        } else {
                            Toast.makeText(ForgotPasswordActivity.this,
                                    "No account found with this phone number", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError databaseError) {
                        showLoading(false);
                        Toast.makeText(ForgotPasswordActivity.this,
                                "Error: " + databaseError.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void verifyEmailOTP(String code) {
        if (code.equals(emailOTP)) {
            otpStatusText.setText("✓ OTP Verified");
            otpStatusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            Toast.makeText(this, "OTP verified!", Toast.LENGTH_SHORT).show();
            userEmail = identifier;
            showStep(3);
        } else {
            Toast.makeText(this, "Invalid OTP", Toast.LENGTH_SHORT).show();
        }
    }

    private void resetPassword() {
        String newPassword = newPasswordEditText.getText().toString().trim();
        String confirmPassword = confirmPasswordEditText.getText().toString().trim();

        if (TextUtils.isEmpty(newPassword) || newPassword.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }

        showLoading(true);

        mAuth.sendPasswordResetEmail(userEmail)
                .addOnCompleteListener(task -> {
                    showLoading(false);
                    if (task.isSuccessful()) {
                        Toast.makeText(this,
                                "Password reset email sent to " + userEmail +
                                        ". Please check your inbox and follow the link.",
                                Toast.LENGTH_LONG).show();
                        finish();
                    } else {
                        Toast.makeText(this,
                                "Failed to send reset email: " + task.getException().getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showLoading(boolean show) {
        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        sendOTPButton.setEnabled(!show);
        verifyOTPButton.setEnabled(!show);
        resetPasswordButton.setEnabled(!show);
    }
}