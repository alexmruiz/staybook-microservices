package com.hotelsbook.reviews.dto.response;

import java.time.Instant;

public record ReviewResponseDto(
        String id,
        Long hotelId,
        Long userId,
        Double qualification,
        String description,
        Instant createdAt) {
}