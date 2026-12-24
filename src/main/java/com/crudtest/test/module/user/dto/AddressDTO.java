package com.crudtest.test.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressDTO(
                @NotBlank @Size(max = 255) String streetAddress,
                @NotBlank @Size(max = 255) String city,
                @NotBlank @Size(min = 2, max = 50) @Pattern(regexp = "^[\\p{L} .'-]+$") String state,
                @NotBlank @Size(min = 5, max = 10) @Pattern(regexp = "^[0-9]+$") String zipCode,
                @NotBlank @Size(min = 2, max = 50) @Pattern(regexp = "^[\\p{L} .'-]+$") String country) {
}
