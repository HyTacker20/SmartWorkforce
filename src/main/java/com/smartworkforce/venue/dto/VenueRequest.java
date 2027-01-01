package com.smartworkforce.venue.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VenueRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 300) @Schema(types = {"string", "null"}) String address,
        @NotBlank @ValidTimeZone String timeZone
) {
}
