package com.crudtest.test.module.user.dto;

// Lo que cualquier usuario puede saber de otro. Ni correo ni rol: juntos
// señalaban qué cuenta atacar.
public record PublicUserDTO(String uuid, String username) {
}
