package com.crudtest.test.module.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UsernameChangeDTO(
        @NotNull Long id,
        @NotBlank @Size(min = 3, max = 15) @Pattern(regexp = "^[a-zA-Z0-9._-]+$") String username) {
}
