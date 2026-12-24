package com.bank.banking_app.controller;

import com.bank.banking_app.dto.RegistrationOtpRequest;
import com.bank.banking_app.dto.RegistrationOtpResponse;
import com.bank.banking_app.service.RegistrationOtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/register/otp")
public class RegistrationOtpController {

        private final RegistrationOtpService registrationOtpService;

        public RegistrationOtpController(RegistrationOtpService registrationOtpService) {
                this.registrationOtpService = registrationOtpService;
        }

        @PostMapping("/request")
        @ResponseStatus(HttpStatus.ACCEPTED)
        public RegistrationOtpResponse request(
                        @Valid @RequestBody RegistrationOtpRequest request,
                        HttpServletRequest servletRequest) {
                return registrationOtpService.request(request, servletRequest.getRemoteAddr());
        }
}
