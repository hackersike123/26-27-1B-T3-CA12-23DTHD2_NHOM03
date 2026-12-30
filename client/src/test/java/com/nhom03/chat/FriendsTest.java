package com.nhom03.chat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="test.port", matches="[0-9]+")
class FriendsTest {
    static class Peer implements AutoCloseable {
        final AccountApi api = new AccountApi(Integer.getInteger("test.port"));
        final String name = "user_" + UUID.randomUUID().toString().substring(0, 8);
        final BlockingQueue<JsonNode> events = new LinkedBlockingQueue<>();
        final FriendChannel socket = new FriendChannel(events::add);

        Peer() throws Exception {
            String password = UUID.randomUUID().toString();
            api.register(name, password);
            api.login(name, password);
            api.connect(socket);
            assertTrue(next("contacts").path("contacts").isEmpty());
        }

        JsonNode next(String type) throws Exception {
            JsonNode event = events.poll(6, TimeUnit.SECONDS);
            assertNotNull(event, type);
            assertEquals(type, event.path("type").asText(), event.toString());
            return event;
        }

        JsonNode contact() throws Exception {
            return next("contacts").path("contacts").get(0);
        }

        public void close() { socket.close(); }
    }

    @Test void twoClients() throws Exception {
        try (Peer a = new Peer(); Peer b = new Peer()) {
            a.socket.send("ping", b.name);
            assertEquals("forbidden", a.next("error").path("code").asText());
            a.socket.send("add", b.name);
            a.next("ok");
            assertEquals("sent", a.contact().path("state").asText());
            assertEquals("received", b.contact().path("state").asText());
            b.socket.send("add", a.name);
            b.next("ok");
            assertTrue(a.contact().path("online").asBoolean());
            assertTrue(b.contact().path("online").asBoolean());
            a.socket.send("ping", b.name);
            a.next("ok");
            assertEquals(a.name, b.next("ping").path("from").asText());
            b.api.logout();
            b.next("offline");
            assertFalse(a.contact().path("online").asBoolean());
            a.socket.send("ping", b.name);
            assertEquals("offline", a.next("error").path("code").asText());
            a.socket.send("remove", b.name);
            a.next("ok");
            assertTrue(a.next("contacts").path("contacts").isEmpty());
        }
    }
}
