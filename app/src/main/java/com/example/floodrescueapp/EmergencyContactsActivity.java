package com.example.floodrescueapp;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.floodrescueapp.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.HashMap;

public class EmergencyContactsActivity extends AppCompatActivity {

    private EditText contact1, contact2, contact3;
    private DatabaseReference mDatabase;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_emergency_contacts);

        contact1 = findViewById(com.example.floodrescueapp.R.id.contact1);
        contact2 = findViewById(R.id.contact2); // Assume added
        contact3 = findViewById(R.id.contact3); // Assume added
        Button saveButton = findViewById(R.id.save_contacts);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference("emergency_contacts");

        String uid = mAuth.getCurrentUser().getUid();
        mDatabase.child(uid).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                contact1.setText(snapshot.child("contact1").getValue(String.class));
                // Similar for others
            }

            @Override
            public void onCancelled(DatabaseError error) {}
        });

        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HashMap<String, String> contacts = new HashMap<>();
                contacts.put("contact1", contact1.getText().toString().trim());
                contacts.put("contact2", contact2.getText().toString().trim());
                contacts.put("contact3", contact3.getText().toString().trim());
                mDatabase.child(uid).setValue(contacts).addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Toast.makeText(EmergencyContactsActivity.this, "Contacts saved", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
            }
        });
    }
}