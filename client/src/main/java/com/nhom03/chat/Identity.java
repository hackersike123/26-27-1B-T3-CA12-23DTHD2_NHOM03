package com.nhom03.chat;

import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.hpke.HPKE;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Identity {
    private final HPKE suite = new HPKE(HPKE.mode_auth, HPKE.kem_X25519_SHA256,
            HPKE.kdf_HKDF_SHA256, HPKE.aead_AES_GCM256);
    private final AsymmetricCipherKeyPair pair;
    private final String owner;
    final Archive archive;
    private final Map<String,String> verified = new HashMap<>();
    private final Set<String> seen = new LinkedHashSet<>();
    private static final byte[] INFO = "nhom03/chat/v1".getBytes(UTF_8);

    Identity(Path dir, String name, char[] phrase) throws Exception {
        if (!name.matches("[a-z0-9_]{3,32}") || phrase.length < 12)
            throw new IllegalArgumentException();
        owner = name;
        Files.createDirectories(dir);
        Path file = dir.resolve(name + ".vault");
        boolean load = Files.exists(file);
        byte[] data = load ? Files.readAllBytes(file) : new byte[76];
        if (data.length != 76) throw new GeneralSecurityException();
        // 16-byte salt, 12-byte IV, 32-byte private key and 16-byte authentication tag.
        if (!load) new SecureRandom().nextBytes(data);
        var spec = new PBEKeySpec(phrase, Arrays.copyOf(data, 16), 600000, 256);
        try {
            var factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            var key = new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(load ? Cipher.DECRYPT_MODE : Cipher.ENCRYPT_MODE, key,
                    new GCMParameterSpec(128, data, 16, 12));
            cipher.updateAAD(name.getBytes(UTF_8));
            if (load) {
                byte[] secret = cipher.doFinal(data, 28, 48);
                try { pair = suite.deserializePrivateKey(secret, null); }
                finally { Arrays.fill(secret, (byte) 0); }
            } else {
                pair = suite.generatePrivateKey();
                byte[] secret = suite.serializePrivateKey(pair.getPrivate());
                try { cipher.doFinal(secret, 0, secret.length, data, 28); }
                finally { Arrays.fill(secret, (byte) 0); }
                Files.write(file, data, StandardOpenOption.CREATE_NEW);
            }
            byte[] raw = suite.serializePrivateKey(pair.getPrivate());
            try { archive = new Archive(dir, owner, raw); }
            finally { Arrays.fill(raw, (byte) 0); }
        } finally {
            spec.clearPassword();
        }
    }

    String publicKey() {
        return Base64.getEncoder().encodeToString(suite.serializePublicKey(pair.getPublic()));
    }

    String comparison(String peer, String key) throws GeneralSecurityException {
        String a = owner + ":" + publicKey();
        String b = peer + ":" + key;
        String ordered = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(ordered.getBytes(UTF_8));
        return HexFormat.of().withUpperCase().formatHex(digest).replaceAll("(.{8})(?!$)", "$1 ");
    }

    void verify(String peer, String key) { verified.put(peer, key); }
    void forget(String peer) { verified.remove(peer); }
    boolean trusted(String peer, String key) { return key != null && key.equals(verified.get(peer)); }

    private byte[] checked(String peer, String key) throws GeneralSecurityException {
        if (!trusted(peer, key)) throw new GeneralSecurityException("Unverified identity");
        return Base64.getDecoder().decode(key);
    }

    String seal(String peer, String key, String text) throws Exception {
        byte[] plain = text.getBytes(UTF_8);
        if (text.isBlank() || plain.length > 524352) throw new IllegalArgumentException();
        var ctx = suite.setupAuthS(suite.deserializePublicKey(checked(peer, key)), INFO, pair);
        byte[] ct = ctx.seal((owner + ":" + peer).getBytes(UTF_8), plain);
        byte[] box = ByteBuffer.allocate(32 + ct.length).put(ctx.getEncapsulation()).put(ct).array();
        return Base64.getEncoder().encodeToString(box);
    }

    String open(String peer, String key, String box) throws Exception {
        byte[] data = Base64.getDecoder().decode(box);
        if (data.length < 49 || data.length > 524400) throw new GeneralSecurityException();
        String id = Base64.getEncoder().encodeToString(Arrays.copyOf(data, 32));
        if (seen.contains(id)) throw new GeneralSecurityException("Duplicate");
        var ctx = suite.setupAuthR(Arrays.copyOf(data, 32), pair, INFO,
                suite.deserializePublicKey(checked(peer, key)));
        byte[] plain = ctx.open((peer + ":" + owner).getBytes(UTF_8), data, 32, data.length - 32);
        if (seen.size() >= 2048) seen.remove(seen.iterator().next());
        seen.add(id);
        return new String(plain, UTF_8);
    }
}
