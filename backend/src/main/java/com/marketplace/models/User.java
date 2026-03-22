package com.marketplace.models;

/**
 * User model representing a registered user in the marketplace.
 * Data is persisted in users.xlsx
 */
public class User {

    private String id;          // Unique UUID
    private String name;        // Full name
    private String email;       // Email (used as login)
    private String password;    // BCrypt hashed password
    private String role;        // "USER" or "ADMIN"
    private String purchasedProductIds; // Comma-separated product IDs

    // Default constructor
    public User() {}

    // Full constructor
    public User(String id, String name, String email, String password, String role, String purchasedProductIds) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.password = password;
        this.role = role;
        this.purchasedProductIds = purchasedProductIds;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getPurchasedProductIds() { return purchasedProductIds; }
    public void setPurchasedProductIds(String purchasedProductIds) { this.purchasedProductIds = purchasedProductIds; }

    @Override
    public String toString() {
        return "User{id='" + id + "', name='" + name + "', email='" + email + "', role='" + role + "'}";
    }
}

