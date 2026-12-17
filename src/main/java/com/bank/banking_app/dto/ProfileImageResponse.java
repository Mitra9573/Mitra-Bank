package com.bank.banking_app.dto;

public record ProfileImageResponse(

        String fileName,

        String contentType,

        long fileSize

) {

    public static ProfileImageResponse from(ProfileImage image) {

        return new ProfileImageResponse(

                image.fileName(),

                image.contentType(),

                image.imageData().length

        );
    }
}