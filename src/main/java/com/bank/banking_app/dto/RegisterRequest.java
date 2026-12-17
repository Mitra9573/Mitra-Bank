
package com.bank.banking_app.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(

    @NotBlank(message = "Full name is required")
    @Size(max = 100)
    String fullName,

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Pattern(
        regexp = "^[^\\s@]+@[^\\s@]+\\.[a-zA-Z]{2,}$",
        message = "Email must contain a valid domain extension"
    )
    @Size(max = 150)
    String email,

    @NotBlank(message = "Password is required")
    @Size(
        min = 15,
        max = 72,
        message = "Password must contain 15 to 72 characters"
    )
    String password,

    @NotBlank(message = "Phone number is required")
    @Pattern(
        regexp = "^[0-9]{10}$",
        message = "Phone number must contain 10 digits"
    )
    String phone,

    @Size(max = 250)
    String address

) {}
