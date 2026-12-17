package com.bank.banking_app.repository;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.bank.banking_app.dto.ProfileImage;

@Repository
public class CustomerProfileRepository {

    private final JdbcTemplate jdbcTemplate;

    public CustomerProfileRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void saveImage(Long customerId, ProfileImage image) {

        String sql = """
            INSERT INTO customer_profile_images (
                customer_id, file_name, content_type,
                image_data, file_size
            )
            VALUES (?, ?, ?, ?, ?)

            ON CONFLICT (customer_id)
            DO UPDATE SET
                file_name = EXCLUDED.file_name,
                content_type = EXCLUDED.content_type,
                image_data = EXCLUDED.image_data,
                file_size = EXCLUDED.file_size,
                updated_at = CURRENT_TIMESTAMP
            """;

        jdbcTemplate.update(
            sql, customerId, image.fileName(),
            image.contentType(), image.imageData(),
            (long) image.imageData().length
        );
    }

    public Optional<ProfileImage> findImage(Long customerId) {

        String sql = """
            SELECT file_name, content_type, image_data
            FROM customer_profile_images
            WHERE customer_id = ?
            """;

        return jdbcTemplate.query(
            sql,
            (rs, rowNum) -> new ProfileImage(
                rs.getString("file_name"),
                rs.getString("content_type"),
                rs.getBytes("image_data")
            ),
            customerId
        ).stream().findFirst();
    }

    public boolean hasImage(Long customerId) {

        Boolean exists = jdbcTemplate.queryForObject(
            """
            SELECT EXISTS (
                SELECT 1 FROM customer_profile_images
                WHERE customer_id = ?
            )
            """,
            Boolean.class, customerId
        );

        return Boolean.TRUE.equals(exists);
    }

    public void deleteImage(Long customerId) {

        jdbcTemplate.update(
            """
            DELETE FROM customer_profile_images
            WHERE customer_id = ?
            """,
            customerId
        );
    }
}
