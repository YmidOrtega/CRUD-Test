package com.crudtest.test.module.user;

import com.crudtest.test.module.user.model.User;
import com.crudtest.test.module.user.repository.RoleRepository;
import com.crudtest.test.module.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Lo que una cuenta puede saber de otra, y lo que cuesta adivinar una clave.
 * Cada test reproduce un fallo que existía en la API.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountPrivacyIntegrationTest {

    private static final String PASSWORD = "Secret12345.";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @MockitoSpyBean
    private PasswordEncoder passwordEncoder;

    private record Account(long id, String email, String phone, String token) {
    }

    @Test
    @DisplayName("La lista de usuarios no revela correos ni roles")
    void listHidesEmailsAndRoles() throws Exception {
        Account victim = activeAccount();
        String body = send(get("/?size=2000"), activeAccount().token()).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("@test.com").doesNotContain("ROLE_").doesNotContain(victim.email());
    }

    @Test
    @DisplayName("El orden de la lista no depende de datos privados")
    void listIgnoresClientSort() throws Exception {
        activeAccount();
        String token = activeAccount().token();

        assertThat(uuids(token, "phoneNumber,asc")).isEqualTo(uuids(token, "phoneNumber,desc"));
    }

    @Test
    @DisplayName("HEAD exige el mismo permiso que GET para ver a otro usuario")
    void headNeedsAdminToo() throws Exception {
        Account victim = activeAccount();
        String token = activeAccount().token();

        send(get("/" + victim.id()), token).andExpect(status().isForbidden());
        send(head("/" + victim.id()), token).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Un SUPER_ADMIN puede ver usuarios, y un ADMIN no puede desactivarlo")
    void superAdminOutranksAdmin() throws Exception {
        Account root = withRole(activeAccount(), 3L);
        Account admin = withRole(activeAccount(), 2L);

        send(get("/" + admin.id()), root.token()).andExpect(status().isOk());
        send(delete("/" + root.id()), admin.token()).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ab", "<script>alert(1)</script>"})
    @DisplayName("Un nombre de usuario inválido se rechaza")
    void invalidUsernameIsRejected(String username) throws Exception {
        Account account = activeAccount();

        send(json(put("/"), """
                {"id": %d, "username": "%s"}""".formatted(account.id(), username)), account.token())
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El registro rechaza claves cortas o que BCrypt no puede usar enteras")
    void weakPasswordsAreRejected() throws Exception {
        for (String password : List.of("a", "corta123", "ñ".repeat(40))) {
            register(email(), password).andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("Fallar la clave varias veces frena los intentos, incluso con la correcta")
    void repeatedFailuresAreThrottled() throws Exception {
        String email = activeAccount().email();
        String ip = ip();

        for (int i = 0; i < 5; i++) {
            login(email, "incorrecta", ip).andExpect(status().isUnauthorized());
        }
        login(email, PASSWORD, ip).andExpect(status().isTooManyRequests());
        // Quien se equivoca no puede dejar fuera al dueño, que llega desde otra dirección
        login(email, PASSWORD, ip()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("El login hace el mismo trabajo exista o no la cuenta, esté activa o pendiente")
    void loginDoesNotRevealAccounts() throws Exception {
        String pending = email();
        register(pending, PASSWORD).andExpect(status().isCreated());

        for (String email : List.of(email(), pending)) {
            clearInvocations(passwordEncoder);
            login(email, "incorrecta", ip()).andExpect(status().isUnauthorized());
            verify(passwordEncoder, atLeastOnce()).matches(eq("incorrecta"), any());
        }
    }

    @Test
    @DisplayName("Un correo repetido responde 409 y un JSON roto 400, no 404")
    void errorsSayWhatHappened() throws Exception {
        register(activeAccount().email(), PASSWORD).andExpect(status().isConflict());
        send(json(post("/login"), "{roto"), null).andExpect(status().isBadRequest());
    }

    private List<String> uuids(String token, String sort) throws Exception {
        String body = send(get("/").param("size", "50").param("sort", sort), token)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.content[*].uuid");
    }

    private Account activeAccount() throws Exception {
        String email = email();
        String phone = String.valueOf(ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L));
        String created = register(email, PASSWORD).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String uuid = JsonPath.read(created, "$.uuid");
        send(json(post("/complete-registration"), """
                {"uuid": "%s", "firstName": "Test", "lastName": "User", "username": "u%s",
                 "birthDate": "1995-05-20", "phoneNumber": "%s",
                 "address": {"streetAddress": "Calle 1", "city": "Bogotá", "state": "Cundinamarca",
                             "zipCode": "110111", "country": "Colombia"}}"""
                .formatted(uuid, UUID.randomUUID().toString().substring(0, 12), phone)),
                JsonPath.read(created, "$.tokenPartial")).andExpect(status().isOk());
        String token = JsonPath.read(login(email, PASSWORD, ip()).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.token");
        long id = userRepository.findByUuid(uuid).orElseThrow().getId();
        return new Account(id, email, phone, token);
    }

    private Account withRole(Account account, long roleId) {
        User user = userRepository.findById(account.id()).orElseThrow();
        user.setRoleId(roleRepository.findById(roleId).orElseThrow());
        userRepository.save(user);
        return account;
    }

    private ResultActions register(String email, String password) throws Exception {
        return send(json(post("/register"), credentials(email, password)), null);
    }

    private ResultActions login(String email, String password, String ip) throws Exception {
        return mockMvc.perform(json(post("/login"), credentials(email, password)).with(from(ip)));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mockMvc.perform(request.with(from(ip())));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor from(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(APPLICATION_JSON).content(body);
    }

    private static String credentials(String email, String password) {
        return """
                {"email": "%s", "password": "%s"}""".formatted(email, password);
    }

    private static String email() {
        return "user-" + UUID.randomUUID() + "@test.com";
    }

    private static String ip() {
        var random = ThreadLocalRandom.current();
        return "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(256));
    }
}
