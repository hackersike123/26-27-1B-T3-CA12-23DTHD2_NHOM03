package com.nhom03.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Used by one background task at a time. */
final class AccountApi {
    private final HttpClient client;
    private final ObjectMapper json = new ObjectMapper();
    private final URI base;
    private String token;
    private long expires;

    AccountApi(int port) {
        String host = System.getenv("CHAT_TLS_HOST");
        var builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4));
        if (host == null) {
            base = URI.create("http://127.0.0.1:" + port + "/api/");
        } else {
            if (!host.matches("[a-zA-Z0-9.-]+")) throw new IllegalArgumentException("CHAT_TLS_HOST");
            base = URI.create("https://" + host + ":" + port + "/api/");
            builder.sslContext(tls());
        }
        client = builder.build();
    }

    private static javax.net.ssl.SSLContext tls() {
        String path = System.getenv("CHAT_CERT");
        if (path == null) throw new IllegalArgumentException("CHAT_CERT");
        try (var in = java.nio.file.Files.newInputStream(java.nio.file.Path.of(path))) {
            var factory = java.security.cert.CertificateFactory.getInstance("X.509");
            var cert = (java.security.cert.X509Certificate) factory.generateCertificate(in);
            cert.checkValidity();
            var store = java.security.KeyStore.getInstance("PKCS12");
            store.load(null, null);
            store.setCertificateEntry("chat", cert);
            var trust = javax.net.ssl.TrustManagerFactory.getInstance(
                    javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
            trust.init(store);
            var context = javax.net.ssl.SSLContext.getInstance("TLS");
            context.init(null, trust.getTrustManagers(), null);
            return context;
        } catch (Exception error) {
            throw new IllegalStateException("Invalid CHAT_CERT", error);
        }
    }

    static class Problem extends RuntimeException {
        Problem(String message) { super(message); }
    }

    private JsonNode request(String path, String body, int expected)
            throws IOException, InterruptedException {
        var builder = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(8));
        if (path.equals("me") || path.equals("logout")) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json")
                   .POST(HttpRequest.BodyPublishers.ofString(body));
        }
        var response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString(UTF_8));
        if (response.statusCode() != expected) {
            throw switch (response.statusCode()) {
                case 400 -> new Problem("Dữ liệu tài khoản không hợp lệ.");
                case 409 -> new Problem("Tên đăng nhập đã được dùng.");
                case 401 -> {
                    if (path.equals("login")) yield new Problem("Tên hoặc mật khẩu chưa đúng.");
                    clear();
                    yield new Problem("Phiên đã hết hạn. Hãy đăng nhập lại.");
                }
                default -> new Problem("Máy chủ trả lỗi " + response.statusCode());
            };
        }
        return expected == 204 ? json.nullNode() : json.readTree(response.body());
    }

    private String credentials(String name, String password) throws IOException {
        if (!name.matches("[a-z0-9_]{3,32}"))
            throw new Problem("Tên cần 3–32 ký tự gồm a–z, 0–9 hoặc dấu gạch dưới.");
        if (password.codePointCount(0, password.length()) < 12 || password.getBytes(UTF_8).length > 1024)
            throw new Problem("Mật khẩu cần ít nhất 12 ký tự và tối đa 1024 byte.");
        return json.writeValueAsString(Map.of("username", name, "password", password));
    }

    void register(String name, String password) throws IOException, InterruptedException {
        request("register", credentials(name, password), 201);
    }

    void login(String name, String password) throws IOException, InterruptedException {
        clear();
        var result = request("login", credentials(name, password), 200);
        String value = result.path("token").asText("");
        long until = result.path("expires_at").asLong();
        if (!value.matches("[A-Za-z0-9_-]{43}") || until <= Instant.now().getEpochSecond())
            throw new Problem("Phiên không hợp lệ. Hãy kiểm tra giờ trên máy.");
        token = value;
        expires = until;
    }

    void connect(FriendChannel channel) {
        channel.connect(client, base, token);
    }

    boolean active() {
        if (Instant.now().getEpochSecond() >= expires) clear();
        return token != null;
    }

    record Profile(long id, String username) {}

    Profile me() throws IOException, InterruptedException {
        if (!active()) throw new Problem("Phiên đã hết hạn. Hãy đăng nhập lại.");
        var result = request("me", null, 200);
        if (!result.path("username").isTextual() || !result.path("id").isIntegralNumber())
            throw new Problem("Không đọc được thông tin tài khoản.");
        return new Profile(result.get("id").asLong(), result.get("username").asText());
    }

    void logout() throws IOException, InterruptedException {
        try {
            if (active()) request("logout", "", 204);
        } finally {
            clear();
        }
    }

    private void clear() {
        token = null;
        expires = 0;
    }
}
