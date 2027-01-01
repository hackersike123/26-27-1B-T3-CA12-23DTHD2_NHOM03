package com.nhom03.chat;

import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class IdentityTest {
    @TempDir Path dir;
    final char[] phrase = "test vault only".toCharArray();

    @Test void vault() throws Exception {
        var a = new Identity(dir, "alice", phrase);
        assertThrows(javax.crypto.AEADBadTagException.class,
                () -> new Identity(dir, "alice", "other password".toCharArray()));
        assertEquals(a.publicKey(), new Identity(dir, "alice", phrase).publicKey());
    }

    @Test void encryptedHistory() throws Exception {
        var archive = new Identity(dir, "alice", phrase).archive;
        var content = Archive.Content.text("Tin riêng tư");
        String id = Archive.id("test");
        archive.save("bob", id, true, content);
        archive.save("bob", id, true, content);
        assertEquals(1, archive.entries("bob").size());
        var path = dir.resolve("alice.history/bob/" + id + ".msg");
        byte[] raw = java.nio.file.Files.readAllBytes(path);
        assertFalse(new String(raw, java.nio.charset.StandardCharsets.UTF_8).contains(content.text()));
        raw[13] ^= 1;
        java.nio.file.Files.write(path, raw);
        assertThrows(javax.crypto.AEADBadTagException.class, () -> archive.entries("bob"));
        assertThrows(IllegalArgumentException.class,
                () -> new Archive.Content(null, "../bad", new byte[1]).encode());
        assertThrows(IllegalArgumentException.class,
                () -> new Archive.Content(null, "big", new byte[Archive.MAX_FILE + 1]).encode());
    }

    @Test void authenticatedChat() throws Exception {
        var a = new Identity(dir, "alice", phrase);
        var b = new Identity(dir, "bob", phrase);
        String ak = a.publicKey(), bk = b.publicKey();
        assertEquals(a.comparison("bob", bk), b.comparison("alice", ak));
        assertThrows(java.security.GeneralSecurityException.class, () -> a.seal("bob", bk, "Hi"));
        a.verify("bob", bk);
        b.verify("alice", ak);
        String box = a.seal("bob", bk, "Chào bạn!");
        byte[] altered = Base64.getDecoder().decode(box);
        altered[altered.length - 1] ^= 1;
        assertThrows(org.bouncycastle.crypto.InvalidCipherTextException.class,
                () -> b.open("alice", ak, Base64.getEncoder().encodeToString(altered)));
        assertEquals("Chào bạn!", b.open("alice", ak, box));
        assertThrows(java.security.GeneralSecurityException.class, () -> b.open("alice", ak, box));
        assertFalse(a.trusted("bob", ak));
    }
}
