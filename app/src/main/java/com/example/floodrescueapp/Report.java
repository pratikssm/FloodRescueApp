package com.example.floodrescueapp;

public class Report {
    public String userId;
    public String name;
    public String phone;
    public double latitude;
    public double longitude;
    public String status;
    public long timestamp;
    public String rescuedBy;
    public Long rescuedAt; // Changed to Long for null checks

    public Report() {
        // Default constructor for Firebase
    }

    public Report(String userId, String name, String phone, double latitude, double longitude, String status, long timestamp) {
        this.userId = userId;
        this.name = name;
        this.phone = phone;
        this.latitude = latitude;
        this.longitude = longitude;
        this.status = status;
        this.timestamp = timestamp;
    }
}