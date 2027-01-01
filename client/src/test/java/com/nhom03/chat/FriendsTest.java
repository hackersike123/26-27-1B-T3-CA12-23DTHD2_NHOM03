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

    @Test void encryptedChat(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        try (Peer a = new Peer(); Peer b = new Peer()) {
            var alice = new Identity(dir, a.name, "alice test vault".toCharArray());
            var bob = new Identity(dir, b.name, "bob test vault".toCharArray());
            String ak = alice.publicKey(), bk = bob.publicKey();
            a.socket.send(java.util.Map.of("type", "publish", "key", ak));
            b.socket.send(java.util.Map.of("type", "publish", "key", bk));
            a.next("ok");
            b.next("ok");
            assertEquals(alice.comparison(b.name, bk), bob.comparison(a.name, ak));
            alice.verify(b.name, bk);
            bob.verify(a.name, ak);
            String text = "Xin chào từ JavaFX";
            var msg = java.util.Map.of("type", "chat", "to", b.name,
                    "key", bk, "box", alice.seal(b.name, bk, text));
            a.socket.send(msg);
            assertEquals("forbidden", a.next("error").path("code").asText());
            a.socket.send("add", b.name);
            a.next("ok");
            assertTrue(a.contact().path("keys").isEmpty());
            assertTrue(b.contact().path("keys").isEmpty());
            b.socket.send("add", a.name);
            b.next("ok");
            assertEquals(bk, a.contact().path("keys").get(0).asText());
            assertEquals(ak, b.contact().path("keys").get(0).asText());
            a.socket.send(java.util.Map.of("type", "chat", "to", b.name, "key", bk, "box", "bad"));
            assertEquals("invalid", a.next("error").path("code").asText());
            a.socket.send(msg);
            a.next("ok");
            var received = b.next("chat");
            assertFalse(received.toString().contains(text));
            assertEquals(a.name, received.path("from").asText());
            assertEquals(text, bob.open(a.name, received.path("key").asText(), received.path("box").asText()));
            b.socket.send(java.util.Map.of("type", "chat", "to", a.name, "key", ak,
                    "box", bob.seal(a.name, ak, "Đã nhận")));
            b.next("ok");
            assertEquals("Đã nhận", alice.open(b.name, bk, a.next("chat").path("box").asText()));
        }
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
