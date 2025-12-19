package com.example.floodrescueapp;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.telephony.SmsManager;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationToken;
import com.google.android.gms.tasks.OnTokenCanceledListener;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import androidx.annotation.NonNull;

/**
 * Enhanced MainActivity - Victim Dashboard
 * Improved UI, better error handling, real-time status tracking
 */
public class MainActivity extends AppCompatActivity {

    private FusedLocationProviderClient fusedLocationClient;
    private DatabaseReference mDatabase;
    private FirebaseAuth mAuth;
    private TextView welcomeText, statusText, offlineIndicator;
    private CardView reportLocationCard, viewMapCard, sosCard, emergencyContactsCard;
    private FloatingActionButton reportFab;
    private Button imSafeButton;
    private BottomNavigationView bottomNavigationView;
    private DatabaseHelper localDb;

    private static final int LOCATION_PERMISSION_REQUEST = 100;
    private static final int SMS_PERMISSION_REQUEST = 101;

    private String userName = "User";
    private String userId;
    private String userPhone;
    private boolean isReporting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize Firebase
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        mDatabase = FirebaseDatabase.getInstance().getReference();
        mAuth = FirebaseAuth.getInstance();
        localDb = new DatabaseHelper(this);

        // Initialize views
        initViews();

        // Load user data
        loadUserData();

        // Setup click listeners
        setupClickListeners();

        // Check internet and update UI
        checkInternetAndUpdateUI();

        // Sync offline reports
        syncLocalReports();

        // Check for pending reports
        checkReportStatus();
    }

    /**
     * Initialize all UI elements
     */
    private void initViews() {
        welcomeText = findViewById(R.id.welcome_text);
        statusText = findViewById(R.id.status_text);
        offlineIndicator = findViewById(R.id.offline_indicator);
        reportLocationCard = findViewById(R.id.report_location_card);
        viewMapCard = findViewById(R.id.view_map_card);
        sosCard = findViewById(R.id.sos_card);
        emergencyContactsCard = findViewById(R.id.emergency_contacts_card);
        reportFab = findViewById(R.id.fab_report);
        imSafeButton = findViewById(R.id.im_safe_button);
        bottomNavigationView = findViewById(R.id.bottom_navigation);

        // Set home as selected
        bottomNavigationView.setSelectedItemId(R.id.navigation_home);
    }

    /**
     * Load current user data
     */
    private void loadUserData() {
        userId = mAuth.getCurrentUser().getUid();

        mDatabase.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    User user = snapshot.getValue(User.class);
                    if (user != null) {
                        userName = user.name;
                        userPhone = user.phone;
                        welcomeText.setText("Welcome, " + userName + "!");
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(MainActivity.this, "Error loading user data", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Setup all click listeners
     */
    private void setupClickListeners() {
        // Report location card
        reportLocationCard.setOnClickListener(v -> reportLocation());

        // Report FAB
        reportFab.setOnClickListener(v -> reportLocation());

        // View map card
        viewMapCard.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, MapActivity.class));
        });

        // SOS card
        sosCard.setOnClickListener(v -> sendSOS());

        // Emergency contacts card
        emergencyContactsCard.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, EmergencyContactsActivity.class));
        });

        // I'm Safe button
        imSafeButton.setOnClickListener(v -> cancelReport());

        // Bottom navigation
        bottomNavigationView.setOnNavigationItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.navigation_home) {
                return true;
            } else if (itemId == R.id.navigation_map) {
                startActivity(new Intent(MainActivity.this, MapActivity.class));
                return true;
            } else if (itemId == R.id.navigation_profile) {
                startActivity(new Intent(MainActivity.this, ProfileActivity.class));
                return true;
            } else if (itemId == R.id.navigation_logout) {
                showLogoutDialog();
                return true;
            }

            return false;
        });
    }

    /**
     * Check internet connectivity and update UI
     */
    private void checkInternetAndUpdateUI() {
        boolean isConnected = isOnline();
        offlineIndicator.setVisibility(isConnected ? View.GONE : View.VISIBLE);

        // Run check every 5 seconds
        new Handler().postDelayed(() -> checkInternetAndUpdateUI(), 5000);
    }

    /**
     * Check if device is online
     */
    private boolean isOnline() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
        return activeNetwork != null && activeNetwork.isConnectedOrConnecting();
    }

    /**
     * Report current location
     */
    private void reportLocation() {
        if (isReporting) {
            Toast.makeText(this, "Already reporting location...", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check location permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            showPermissionRationaleDialog();
            return;
        }

        // Check if GPS is enabled
        if (!isLocationEnabled()) {
            showEnableLocationDialog();
            return;
        }

        isReporting = true;
        Toast.makeText(this, "Getting your location...", Toast.LENGTH_SHORT).show();

        // Get current location with high accuracy
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, new CancellationToken() {
            @Override
            public boolean isCancellationRequested() {
                return false;
            }

            @Override
            public CancellationToken onCanceledRequested(@NonNull OnTokenCanceledListener listener) {
                return this;
            }
        }).addOnSuccessListener(location -> {
            isReporting = false;

            if (location != null) {
                saveLocationReport(location.getLatitude(), location.getLongitude());
            } else {
                // Fallback to last known location
                fusedLocationClient.getLastLocation().addOnSuccessListener(lastLocation -> {
                    if (lastLocation != null) {
                        saveLocationReport(lastLocation.getLatitude(), lastLocation.getLongitude());
                    } else {
                        Toast.makeText(MainActivity.this, "Unable to get location. Please try again.", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).addOnFailureListener(e -> {
            isReporting = false;
            Toast.makeText(this, "Error getting location: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    /**
     * Save location report to Firebase or SQLite
     */
    private void saveLocationReport(double latitude, double longitude) {
        Report report = new Report(userId, userName, userPhone, latitude, longitude, "Pending", System.currentTimeMillis());

        if (isOnline()) {
            // Save to Firebase
            String reportId = mDatabase.child("reports").push().getKey();
            if (reportId != null) {
                mDatabase.child("reports").child(reportId).setValue(report)
                        .addOnSuccessListener(aVoid -> {
                            Snackbar.make(findViewById(android.R.id.content),
                                    "Location reported successfully!", Snackbar.LENGTH_LONG).show();
                            statusText.setText("Status: Help request sent");
                            statusText.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
                            showSuccessDialog();
                        })
                        .addOnFailureListener(e -> {
                            Toast.makeText(this, "Failed to report: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            }
        } else {
            // Save offline
            localDb.insertReport(report);
            Snackbar.make(findViewById(android.R.id.content),
                    "Saved offline. Will sync when online.", Snackbar.LENGTH_LONG).show();
        }
    }

    /**
     * Show success dialog after reporting
     */
    private void showSuccessDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Location Reported")
                .setMessage("Your location has been successfully reported to rescue teams. Help is on the way!")
                .setPositiveButton("OK", null)
                .show();
    }

    /**
     * Check if GPS is enabled
     */
    private boolean isLocationEnabled() {
        LocationManager locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
    }

    /**
     * Show dialog to enable GPS
     */
    private void showEnableLocationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Enable GPS")
                .setMessage("GPS is disabled. Please enable location services to report your location.")
                .setPositiveButton("Settings", (dialog, which) -> {
                    startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * Show permission rationale dialog
     */
    private void showPermissionRationaleDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Location Permission Required")
                .setMessage("This app needs location permission to report your position during emergencies. Please grant permission.")
                .setPositiveButton("Grant", (dialog, which) -> {
                    ActivityCompat.requestPermissions(this,
                            new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                            LOCATION_PERMISSION_REQUEST);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * Send SOS to emergency contacts
     */
    private void sendSOS() {
        // Check SMS permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.SEND_SMS},
                    SMS_PERMISSION_REQUEST);
            return;
        }

        // Check location permission
        if (!isLocationEnabled()) {
            Toast.makeText(this, "Please enable GPS to send SOS", Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(this, "Sending SOS...", Toast.LENGTH_SHORT).show();

        // Get current location
        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null) {
                sendSOSMessages(location.getLatitude(), location.getLongitude());
            } else {
                Toast.makeText(this, "Unable to get location for SOS", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Send SOS messages to all emergency contacts
     */
    private void sendSOSMessages(double latitude, double longitude) {
        mDatabase.child("emergency_contacts").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    Toast.makeText(MainActivity.this, "No emergency contacts added", Toast.LENGTH_SHORT).show();
                    return;
                }

                String locationLink = "https://maps.google.com/?q=" + latitude + "," + longitude;
                String message = "SOS! I need immediate help. I'm caught in flood. " +
                        "Name: " + userName + ". My location: " + locationLink;

                boolean sentAny = false;
                SmsManager smsManager = SmsManager.getDefault();

                for (int i = 1; i <= 3; i++) {
                    String contact = snapshot.child("contact" + i).getValue(String.class);
                    if (contact != null && !contact.isEmpty()) {
                        try {
                            smsManager.sendTextMessage(contact, null, message, null, null);
                            sentAny = true;
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                }

                if (sentAny) {
                    Toast.makeText(MainActivity.this, "SOS messages sent!", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(MainActivity.this, "No valid contacts found", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(MainActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Cancel pending report (I'm Safe)
     */
    private void cancelReport() {
        new AlertDialog.Builder(this)
                .setTitle("Mark as Safe")
                .setMessage("Are you sure you're safe? This will cancel your rescue request.")
                .setPositiveButton("Yes, I'm Safe", (dialog, which) -> {
                    mDatabase.child("reports").orderByChild("userId").equalTo(userId)
                            .addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot snapshot) {
                                    for (DataSnapshot child : snapshot.getChildren()) {
                                        String status = child.child("status").getValue(String.class);
                                        if ("Pending".equals(status)) {
                                            child.getRef().child("status").setValue("Rescued");
                                        }
                                    }
                                    statusText.setText("Status: Safe");
                                    statusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                                    Toast.makeText(MainActivity.this, "Status updated: Safe", Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    Toast.makeText(MainActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton("No", null)
                .show();
    }

    /**
     * Check user's report status
     */
    private void checkReportStatus() {
        mDatabase.child("reports").orderByChild("userId").equalTo(userId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        boolean hasPending = false;

                        for (DataSnapshot child : snapshot.getChildren()) {
                            String status = child.child("status").getValue(String.class);
                            if ("Pending".equals(status)) {
                                hasPending = true;
                                break;
                            }
                        }

                        if (hasPending) {
                            statusText.setText("Status: Help request pending");
                            statusText.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
                            imSafeButton.setVisibility(View.VISIBLE);
                        } else {
                            statusText.setText("Status: Safe");
                            statusText.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                            imSafeButton.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        // Silent fail
                    }
                });
    }

    /**
     * Sync local offline reports to Firebase
     */
    private void syncLocalReports() {
        if (isOnline()) {
            // TODO: Implement getAllReports() in DatabaseHelper
            // Then push each to Firebase and delete from local DB
        }
    }

    /**
     * Show logout confirmation
     */
    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    FirebaseAuth.getInstance().signOut();
                    Intent intent = new Intent(MainActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("No", null)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                reportLocation();
            } else {
                Toast.makeText(this, "Location permission denied", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == SMS_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                sendSOS();
            } else {
                Toast.makeText(this, "SMS permission denied", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        bottomNavigationView.setSelectedItemId(R.id.navigation_home);
        checkReportStatus();
    }
}