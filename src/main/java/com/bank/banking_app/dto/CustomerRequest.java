package com.bank.banking_app.dto;

import com.bank.banking_app.validation.InputRules;
import jakarta.validation.constraints.*;

public class CustomerRequest {

    @NotBlank(message = "Name is required")
    @Size(min = 3, max = 100, message = "Full name must contain 3 to 100 characters")
    @Pattern(regexp = InputRules.NAME, message = "Enter a valid name without numbers")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Pattern(regexp = InputRules.EMAIL, message = "Email must contain a valid domain extension")
    @Size(max = 150, message = "Email cannot exceed 150 characters")
    private String email;

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = InputRules.PHONE, message = "Enter a valid phone including country code")
    private String phone;

    @NotBlank(message = "Address is required")
    @Size(min = 10, max = 250, message = "Address must contain 10 to 250 characters")
    private String address;

    public String getFullName() { return fullName; }
    public void setFullName(String value) { fullName = InputRules.trim(value); }
    public String getEmail() { return email; }
    public void setEmail(String value) { email = InputRules.trim(value); }
    public String getPhone() { return phone; }
    public void setPhone(String value) { phone = InputRules.trim(value); }
    public String getAddress() { return address; }
    public void setAddress(String value) { address = InputRules.trim(value); }
}
