package com.sebas.globalest.tour.infrastructure.adapter.in.web.media;

public record UploadedImageResponseDto(
        String url,
        String filename,
        String contentType,
        long sizeBytes,
        int width,
        int height
) {
}
