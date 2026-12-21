package com.bank.banking_app.entity;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "customers")
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(length = 255)
    private String password;

    @Column(nullable = false, length = 20)
    private String phone;

    private String address;

    @Column(nullable = false)
    private String status = "ACTIVE";

    @Column(nullable = false, length = 20)
    private String role = "CUSTOMER";

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // Incremented in the same database transaction that replaces the password.
    @Column(name = "auth_version", nullable = false)
    private Long authVersion = 0L;

    // Prevent stale JPA customer updates from overwriting a concurrent reset.
    @Version
    @Column(name = "row_version", nullable = false)
    private Long rowVersion;

    @PrePersist
    public void onCreate() {
        if (createdAt == null)
            createdAt = LocalDateTime.now();
        if (status == null)
            status = "ACTIVE";
        if (role == null)
            role = "CUSTOMER";
        if (authVersion == null)
            authVersion = 0L;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long id) {
        customerId = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String name) {
        fullName = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String value) {
        email = value;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String value) {
        password = value;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String value) {
        phone = value;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String value) {
        address = value;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String value) {
        status = value;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String value) {
        role = value;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Long getAuthVersion() {
        return authVersion;
    }

    public Long getRowVersion() {
        return rowVersion;
    }
}
