package com.bank.banking_app.notification.demo;

import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import com.bank.banking_app.security.CurrentUserService;

@RestController
@ConditionalOnProperty(name="demo.sms.enabled", havingValue="true")
public class AndroidSmsRelayController {
    private final AndroidSmsRelayService service;
    private final CurrentUserService current;
    public AndroidSmsRelayController(AndroidSmsRelayService service, CurrentUserService current) {
        this.service=service; this.current=current;
    }
    public record Consent(boolean consent) {}
    public record Code(String code) {}
    public record Result(UUID id,String state,String providerId) {}

    @GetMapping("/api/demo-sms/status")
    public ResponseEntity<AndroidSmsRelayService.EnrollmentStatus> status() {
        return ResponseEntity.ok(service.status(current.getCurrentCustomer().getCustomerId()));
    }

    @PostMapping("/api/demo-sms/request")
    public ResponseEntity<Void> request(@RequestBody Consent body) {
        service.request(current.getCurrentCustomer().getCustomerId(),body.consent());
        return ResponseEntity.accepted().build();
    }
    @PostMapping("/api/demo-sms/confirm")
    public ResponseEntity<Void> confirm(@RequestBody Code body) {
        return service.confirm(current.getCurrentCustomer().getCustomerId(),body.code())
                ? ResponseEntity.noContent().build() : ResponseEntity.badRequest().build();
    }
    @PostMapping("/api/demo-sms/disable")
    public ResponseEntity<Void> disable() {
        service.disable(current.getCurrentCustomer().getCustomerId());
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/api/internal/demo-sms/claim")
    public ResponseEntity<AndroidSmsRelayService.Job> claim() {
        var job=service.claim();
        return job==null ? ResponseEntity.noContent().build() : ResponseEntity.ok(job);
    }
    @PostMapping("/api/internal/demo-sms/result")
    public ResponseEntity<Void> result(@RequestBody Result result) {
        service.result(result.id(),result.state(),result.providerId());
        return ResponseEntity.noContent().build();
    }
}
