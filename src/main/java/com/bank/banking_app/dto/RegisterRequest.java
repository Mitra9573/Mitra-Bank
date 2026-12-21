package com.bank.banking_app.dto;

import com.bank.banking_app.validation.InputRules;
import com.bank.banking_app.validation.StrongPassword;
import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank(message = "Full name is required") @Size(min = 3, max = 100, message = "Full name must contain 3 to 100 characters") @Pattern(regexp = InputRules.NAME, message = "Enter a valid name without numbers") String fullName,

        @NotBlank(message = "Email is required") @Email(message = "Invalid email format") @Pattern(regexp = InputRules.EMAIL, message = "Email must contain a valid domain extension") @Size(max = 150, message = "Email cannot exceed 150 characters") String email,

        @NotBlank(message = "Password is required") @StrongPassword String password,

        @NotBlank(message = "Phone number is required") @Pattern(regexp = InputRules.PHONE, message = "Enter a valid international phone number including country code") String phone,

        @NotBlank(message = "Address is required") @Size(min = 10, max = 250, message = "Address must contain 10 to 250 characters") String address) {
    public RegisterRequest {
        fullName = InputRules.trim(fullName);
        email = InputRules.trim(email);
        phone = InputRules.trim(phone);
        address = InputRules.trim(address);
    }

    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
