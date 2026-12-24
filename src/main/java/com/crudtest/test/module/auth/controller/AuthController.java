package com.crudtest.test.module.auth.controller;

import com.crudtest.test.module.auth.security.AttemptLimiter;
import com.crudtest.test.module.user.dto.LoginDTO;
import com.crudtest.test.module.auth.dto.JwtTokenDTO;
import com.crudtest.test.module.user.model.User;
import com.crudtest.test.module.auth.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@AllArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final AttemptLimiter attemptLimiter;

    @PostMapping("/login")
    public ResponseEntity<JwtTokenDTO> authenticate(@RequestBody @Valid LoginDTO login, HttpServletRequest request) {
        String address = request.getRemoteAddr();
        attemptLimiter.beforeLogin(address, login.email());
        var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(login.email(), login.password()));
        attemptLimiter.loginSucceeded(address, login.email());
        return ResponseEntity.ok(new JwtTokenDTO(tokenService.generateToken((User) authentication.getPrincipal())));
    }
}
