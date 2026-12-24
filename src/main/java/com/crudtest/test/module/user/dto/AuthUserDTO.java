package com.crudtest.test.module.user.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.nio.charset.StandardCharsets;

public record AuthUserDTO(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 10, message = "La clave debe tener al menos 10 caracteres") String password) {

    // BCrypt solo usa los primeros 72 bytes, y una ñ ocupa dos
    @AssertTrue(message = "La clave no puede pasar de 72 bytes")
    boolean isPasswordFullyHashed() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
