package com.smartworkforce.venue.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(requiredProperties = {"id", "name", "address", "timeZone", "createdAt"})
public record VenueResponse(
        Long id,
        String name,
        @Schema(types = {"string", "null"}) String address,
        String timeZone,
        Instant createdAt
) {
}
