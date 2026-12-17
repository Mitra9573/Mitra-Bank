package com.bank.banking_app.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.bank.banking_app.dto.CustomerProfileResponse;
import com.bank.banking_app.dto.ProfileImage;
import com.bank.banking_app.service.CustomerProfileService;

@RestController
@RequestMapping("/api/profile")
public class CustomerProfileController {

    private final CustomerProfileService profileService;

    public CustomerProfileController(
            CustomerProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<CustomerProfileResponse> getProfile() {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(profileService.getProfile());
    }

    @PutMapping(
        value = "/image",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<Void> uploadImage(
            @RequestParam("file") MultipartFile file) {

        profileService.uploadImage(file);

        return ResponseEntity.noContent()
            .cacheControl(CacheControl.noStore())
            .build();
    }

    @GetMapping("/image")
    public ResponseEntity<byte[]> getImage() {

        ProfileImage image = profileService.getImage();

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(image.contentType()))
            .contentLength(image.imageData().length)
            .cacheControl(CacheControl.noStore())
            .header("X-Content-Type-Options", "nosniff")
            .body(image.imageData());
    }

    @DeleteMapping("/image")
    public ResponseEntity<Void> deleteImage() {

        profileService.deleteImage();

        return ResponseEntity.noContent()
            .cacheControl(CacheControl.noStore())
            .build();
    }
}
