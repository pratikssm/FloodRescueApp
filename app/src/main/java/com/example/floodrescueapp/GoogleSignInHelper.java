package com.example.floodrescueapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import androidx.activity.result.ActivityResultLauncher;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.HashMap;
import java.util.Map;

/**
 * Google Sign-In Helper Class
 * Handles Google authentication and Firebase linking
 */
public class GoogleSignInHelper {

    private Context context;
    private GoogleSignInClient googleSignInClient;
    private FirebaseAuth mAuth;
    private GoogleSignInCallback callback;

    public interface GoogleSignInCallback {
        void onSignInSuccess(boolean isNewUser, String userId);
        void onSignInFailed(String error);
        void onNeedPhoneVerification(String userId, String name, String email);
    }

    public GoogleSignInHelper(Context context, GoogleSignInCallback callback) {
        this.context = context;
        this.callback = callback;
        this.mAuth = FirebaseAuth.getInstance();

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(context.getString(R.string.default_web_client_id))
                .requestEmail()
                .requestProfile()
                .build();

        googleSignInClient = GoogleSignIn.getClient(context, gso);
    }

    public Intent getSignInIntent() {
        return googleSignInClient.getSignInIntent();
    }

    public void handleSignInResult(Intent data) {
        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
        try {
            GoogleSignInAccount account = task.getResult(ApiException.class);
            if (account != null) {
                firebaseAuthWithGoogle(account);
            }
        } catch (ApiException e) {
            callback.onSignInFailed("Google sign-in failed: " + e.getMessage());
        }
    }

    private void firebaseAuthWithGoogle(GoogleSignInAccount account) {
        AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);

        mAuth.signInWithCredential(credential)
                .addOnCompleteListener((Activity) context, task -> {
                    if (task.isSuccessful()) {
                        String userId = mAuth.getCurrentUser().getUid();
                        checkUserExistsInDatabase(userId, account);
                    } else {
                        callback.onSignInFailed("Firebase authentication failed: " + task.getException().getMessage());
                    }
                });
    }

    private void checkUserExistsInDatabase(String userId, GoogleSignInAccount account) {
        FirebaseDatabase.getInstance().getReference("users").child(userId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            callback.onSignInSuccess(false, userId);
                        } else {
                            String name = account.getDisplayName();
                            String email = account.getEmail();
                            callback.onNeedPhoneVerification(userId, name, email);
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                        callback.onSignInFailed("Database error: " + error.getMessage());
                    }
                });
    }

    public void completeRegistration(String userId, String name, String email, String phone, String role) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("name", name);
        userData.put("email", email);
        userData.put("phone", phone);
        userData.put("role", role);
        userData.put("created_at", System.currentTimeMillis());
        userData.put("auth_provider", "google");

        FirebaseDatabase.getInstance().getReference("users").child(userId)
                .setValue(userData)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSignInSuccess(true, userId);
                    } else {
                        callback.onSignInFailed("Failed to save user data");
                    }
                });
    }

    public void signOut() {
        mAuth.signOut();
        googleSignInClient.signOut();
    }
}