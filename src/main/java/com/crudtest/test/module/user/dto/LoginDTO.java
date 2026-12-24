package com.crudtest.test.module.user.dto;

import jakarta.validation.constraints.NotBlank;

// Sin reglas de longitud: una cuenta con una clave antigua debe poder entrar
public record LoginDTO(
        @NotBlank String email,
        @NotBlank String password) {
}
