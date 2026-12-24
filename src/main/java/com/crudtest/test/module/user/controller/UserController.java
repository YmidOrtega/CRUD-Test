package com.crudtest.test.module.user.controller;

import com.crudtest.test.module.auth.security.AttemptLimiter;
import com.crudtest.test.module.user.dto.PublicUserDTO;
import com.crudtest.test.module.user.model.Status;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.prepost.PreAuthorize;
import com.crudtest.test.infra.errors.exceptions.TokenAlreadyUsedException;
import com.crudtest.test.infra.errors.exceptions.TokenExpiredException;
import com.crudtest.test.module.user.model.User;
import com.crudtest.test.module.user.dto.AuthUserDTO;
import com.crudtest.test.module.user.dto.*;
import com.crudtest.test.module.user.repository.UserRepository;
import com.crudtest.test.module.user.service.UserRegistrationService;
import com.crudtest.test.module.user.service.UserStatusService;
import com.crudtest.test.module.user.service.UserUpdateService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Optional;

@RestController
@SecurityRequirement(name = "bearer-key")
public class UserController {

    private static final int MAX_PAGE_SIZE = 50;

    private final UserStatusService userStatusService;
    private final UserRegistrationService userRegistrationService;
    private final UserRepository userRepository;
    private final UserUpdateService userUpdateService;
    private final AttemptLimiter attemptLimiter;

    public UserController(UserStatusService userStatusService, UserRegistrationService userRegistrationService,
            UserRepository userRepository,
            UserUpdateService userUpdateService, AttemptLimiter attemptLimiter) {
        this.userStatusService = userStatusService;
        this.userRegistrationService = userRegistrationService;
        this.userRepository = userRepository;
        this.userUpdateService = userUpdateService;
        this.attemptLimiter = attemptLimiter;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<UserResponseDTO> createdUser(@Valid @RequestBody AuthUserDTO authUserDTO,
                                                       UriComponentsBuilder uriBuilder, HttpServletRequest request) {

        String ip = request.getRemoteAddr();
        attemptLimiter.beforeRegistration(ip);
        // user_agent es NOT NULL: sin este valor por defecto, un cliente que no
        // envía la cabecera no podía registrarse
        String userAgent = Optional.ofNullable(request.getHeader("User-Agent")).orElse("unknown");
        userAgent = userAgent.substring(0, Math.min(userAgent.length(), 255));
        UserResponseDTO userResponseDTO = userRegistrationService.createUser(authUserDTO, ip, userAgent);

        URI uri = uriBuilder.path("/user/{uuid}").buildAndExpand(userResponseDTO.uuid()).toUri();
        return ResponseEntity.created(uri).body(userResponseDTO);
    }

    @PostMapping("/complete-registration")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<UserDefaultDTO> completeRegistration(
            @Valid @RequestBody UserProfileCompletionDTO userProfileCompletionDTO,
            @RequestHeader("Authorization") String partialToken, UriComponentsBuilder uriBuilder)
            throws TokenExpiredException, TokenAlreadyUsedException {

        UserDefaultDTO userDefaultDTO = userRegistrationService.completeRegistration(userProfileCompletionDTO,
                partialToken);
        URI uri = uriBuilder.path("/user/{uuid}").buildAndExpand(userDefaultDTO.uuid()).toUri();
        return ResponseEntity.ok().location(uri).body(userDefaultDTO);
    }

    // Orden fijo: ordenar por un campo que no se muestra (teléfono, fecha de
    // nacimiento) permitía deducir su valor comparando posiciones.
    @GetMapping("/")
    public PagedModel<PublicUserDTO> listUsers(@RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) int size) {
        var pagination = PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE), Sort.by("id"));
        return new PagedModel<>(userRepository.findByActiveTrueAndStatus(Status.ACTIVE, pagination)
                .map(user -> new PublicUserDTO(user.getUuid(), user.getProfileName())));
    }

    @PutMapping("/")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<UserDefaultDTO> updateUser(@Valid @RequestBody UsernameChangeDTO usernameChangeDTO,
                                                     @AuthenticationPrincipal User currentUser) {
        requireSelfOrAdmin(currentUser, usernameChangeDTO.id());
        User user = userUpdateService.updateUsername(usernameChangeDTO);
        UserDefaultDTO userDefaultDTO = new UserDefaultDTO(
                user.getUuid(),
                user.getPlanId().getName(),
                user.getProfileName(),
                user.getRoleId().getName());
        return ResponseEntity.ok(userDefaultDTO);
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<Void> deactivateUser(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
        requireSelfOrAdmin(currentUser, id);
        userStatusService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    // En el método, y no por ruta y verbo: HEAD también llega aquí
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<UserInformationDTO> userInformation(@PathVariable Long id) {
        UserInformationDTO userInformationDTO = userStatusService.userInformationDTO(id);
        return ResponseEntity.ok(userInformationDTO);
    }

    // El id viene del cliente: sin esta comprobación, cualquier usuario
    // autenticado podía renombrar o desactivar la cuenta de otro
    private void requireSelfOrAdmin(User currentUser, Long targetId) {
        if (currentUser.getId().equals(targetId)) return;
        String role = currentUser.getRoleId().getName();
        boolean allowed = role.equals("ROLE_SUPER_ADMIN") || role.equals("ROLE_ADMIN") && !isSuperAdmin(targetId);
        if (!allowed) {
            throw new AccessDeniedException("No puedes modificar la cuenta de otro usuario");
        }
    }

    private boolean isSuperAdmin(Long id) {
        return userRepository.findById(id)
                .filter(user -> user.getRoleId().getName().equals("ROLE_SUPER_ADMIN"))
                .isPresent();
    }
}
