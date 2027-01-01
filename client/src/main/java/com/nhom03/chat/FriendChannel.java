package com.nhom03.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;

final class FriendChannel implements WebSocket.Listener, AutoCloseable {
    private final Consumer<JsonNode> receive;
    private final ObjectMapper json = new ObjectMapper();
    private final StringBuilder buffer = new StringBuilder();
    private volatile WebSocket socket;
    private volatile boolean closed;
    private java.util.concurrent.CompletableFuture<?> writes =
            java.util.concurrent.CompletableFuture.completedFuture(null);

    FriendChannel(Consumer<JsonNode> receive) {
        this.receive = receive;
    }

    void connect(HttpClient client, URI base, String token) {
        String scheme = base.getScheme().equals("https") ? "wss://" : "ws://";
        client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + token)
                .buildAsync(URI.create(scheme + base.getAuthority() + "/api/ws"), this)
                .exceptionally(error -> { disconnected(); return null; });
    }

    @Override public void onOpen(WebSocket ws) {
        socket = ws;
        if (closed) ws.abort();
        else ws.request(1);
    }

    @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
        buffer.append(data);
        if (last) {
            try {
                receive.accept(json.readTree(buffer.toString()));
            } catch (java.io.IOException error) {
                ws.abort();
                disconnected();
            } finally {
                buffer.setLength(0);
            }
        }
        ws.request(1);
        return null;
    }

    void send(String type, String to) {
        send(Map.of("type", type, "to", to));
    }

    synchronized void send(Map<String,String> command) {
        if (socket == null || socket.isOutputClosed()) {
            disconnected();
            return;
        }
        String payload = json.valueToTree(command).toString();
        writes = writes.thenCompose(ignored -> socket.sendText(payload, true))
                .exceptionally(error -> { disconnected(); return null; });
    }

    private void disconnected() {
        if (!closed) receive.accept(json.createObjectNode().put("type", "offline"));
    }

    @Override public void onError(WebSocket ws, Throwable error) { disconnected(); }

    @Override public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
        disconnected();
        return null;
    }

    @Override public void close() {
        closed = true;
        if (socket != null) socket.abort();
    }
}
