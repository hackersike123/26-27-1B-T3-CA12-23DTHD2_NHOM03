package com.nhom03.chat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Random;
import javax.crypto.AEADBadTagException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ArchiveTest {
    @TempDir Path home;
    private final char[] password = "local test phrase".toCharArray();

    @Test void receivedFileLimitIs256KiB() throws Exception {
        // Construct the wire payload independently of the sender's validation.
        byte[] oversized = new byte[256 * 1024 + 1];
        String payload = "{\"filename\":\"test.bin\",\"data\":\""
                + Base64.getEncoder().encodeToString(oversized) + "\"}";
        assertThrows(IllegalArgumentException.class, () -> Archive.Content.decode(payload));
        var archive = new Identity(home, "alice", password).archive;
        String id = Archive.id("oversize");
        assertThrows(IllegalArgumentException.class, () -> archive.save("bob", id, false,
                new Archive.Content(null, "test.bin", oversized)));
        assertFalse(archive.contains("bob", id));
    }

    @Test void wrongPasswordThenReopenPreservesFileAndPin() throws Exception {
        var alice = new Identity(home, "alice", password);
        var bob = new Identity(home, "bob", password);
        alice.archive.pin("bob", bob.publicKey());
        byte[] data = new byte[256 * 1024];
        new Random(16).nextBytes(data);
        String id = Archive.id("received");
        var file = new Archive.Content(null, "dữ liệu.bin", data);
        alice.archive.save("bob", id, false, file);
        Path vault = home.resolve("alice.vault");
        byte[] before = Files.readAllBytes(vault);
        assertThrows(AEADBadTagException.class,
                () -> new Identity(home, "alice", "wrong passphrase".toCharArray()));
        assertArrayEquals(before, Files.readAllBytes(vault));

        var reopened = new Identity(home, "alice", password);
        assertEquals(alice.publicKey(), reopened.publicKey());
        assertTrue(reopened.archive.matches("bob", bob.publicKey()));
        assertFalse(reopened.archive.matches("bob", alice.publicKey()));
        reopened.archive.save("bob", id, false, file);
        var entries = reopened.archive.entries("bob");
        assertEquals(1, entries.size());
        var entry = entries.getFirst();
        assertFalse(entry.mine());
        assertEquals(file.filename(), entry.content().filename());
        assertArrayEquals(data, entry.content().data());
        assertTrue(reopened.archive.entries("carol").isEmpty());
    }

    @Test void differentDeviceCannotReadCopiedHistory() throws Exception {
        var source = new Identity(home, "alice", password);
        String id = Archive.id("attachment");
        source.archive.save("bob", id, true, new Archive.Content(null, "a.bin", new byte[]{0, -1}));
        Path device = home.resolve("device2");
        var other = new Identity(device, "alice", password);
        Path relative = Path.of("alice.history", "bob", id + ".msg");
        Files.createDirectories(device.resolve(relative).getParent());
        Files.copy(home.resolve(relative), device.resolve(relative));
        assertThrows(AEADBadTagException.class, () -> other.archive.entries("bob"));
        assertThrows(AEADBadTagException.class, () -> other.archive.contains("bob", id));
    }
}
