package com.crudtest.test.module.auth.security;

import com.crudtest.test.infra.errors.exceptions.InvalidTokenException;
import com.crudtest.test.module.auth.service.TokenService;
import com.crudtest.test.module.user.model.User;
import com.crudtest.test.module.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class SecurityFilter extends OncePerRequestFilter {

    private final TokenService tokenService;
    private final UserRepository userRepository;

    public SecurityFilter(TokenService tokenService, UserRepository userRepository) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = extractToken(request);
        if (token != null) {
            // Solo un token de acceso válido de una cuenta activa autentica la
            // petición. Un token parcial, expirado o manipulado (o una cuenta
            // desactivada) deja la petición como anónima, y Spring Security la
            // rechaza en cualquier ruta protegida.
            try {
                String uuid = tokenService.getAccessSubject(token);
                userRepository.findByUuid(uuid).filter(User::isEnabled).ifPresent(user -> {
                    var auth = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(auth);
                });
            } catch (InvalidTokenException ignored) {
                // petición anónima
            }
        }
        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        final String BEARER_PREFIX = "Bearer ";
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length());
        }
        return null;
    }

}
