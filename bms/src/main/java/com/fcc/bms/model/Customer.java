package com.fcc.bms.model;

import java.time.LocalDateTime;

public class Customer {
    private final int customerId;
    private String fullName;
    private final String nationalId;
    private String email;
    private String phone;
    private String address;
    private final LocalDateTime createdAt;

    public Customer(int customerId, String fullName, String nationalId, String email,
                    String phone, String address, LocalDateTime createdAt) {
        this.customerId = customerId;
        this.fullName = fullName;
        this.nationalId = nationalId;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.createdAt = createdAt;
    }

    public int getCustomerId() { return customerId; }
    public String getFullName() { return fullName; }
    public String getNationalId() { return nationalId; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setAddress(String address) { this.address = address; }

    @Override public String toString() { return fullName + " (#" + customerId + ")"; }
}
