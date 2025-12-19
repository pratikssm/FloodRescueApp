package com.example.floodrescueapp;

public class User {
    public String name;
    public String email;
    public String phone;
    public String role;
    public String profileImageUrl;  // For profile photo
    public long created_at;         // Correct name

    // Empty constructor (required for Firebase)
    public User() {
    }

    // Full constructor
    public User(String name, String email, String phone, String role, String profileImageUrl, long created_at) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.profileImageUrl = profileImageUrl;
        this.created_at = created_at;  // Fixed: created_at
    }

    // Backward compatible constructor (for old users)
    public User(String name, String email, String phone, String role, long created_at) {
        this(name, email, phone, role, null, created_at);
    }
}