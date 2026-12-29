package com.restaurant.model;

/**
 * Represents an application user (ADMIN, MANAGER, or CUSTOMER).
 */
public class User {

    private int id;
    private String fullName;
    private String email;
    private String password;
    private String role;
    private String phone;
    private String address;
    private String bio;
    private String createdAt;

    public User() {
    }

    public User(int id, String fullName, String email, String password, String role, String createdAt) {
        this(id, fullName, email, password, role, null, null, null, createdAt);
    }

    public User(
            int id,
            String fullName,
            String email,
            String password,
            String role,
            String phone,
            String address,
            String bio,
            String createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.password = password;
        this.role = role;
        this.phone = phone;
        this.address = address;
        this.bio = bio;
        this.createdAt = createdAt;
    }

    /**
     * Returns a copy safe for API JSON serialization with password removed.
     */
    public User withoutPassword() {
        return new User(id, fullName, email, null, role, phone, address, bio, createdAt);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
