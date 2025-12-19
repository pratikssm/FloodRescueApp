package com.example.floodrescueapp;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// Add these imports at the TOP of MainActivity.java
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.location.LocationManager;
import android.telephony.SmsManager;
import android.content.Intent;  // Already there, but confirm

public class RescueDashboardActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private DatabaseReference mDatabase;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private Location currentLocation;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable refreshRunnable;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private TextView totalReportsText, pendingReportsText, rescuedReportsText;
    private ChipGroup filterChipGroup;
    private String currentFilter = "All"; // Default filter

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rescue_dashboard);

        // Initialize Firebase Database
        mDatabase = FirebaseDatabase.getInstance("https://floodrescueapp-default-rtdb.firebaseio.com").getReference("reports");

        // Initialize Location Client
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Initialize UI components
        totalReportsText = findViewById(R.id.total_reports_text);
        pendingReportsText = findViewById(R.id.pending_reports_text);
        rescuedReportsText = findViewById(R.id.rescued_reports_text);
        filterChipGroup = findViewById(R.id.filter_chip_group);

        // Initialize Map
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        // Bottom Navigation
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottom_navigation);
        bottomNavigationView.setOnNavigationItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.navigation_home) {
                return true;
            } else if (itemId == R.id.navigation_map) {
                startActivity(new Intent(RescueDashboardActivity.this, MapActivity.class));
                return true;
            } else if (itemId == R.id.navigation_profile) {
                startActivity(new Intent(RescueDashboardActivity.this, ProfileActivity.class));
                return true;
            } else if (itemId == R.id.navigation_logout) {
                showLogoutDialog();
                return true;
            }
            return false;
        });

        // Refresh FAB
        FloatingActionButton refreshFab = findViewById(R.id.refresh_fab);
        refreshFab.setOnClickListener(v -> updateMapMarkers());

        // Export FAB
        FloatingActionButton exportFab = findViewById(R.id.fab_export);
        exportFab.setOnClickListener(v -> exportToCsv());

        // Filter Chip Group
        filterChipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.filter_all_chip) {
                currentFilter = "All";
            } else if (checkedId == R.id.filter_pending_chip) {
                currentFilter = "Pending";
            } else if (checkedId == R.id.filter_rescued_chip) {
                currentFilter = "Rescued";
            }
            updateMapMarkers();
        });

        // Auto-refresh reports every 5 seconds
        refreshRunnable = () -> {
            updateMapMarkers();
            handler.postDelayed(this.refreshRunnable, 5000);
        };
        handler.postDelayed(refreshRunnable, 5000);

        // Setup live location updates
        setupLocationCallback();
        checkLocationPermission();
    }

    private void setupLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null) return;
                currentLocation = locationResult.getLastLocation();
                if (mMap != null && currentLocation != null) {
                    mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                            new LatLng(currentLocation.getLatitude(), currentLocation.getLongitude()), 15));
                    updateMapMarkers();
                }
            }
        };
    }

    private void startLocationUpdates() {
        LocationRequest locationRequest = LocationRequest.create()
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                .setInterval(10000) // Update every 10 seconds
                .setFastestInterval(5000); // Fastest update interval
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
        }
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        updateMapMarkers();
        mMap.setOnMarkerClickListener(marker -> {
            Report report = (Report) marker.getTag();
            if (report != null) {
                AlertDialog.Builder builder = new AlertDialog.Builder(this);
                builder.setTitle("Victim Details");
                String formattedTimestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(report.timestamp));
                builder.setMessage("Name: " + report.name + "\nPhone: " + report.phone + "\nLocation: " + report.latitude + ", " + report.longitude + "\nTime: " + formattedTimestamp + "\nDistance: " + String.format(Locale.US, "%.2f", calculateDistance(report.latitude, report.longitude)) + " km");
                builder.setPositiveButton("Mark as Rescued", (dialog, which) -> markAsRescued(report.userId));
                builder.setNegativeButton("Cancel", null);
                builder.show();
            }
            return false;
        });
    }

    private void updateMapMarkers() {
        if (mMap == null) return;
        mMap.clear();

        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                List<Report> reports = new ArrayList<>();
                int totalReports = 0, pendingReports = 0, rescuedReports = 0;

                for (DataSnapshot child : snapshot.getChildren()) {
                    Report report = child.getValue(Report.class);
                    if (report != null) {
                        report.userId = child.getKey();
                        totalReports++;
                        if ("Pending".equals(report.status)) {
                            pendingReports++;
                        } else if ("Rescued".equals(report.status)) {
                            rescuedReports++;
                        }

                        if ("All".equals(currentFilter) ||
                                ("Pending".equals(currentFilter) && "Pending".equals(report.status)) ||
                                ("Rescued".equals(currentFilter) && "Rescued".equals(report.status))) {
                            reports.add(report);
                        }
                    }
                }

                // Update statistics
                totalReportsText.setText(String.valueOf(totalReports));
                pendingReportsText.setText(String.valueOf(pendingReports));
                rescuedReportsText.setText(String.valueOf(rescuedReports));

                // Sort by proximity if currentLocation available
                if (currentLocation != null) {
                    Collections.sort(reports, (r1, r2) -> Double.compare(
                            calculateDistance(r1.latitude, r1.longitude),
                            calculateDistance(r2.latitude, r2.longitude)
                    ));
                }

                // Add markers
                for (Report report : reports) {
                    LatLng latLng = new LatLng(report.latitude, report.longitude);
                    Marker marker = mMap.addMarker(new MarkerOptions()
                            .position(latLng)
                            .title(report.name));
                    marker.setTag(report);
                    marker.setIcon("Pending".equals(report.status)
                            ? BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                            : BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN));
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(RescueDashboardActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        if ("All".equals(currentFilter)) {
            mDatabase.addValueEventListener(listener);
        } else {
            mDatabase.orderByChild("status").equalTo(currentFilter).addValueEventListener(listener);
        }
    }

    private double calculateDistance(double lat, double lon) {
        if (currentLocation == null) return 0;
        float[] results = new float[1];
        Location.distanceBetween(currentLocation.getLatitude(), currentLocation.getLongitude(), lat, lon, results);
        return results[0] / 1000; // Convert to kilometers
    }

    private void checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            startLocationUpdates();
        }
    }

    private void markAsRescued(String userId) {
        if (userId == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        mDatabase.child(userId).child("status").setValue("Rescued");
        mDatabase.child(userId).child("rescuedBy").setValue(uid);
        mDatabase.child(userId).child("rescuedAt").setValue(System.currentTimeMillis());
        updateMapMarkers();
    }

    private void exportToCsv() {
        mDatabase.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                StringBuilder csvData = new StringBuilder();
                csvData.append("ID,Name,Phone,Latitude,Longitude,Status,Timestamp,RescuedBy,RescuedAt\n");

                for (DataSnapshot child : snapshot.getChildren()) {
                    Report report = child.getValue(Report.class);
                    if (report != null) {
                        report.userId = child.getKey();
                        String rescuedBy = report.rescuedBy != null ? report.rescuedBy : "";
                        String rescuedAt = report.rescuedAt != null ? String.valueOf(report.rescuedAt) : "";
                        csvData.append(String.format(Locale.US, "%s,%s,%s,%.6f,%.6f,%s,%d,%s,%s\n",
                                report.userId, report.name, report.phone, report.latitude, report.longitude,
                                report.status, report.timestamp, rescuedBy, rescuedAt));
                    }
                }

                try {
                    String fileName = "RescueReports_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".csv";
                    File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), fileName);
                    try (FileOutputStream fos = new FileOutputStream(file)) {
                        fos.write(csvData.toString().getBytes());
                        fos.flush();
                        Toast.makeText(RescueDashboardActivity.this, "CSV exported to Downloads: " + fileName, Toast.LENGTH_LONG).show();
                    }
                } catch (IOException e) {
                    Toast.makeText(RescueDashboardActivity.this, "Error exporting CSV: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(RescueDashboardActivity.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
        } else {
            Toast.makeText(this, "Location permission denied", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(refreshRunnable);
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        super.onDestroy();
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
                    Intent intent = new Intent(RescueDashboardActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("No", null)
                .show();
    }
}