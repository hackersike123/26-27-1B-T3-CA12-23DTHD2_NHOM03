package com.nhom03.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Archive {
    private final Path root;
    private final SecretKeySpec key;
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final SecureRandom RANDOM = new SecureRandom();
    static final int MAX_FILE = 256 * 1024;

    record Content(String text, String filename, byte[] data) {
        static Content text(String value) { return new Content(value, null, null); }
        String encode() throws Exception {
            validate();
            return JSON.writeValueAsString(this);
        }
        static Content decode(String value) throws Exception {
            Content content = JSON.readValue(value, Content.class);
            content.validate();
            return content;
        }
        void validate() {
            if (data == null) {
                if (filename != null || text == null || text.isBlank() || text.getBytes(UTF_8).length > 1024)
                    throw new IllegalArgumentException();
            } else if (text != null || filename == null || filename.isBlank() || filename.length() > 255
                    || filename.matches("(?s).*[\\\\/:*?\"<>|\\p{Cntrl}].*")
                    || filename.equals(".") || filename.equals("..") || data.length > MAX_FILE) {
                throw new IllegalArgumentException();
            }
        }
        String display() {
            return data == null ? text : "Tệp " + filename + " (" + data.length + " byte)";
        }
    }

    record Entry(long time, boolean mine, Content content) {
        @Override public String toString() {
            return new Date(time) + " · " + content.filename();
        }
    }

    Archive(Path directory, String owner, byte[] secret) throws Exception {
        root = directory.resolve(owner + ".history");
        Files.createDirectories(root);
        var digest = MessageDigest.getInstance("SHA-256");
        digest.update("nhom03/local-archive/v1".getBytes(UTF_8));
        key = new SecretKeySpec(digest.digest(secret), "AES");
    }

    static String id(String box) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(box.getBytes(UTF_8)));
    }

    private Path folder(String peer) {
        if (!peer.matches("[a-z0-9_]{3,32}")) throw new IllegalArgumentException();
        return root.resolve(peer);
    }

    private Cipher cipher(int mode, Path path, byte[] nonce) throws Exception {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(128, nonce));
        cipher.updateAAD((path.getParent().getFileName() + "/" + path.getFileName()).getBytes(UTF_8));
        return cipher;
    }

    private void write(Path path, byte[] value) throws Exception {
        Files.createDirectories(path.getParent());
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, path, nonce).doFinal(value);
        Path temp = Files.createTempFile(path.getParent(), "pending-", ".tmp");
        try {
            try (var out = Files.newOutputStream(temp)) {
                out.write(nonce);
                out.write(encrypted);
            }
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private byte[] read(Path path) throws Exception {
        byte[] data = Files.readAllBytes(path);
        if (data.length < 28) throw new GeneralSecurityException();
        return cipher(Cipher.DECRYPT_MODE, path, Arrays.copyOf(data, 12)).doFinal(data, 12, data.length - 12);
    }

    void pin(String peer, String publicKey) throws Exception {
        write(folder(peer).resolve("verified"), publicKey.getBytes(UTF_8));
    }

    boolean matches(String peer, String publicKey) throws Exception {
        Path path = folder(peer).resolve("verified");
        return Files.exists(path) && new String(read(path), UTF_8).equals(publicKey);
    }

    boolean contains(String peer, String id) throws Exception {
        if (!id.matches("[a-f0-9]{64}")) throw new IllegalArgumentException();
        Path path = folder(peer).resolve(id + ".msg");
        if (!Files.exists(path)) return false;
        read(path);
        return true;
    }

    void save(String peer, String id, boolean mine, Content content) throws Exception {
        if (contains(peer, id)) return;
        content.validate();
        var entry = new Entry(System.currentTimeMillis(), mine, content);
        write(folder(peer).resolve(id + ".msg"), JSON.writeValueAsBytes(entry));
    }

    List<Entry> entries(String peer) throws Exception {
        List<Entry> result = new ArrayList<>();
        if (Files.isDirectory(folder(peer))) {
            try (var files = Files.newDirectoryStream(folder(peer), "*.msg")) {
                for (Path file : files) result.add(JSON.readValue(read(file), Entry.class));
            }
        }
        result.sort(Comparator.comparingLong(Entry::time));
        return result;
    }
}
