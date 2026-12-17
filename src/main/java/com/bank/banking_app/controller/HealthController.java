
package com.bank.banking_app.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController //•	Tells Spring that this class handles REST API requests. Returns data directly in the HTTP response.

public class HealthController {

    @GetMapping("/api/health") //•	Maps an HTTP GET request to a Java method. Here, /api/health is our API endpoint.

    public String healthCheck() {  // •	Executes when the endpoint is called. Returns a response to the client.

        return "Mitra Banking Application is Running Successfully!";
    }
}
