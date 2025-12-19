package com.example.floodrescueapp;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.*;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

public class ProfileActivity extends AppCompatActivity {

    private DatabaseReference mDatabase;
    private FirebaseAuth mAuth;
    private StorageReference mStorageRef;

    private TextView nameText, emailText, phoneText;
    private Button manageContacts, logoutButton, changePasswordButton; // ADDED
    private ShapeableImageView profileImage;

    // Image picker launcher
    private final ActivityResultLauncher<Intent> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    uploadImageToFirebase(imageUri);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference();
        mStorageRef = FirebaseStorage.getInstance().getReference("profile_images");

        // Views
        nameText = findViewById(R.id.profile_name);
        emailText = findViewById(R.id.profile_email);
        phoneText = findViewById(R.id.profile_phone);
        manageContacts = findViewById(R.id.manage_contacts);
        logoutButton = findViewById(R.id.logout_button);
        changePasswordButton = findViewById(R.id.change_password_button); // ADDED
        profileImage = findViewById(R.id.profile_image);

        String uid = mAuth.getCurrentUser().getUid();

        // Load Data
        loadUserProfile(uid);

        // Click to change photo
        profileImage.setOnClickListener(v -> openImagePicker());

        // Buttons
        changePasswordButton.setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));

        manageContacts.setOnClickListener(v ->
                startActivity(new Intent(this, EmergencyContactsActivity.class)));

        logoutButton.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Toast.makeText(this, "Logged out!", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        });
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        imagePickerLauncher.launch(intent);
    }

    private void uploadImageToFirebase(Uri imageUri) {
        String uid = mAuth.getCurrentUser().getUid();
        StorageReference fileRef = mStorageRef.child(uid + ".jpg");

        fileRef.putFile(imageUri)
                .addOnSuccessListener(taskSnapshot -> fileRef.getDownloadUrl().addOnSuccessListener(uri -> {
                    mDatabase.child("users").child(uid).child("profileImageUrl").setValue(uri.toString())
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "Profile photo updated!", Toast.LENGTH_SHORT).show();
                                loadProfileImage(uri.toString());
                            });
                }))
                .addOnFailureListener(e -> Toast.makeText(this, "Upload failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void loadUserProfile(String uid) {
        mDatabase.child("users").child(uid).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                User user = snapshot.getValue(User.class);
                if (user != null) {
                    nameText.setText(user.name != null ? user.name : "N/A");
                    emailText.setText(user.email != null ? user.email : "N/A");
                    phoneText.setText(user.phone != null ? user.phone : "N/A");

                    if (user.profileImageUrl != null && !user.profileImageUrl.isEmpty()) {
                        loadProfileImage(user.profileImageUrl);
                    } else {
                        profileImage.setImageResource(R.drawable.ic_person_placeholder);
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(ProfileActivity.this, "Failed to load", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadProfileImage(String url) {
        Glide.with(this)
                .load(url)
                .placeholder(R.drawable.ic_person_placeholder)
                .error(R.drawable.ic_person_placeholder)
                .circleCrop()
                .into(profileImage);
    }
}