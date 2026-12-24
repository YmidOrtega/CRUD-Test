package com.crudtest.test.module.auth.security;

import com.crudtest.test.infra.errors.exceptions.TooManyAttemptsException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Frena a quien prueba claves o crea cuentas en serie. Cuenta en memoria: vale
 * para una sola instancia, y reiniciar la aplicación pone los contadores a cero.
 */
@Component
public class AttemptLimiter {

    private static final int FAILURES_PER_ACCOUNT = 5;
    private static final int FAILURES_PER_ADDRESS = 50;
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final int REGISTRATIONS_PER_ADDRESS = 20;
    private static final Duration REGISTRATION_WINDOW = Duration.ofHours(1);

    private record Window(int count, Instant resetsAt) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    // Se cuenta antes de comprobar la clave: si se contara después, muchas
    // peticiones simultáneas pasarían todas antes del primer fallo.
    public void beforeLogin(String address, String email) {
        count(addressKey(address), FAILURES_PER_ADDRESS, LOGIN_WINDOW);
        count(accountKey(address, email), FAILURES_PER_ACCOUNT, LOGIN_WINDOW);
    }

    public void loginSucceeded(String address, String email) {
        windows.remove(accountKey(address, email));
        windows.computeIfPresent(addressKey(address), (key, window) ->
                window.count() <= 1 ? null : new Window(window.count() - 1, window.resetsAt()));
    }

    public void beforeRegistration(String address) {
        count("register " + network(address), REGISTRATIONS_PER_ADDRESS, REGISTRATION_WINDOW);
    }

    private void count(String key, int max, Duration length) {
        Instant now = Instant.now();
        Window window = windows.compute(key, (k, current) ->
                current == null || !current.resetsAt().isAfter(now)
                        ? new Window(1, now.plus(length))
                        : new Window(Math.min(current.count(), max) + 1, current.resetsAt()));
        if (window.count() > max) {
            throw new TooManyAttemptsException(Math.max(1, Duration.between(now, window.resetsAt()).toSeconds()));
        }
    }

    @Scheduled(fixedDelay = 300_000)
    void forgetExpired() {
        Instant now = Instant.now();
        windows.values().removeIf(window -> !window.resetsAt().isAfter(now));
    }

    private static String addressKey(String address) {
        return "login " + network(address);
    }

    // La dirección forma parte de la clave: así nadie bloquea la cuenta de otro
    // fallando a propósito desde su propia conexión.
    private static String accountKey(String address, String email) {
        return addressKey(address) + " " + email.toLowerCase(Locale.ROOT);
    }

    // En IPv6 una sola conexión recibe un bloque /64 entero: se cuenta el bloque.
    private static String network(String address) {
        try {
            InetAddress parsed = InetAddress.getByName(address);
            return parsed instanceof Inet6Address
                    ? HexFormat.of().formatHex(Arrays.copyOf(parsed.getAddress(), 8))
                    : parsed.getHostAddress();
        } catch (UnknownHostException e) {
            return address;
        }
    }
}
