package com.hotelsbook.services.com_hotelsbook_services.dto.request;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record HotelFilterRequestDto(
    @Min(1) @Max(5) Integer stars, 
    Long cityId, 
    List<Long> amenitiesId,
    @Size(max = 50) String name,
    Boolean hasSuite) {
}
