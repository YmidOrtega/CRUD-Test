package com.crudtest.test.module.user.controller;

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

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    private final UserStatusService userStatusService;
    private final UserRegistrationService userRegistrationService;
    private final UserRepository userRepository;
    private final UserUpdateService userUpdateService;

    public UserController(UserStatusService userStatusService, UserRegistrationService userRegistrationService,
            UserRepository userRepository,
            UserUpdateService userUpdateService) {
        this.userStatusService = userStatusService;
        this.userRegistrationService = userRegistrationService;
        this.userRepository = userRepository;
        this.userUpdateService = userUpdateService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<UserResponseDTO> createdUser(@Valid @RequestBody AuthUserDTO authUserDTO,
                                                       UriComponentsBuilder uriBuilder, HttpServletRequest request) {

        String ip = request.getRemoteAddr();
        // user_agent es NOT NULL: sin este valor por defecto, un cliente que no
        // envía la cabecera no podía registrarse
        String userAgent = Optional.ofNullable(request.getHeader("User-Agent")).orElse("unknown");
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

    @GetMapping("/")
    public ResponseEntity<Page<UserDefaultDTO>> newUser(Pageable pagination) {
        Page<UserDefaultDTO> UserDTOPage = userRepository.findByActiveTrue(pagination)
                .map(user -> new UserDefaultDTO(
                        user.getUuid(),
                        user.getPlanId().getName(),
                        user.getUsername(),
                        user.getRoleId().getName()));

        return ResponseEntity.ok(UserDTOPage);
    }

    @PutMapping("/")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<UserDefaultDTO> updateUser(@RequestBody UsernameChangeDTO usernameChangeDTO,
                                                     @AuthenticationPrincipal User currentUser) {
        requireSelfOrAdmin(currentUser, usernameChangeDTO.id());
        User user = userUpdateService.updateUsername(usernameChangeDTO);
        UserDefaultDTO userDefaultDTO = new UserDefaultDTO(
                user.getUuid(),
                user.getPlanId().getName(),
                user.getUsername(),
                user.getRoleId().getName());
        return ResponseEntity.ok(userDefaultDTO);
    }


    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<User> deactivateUser(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
        requireSelfOrAdmin(currentUser, id);
        userStatusService.userDeactivatedDTO(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserInformationDTO> userInformation(@PathVariable Long id) {
        UserInformationDTO userInformationDTO = userStatusService.userInformationDTO(id);
        return ResponseEntity.ok(userInformationDTO);
    }

    // El id viene del cliente: sin esta comprobación, cualquier usuario
    // autenticado podía renombrar o desactivar la cuenta de otro
    private void requireSelfOrAdmin(User currentUser, Long targetId) {
        boolean isAdmin = currentUser.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        if (!isAdmin && !currentUser.getId().equals(targetId)) {
            throw new AccessDeniedException("No puedes modificar la cuenta de otro usuario");
        }
    }
}
