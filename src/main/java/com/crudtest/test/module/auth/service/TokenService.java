package com.crudtest.test.module.auth.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.crudtest.test.module.user.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Service
public class TokenService {

    private static final String ISSUER = "Ymid";
    private static final int MIN_SECRET_LENGTH = 32;

    private final Algorithm algorithm;

    // El secreto llega por la variable de entorno JWT_SECRET; sin él (o si es
    // corto) la aplicación no arranca, en vez de firmar con una clave débil.
    public TokenService(@Value("${api.security.token.secret}") String secret) {
        if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos " + MIN_SECRET_LENGTH + " caracteres");
        }
        this.algorithm = Algorithm.HMAC256(secret);
    }

    // token de usuario
    public String generateToken(User user) {
        validateUser(user);
        try {
            return JWT.create()
                    .withIssuer(ISSUER)
                    .withIssuedAt(new Date())
                    .withSubject(user.getUuid())
                    .withIssuedAt(new Date())
                    .withExpiresAt(getExpirationTime())
                    .withJWTId(UUID.randomUUID().toString())
                    .sign(algorithm);
        } catch (JWTCreationException e) {
            throw new RuntimeException("Error al generar el token", e);
        }
    }

    // verificacion del token si es valido
    public String getSubject(String token) {
        try {
            DecodedJWT jwt = JWT.require(algorithm)
                    .withIssuer(ISSUER)
                    .acceptLeeway(10)
                    .build()
                    .verify(token);
            return jwt.getSubject();
        } catch (Exception e) {
            throw new RuntimeException("Token inválido o expirado", e);
        }
    }

    // Token parcial para nuevos usuarios
    public String generatePartialToken(User user) {
        validateUser(user);
        try {
            return JWT.create()
                    .withIssuer(ISSUER)
                    .withIssuedAt(new Date())
                    .withSubject(user.getUuid())
                    .withIssuedAt(new Date())
                    .withExpiresAt(getExpirationTimePartial())
                    .withJWTId(UUID.randomUUID().toString())
                    .sign(algorithm);
        } catch (JWTCreationException e) {
            throw new RuntimeException("Error al generar el token", e);
        }
    }

    // Instantes absolutos: antes se interpretaba la hora local como -05:00,
    // y en un servidor en otra zona horaria los tokens duraban horas de más
    private Instant getExpirationTime() {
        return Instant.now().plus(1, ChronoUnit.HOURS);
    }

    public Instant getExpirationTimePartial() {
        return Instant.now().plus(15, ChronoUnit.MINUTES);
    }

    private void validateUser(User user) {
        if (user.getEmail() == null || user.getId() == null) {
            throw new IllegalArgumentException("El usuario no tiene email o uuid");
        }
    }

}
