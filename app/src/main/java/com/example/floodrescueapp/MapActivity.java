package com.example.floodrescueapp;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

import com.example.floodrescueapp.R;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class MapActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(com.example.floodrescueapp.R.layout.activity_map);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        mapFragment.getMapAsync(this);

        mDatabase = FirebaseDatabase.getInstance().getReference("reports");
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;

        // Add static safe zones
        mMap.addMarker(new MarkerOptions().position(new LatLng(0, 0)).title("Safe Zone 1")); // Replace with real coords

        mDatabase.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                mMap.clear();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Report report = child.getValue(Report.class);
                    if (report != null) {
                        LatLng latLng = new LatLng(report.latitude, report.longitude);
                        mMap.addMarker(new MarkerOptions().position(latLng).title(report.name + " - " + report.status));
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }
}