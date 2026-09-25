package com.crudtest.test.module.auth.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTCreationException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.crudtest.test.infra.errors.exceptions.InvalidTokenException;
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
    private static final String TYPE_CLAIM = "typ";
    private static final String ACCESS = "access";
    private static final String PARTIAL = "partial";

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
                    .withClaim(TYPE_CLAIM, ACCESS)
                    .withExpiresAt(getExpirationTime())
                    .withJWTId(UUID.randomUUID().toString())
                    .sign(algorithm);
        } catch (JWTCreationException e) {
            throw new RuntimeException("Error al generar el token", e);
        }
    }

    // Subject de un token de acceso: el único tipo que autentica peticiones
    public String getAccessSubject(String token) {
        return verify(token, ACCESS);
    }

    // Subject de un token parcial: solo sirve para completar el registro
    public String getPartialSubject(String token) {
        return verify(token, PARTIAL);
    }

    // La firma no basta: el claim de tipo impide usar un token parcial como
    // token de acceso (antes eran intercambiables)
    private String verify(String token, String expectedType) {
        try {
            DecodedJWT jwt = JWT.require(algorithm)
                    .withIssuer(ISSUER)
                    .withClaim(TYPE_CLAIM, expectedType)
                    .acceptLeeway(10)
                    .build()
                    .verify(token);
            return jwt.getSubject();
        } catch (JWTVerificationException e) {
            throw new InvalidTokenException("Token inválido o expirado");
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
                    .withClaim(TYPE_CLAIM, PARTIAL)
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
