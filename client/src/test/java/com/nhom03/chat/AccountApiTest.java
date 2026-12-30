package com.nhom03.chat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AccountApiTest {
    private final AccountApi api = new AccountApi(Integer.getInteger("test.port", 5000));
    private final String password = UUID.randomUUID().toString();

    @Test void rejectsInvalidInputBeforeConnecting() {
        assertThrows(AccountApi.Problem.class, () -> api.register("A!", password));
        assertThrows(AccountApi.Problem.class, () -> api.register("valid_user", "short"));
        assertThrows(AccountApi.Problem.class, () -> api.register("valid_user", "đ".repeat(513)));
        assertFalse(api.active());
    }

    @Test void unavailableServerDoesNotCreateSession() throws Exception {
        int port;
        try (var socket = new java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            port = socket.getLocalPort();
        }
        var offline = new AccountApi(port);
        assertThrows(java.io.IOException.class, () -> offline.login("demo", password));
        assertFalse(offline.active());
    }

    @Test @EnabledIfSystemProperty(named="test.port", matches="[0-9]+")
    void accountLifecycle() throws Exception {
        String name = "test_" + password.substring(0, 8);
        api.register(name, password);
        assertThrows(AccountApi.Problem.class, () -> api.register(name, password));
        assertThrows(AccountApi.Problem.class, () -> api.login(name, password + "x"));
        assertFalse(api.active());
        api.login(name, password);
        var user = api.me();
        assertEquals(name, user.username());
        assertTrue(user.id() > 0);
        api.logout();
        assertFalse(api.active());
        assertThrows(AccountApi.Problem.class, api::me);
    }
}
