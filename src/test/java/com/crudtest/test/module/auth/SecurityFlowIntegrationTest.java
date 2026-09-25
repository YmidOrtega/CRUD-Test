package com.crudtest.test.module.auth;

import com.crudtest.test.module.user.dto.AddressDTO;
import com.crudtest.test.module.user.dto.AuthUserDTO;
import com.crudtest.test.module.user.dto.UserProfileCompletionDTO;
import com.crudtest.test.module.user.model.User;
import com.crudtest.test.module.user.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Flujo de registro y autenticación de punta a punta contra MySQL real:
 * cada test cubre una garantía de seguridad de la API.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityFlowIntegrationTest {

    private static final String PASSWORD = "Secret123.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    private record Registered(String uuid, String email, String partialToken) {
    }

    @Test
    @DisplayName("Un token parcial no da acceso a los endpoints protegidos")
    void partialTokenCannotAccessProtectedEndpoints() throws Exception {
        Registered user = register();

        mockMvc.perform(get("/").header("Authorization", bearer(user.partialToken())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Un usuario PENDING no puede iniciar sesión")
    void pendingUserCannotLogIn() throws Exception {
        Registered user = register();

        login(user.email()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("El token parcial solo completa el registro una vez")
    void partialTokenIsSingleUse() throws Exception {
        Registered user = register();

        completeRegistration(user, user.partialToken()).andExpect(status().isOk());
        completeRegistration(user, user.partialToken()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un token de acceso no sirve para completar un registro")
    void accessTokenCannotCompleteRegistration() throws Exception {
        String accessToken = activeUserToken(register());
        Registered pending = register();

        completeRegistration(pending, accessToken).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Un usuario activo accede con su token de acceso")
    void activeUserCanUseAccessToken() throws Exception {
        String accessToken = activeUserToken(register());

        mockMvc.perform(get("/").header("Authorization", bearer(accessToken)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un usuario solo puede desactivar su propia cuenta, y su token deja de valer")
    void userCanOnlyDeactivateOwnAccount() throws Exception {
        Registered alice = register();
        Registered bob = register();
        String aliceToken = activeUserToken(alice);
        activeUserToken(bob);

        mockMvc.perform(delete("/" + idOf(bob)).header("Authorization", bearer(aliceToken)))
                .andExpect(status().isForbidden());
        assertThat(userRepository.findByUuid(bob.uuid())).get().extracting(User::isActive).isEqualTo(true);

        mockMvc.perform(delete("/" + idOf(alice)).header("Authorization", bearer(aliceToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/").header("Authorization", bearer(aliceToken)))
                .andExpect(status().isForbidden());
    }

    private Registered register() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@test.com";
        String body = objectMapper.writeValueAsString(new AuthUserDTO(email, PASSWORD));
        String json = mockMvc.perform(post("/register").contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(json);
        return new Registered(node.get("uuid").asText(), email, node.get("tokenPartial").asText());
    }

    private ResultActions completeRegistration(Registered user, String token) throws Exception {
        var profile = new UserProfileCompletionDTO(
                user.uuid(),
                "Test",
                "User",
                "u" + UUID.randomUUID().toString().substring(0, 12),
                LocalDate.of(1995, 5, 20),
                String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L)),
                new AddressDTO("Calle 1", "Bogota", "Cundinamarca", "110111", "Colombia"));
        return mockMvc.perform(post("/complete-registration")
                .header("Authorization", bearer(token))
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(profile)));
    }

    private ResultActions login(String email) throws Exception {
        String body = objectMapper.writeValueAsString(new AuthUserDTO(email, PASSWORD));
        return mockMvc.perform(post("/login").contentType(APPLICATION_JSON).content(body));
    }

    private String activeUserToken(Registered user) throws Exception {
        completeRegistration(user, user.partialToken()).andExpect(status().isOk());
        String json = login(user.email())
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("token").asText();
    }

    private long idOf(Registered user) {
        return userRepository.findByUuid(user.uuid()).orElseThrow().getId();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
