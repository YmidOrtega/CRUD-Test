package com.crudtest.test.module.user.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record UserProfileCompletionDTO(
        @NotNull String uuid,
        @NotBlank @Size(max = 50) String firstName,
        @NotBlank @Size(max = 50) String lastName,
        @NotBlank @Size(min = 3, max = 15) @Pattern(regexp = "^[a-zA-Z0-9._-]+$") String username,
        @NotNull @Past LocalDate birthDate,
        @NotBlank @Pattern(regexp = "^[0-9]{7,10}$") String phoneNumber,
        @NotNull @Valid AddressDTO address) {
}
