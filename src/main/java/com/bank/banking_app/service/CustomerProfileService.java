package com.bank.banking_app.service;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.bank.banking_app.dto.CustomerProfileResponse;
import com.bank.banking_app.dto.ProfileImage;
import com.bank.banking_app.entity.Customer;
import com.bank.banking_app.exception.BusinessException;
import com.bank.banking_app.repository.CustomerProfileRepository;
import com.bank.banking_app.security.CurrentUserService;

@Service
public class CustomerProfileService {

        // ==========================================
        // 1. IMAGE VALIDATION CONSTANTS
        // ==========================================

        private static final long MAX_BYTES = 2L * 1024 * 1024;

        private static final int MAX_DIMENSION = 2048;

        // ==========================================
        // 2. DEPENDENCIES
        // ==========================================

        private final CustomerProfileRepository repository;

        private final CurrentUserService currentUserService;

        // ==========================================
        // 3. CONSTRUCTOR INJECTION
        // ==========================================

        public CustomerProfileService(
                        CustomerProfileRepository repository,
                        CurrentUserService currentUserService) {

                this.repository = repository;

                this.currentUserService = currentUserService;
        }

        // ==========================================
        // 4. GET AUTHENTICATED CUSTOMER
        // ==========================================

        private Customer currentCustomer() {

                Customer customer = currentUserService.getCurrentCustomer();

                if (!"CUSTOMER".equals(customer.getRole())) {

                        throw new BusinessException(
                                        "Customer access required",
                                        HttpStatus.FORBIDDEN);
                }

                return customer;
        }

        // ==========================================
        // 5. GET CUSTOMER PROFILE
        // ==========================================

        public CustomerProfileResponse getProfile() {

                Customer customer = currentCustomer();

                return new CustomerProfileResponse(

                                customer.getCustomerId(),

                                customer.getFullName(),

                                customer.getEmail(),

                                customer.getPhone(),

                                customer.getAddress(),

                                customer.getRole(),

                                customer.getStatus(),

                                repository.hasImage(
                                                customer.getCustomerId())

                );
        }

        // ==========================================
        // 6. UPLOAD OR UPDATE PROFILE IMAGE
        // ==========================================

        public void uploadImage(MultipartFile file) {

                Long customerId = currentCustomer().getCustomerId();

                // Validate empty file

                if (file == null || file.isEmpty()) {

                        throw new BusinessException(

                                        "Please select a profile photo",

                                        HttpStatus.BAD_REQUEST

                        );
                }

                // Validate file size

                if (file.getSize() > MAX_BYTES) {

                        throw tooLarge();
                }

                try {

                        // Convert uploaded file into byte array

                        byte[] bytes = file.getBytes();

                        if (bytes.length > MAX_BYTES) {

                                throw tooLarge();
                        }

                        // Validate and process actual image content

                        ProfileImage safeImage = validateAndRewrite(bytes);

                        // Save or update photo in PostgreSQL

                        repository.saveImage(
                                        customerId,
                                        safeImage);

                } catch (IOException ex) {

                        throw invalidImage();
                }
        }

        // ==========================================
        // 7. RETRIEVE PROFILE IMAGE
        // ==========================================

        public ProfileImage getImage() {

                Long customerId = currentCustomer().getCustomerId();

                return repository.findImage(customerId)

                                .orElseThrow(() ->

                                new BusinessException(

                                                "No profile photo uploaded",

                                                HttpStatus.NOT_FOUND

                                )

                                );
        }

        // ==========================================
        // 8. DELETE PROFILE IMAGE
        // ==========================================

        public void deleteImage() {

                Long customerId = currentCustomer().getCustomerId();

                // Deleting a missing photo also succeeds

                repository.deleteImage(customerId);
        }

        // ==========================================
        // 9. VALIDATE AND PROCESS IMAGE
        // ==========================================

        private ProfileImage validateAndRewrite(byte[] bytes)
                        throws IOException {

                try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(
                                new ByteArrayInputStream(bytes))) {

                        // Identify actual image format

                        Iterator<ImageReader> readers = ImageIO.getImageReaders(input);

                        if (!readers.hasNext()) {

                                throw invalidImage();
                        }

                        ImageReader reader = readers.next();

                        try {

                                // Read image while ignoring original metadata

                                reader.setInput(input, true, true);

                                String format = reader.getFormatName()
                                                .toLowerCase(Locale.ROOT);

                                boolean jpeg = "jpeg".equals(format)
                                                || "jpg".equals(format);

                                boolean png = "png".equals(format);

                                // Allow only JPG and PNG

                                if (!jpeg && !png) {

                                        throw new BusinessException(

                                                        "Only JPG and PNG photos are supported",

                                                        HttpStatus.UNSUPPORTED_MEDIA_TYPE

                                        );
                                }

                                // ==========================================
                                // 10. VALIDATE IMAGE DIMENSIONS
                                // ==========================================

                                int width = reader.getWidth(0);

                                int height = reader.getHeight(0);

                                if (width < 1
                                                || height < 1
                                                || width > MAX_DIMENSION
                                                || height > MAX_DIMENSION) {

                                        throw new BusinessException(

                                                        "Photo dimensions must not exceed 2048 x 2048 pixels",

                                                        HttpStatus.BAD_REQUEST

                                        );
                                }

                                // Decode image

                                BufferedImage decoded = reader.read(0);

                                if (decoded == null) {

                                        throw invalidImage();
                                }

                                // ==========================================
                                // 11. CREATE SANITIZED IMAGE
                                // ==========================================

                                BufferedImage safe = new BufferedImage(

                                                width,

                                                height,

                                                jpeg
                                                                ? BufferedImage.TYPE_INT_RGB
                                                                : BufferedImage.TYPE_INT_ARGB

                                );

                                Graphics2D graphics = safe.createGraphics();

                                try {

                                        graphics.drawImage(
                                                        decoded,
                                                        0,
                                                        0,
                                                        null);

                                } finally {

                                        graphics.dispose();

                                        decoded.flush();
                                }

                                // ==========================================
                                // 12. CONVERT PROCESSED IMAGE TO BYTES
                                // ==========================================

                                ByteArrayOutputStream output = new ByteArrayOutputStream();

                                try {

                                        try (MemoryCacheImageOutputStream imageOutput = new MemoryCacheImageOutputStream(
                                                        output)) {

                                                boolean written = ImageIO.write(

                                                                safe,

                                                                jpeg ? "jpeg" : "png",

                                                                imageOutput

                                                );

                                                if (!written) {

                                                        throw invalidImage();
                                                }

                                                imageOutput.flush();
                                        }

                                        byte[] cleanBytes = output.toByteArray();

                                        // Validate processed image size

                                        if (cleanBytes.length > MAX_BYTES) {

                                                throw tooLarge();
                                        }

                                        // ==========================================
                                        // 13. GENERATE IMAGE INFORMATION
                                        // ==========================================

                                        String fileName = jpeg

                                                        ? "profile.jpg"

                                                        : "profile.png";

                                        String contentType = jpeg

                                                        ? "image/jpeg"

                                                        : "image/png";

                                        // Correct three-parameter constructor

                                        return new ProfileImage(

                                                        fileName,

                                                        contentType,

                                                        cleanBytes

                                        );

                                } finally {

                                        safe.flush();
                                }

                        } finally {

                                reader.dispose();
                        }
                }
        }

        // ==========================================
        // 14. INVALID IMAGE EXCEPTION
        // ==========================================

        private BusinessException invalidImage() {

                return new BusinessException(

                                "Invalid or damaged image. Select a valid JPG or PNG photo.",

                                HttpStatus.BAD_REQUEST

                );
        }

        // ==========================================
        // 15. FILE SIZE EXCEPTION
        // ==========================================

        private BusinessException tooLarge() {

                return new BusinessException(

                                "Photo must be 2 MB or smaller, including processed image",

                                HttpStatus.valueOf(413)

                );
        }
}
