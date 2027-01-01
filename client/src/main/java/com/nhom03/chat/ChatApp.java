package com.nhom03.chat;

import java.util.concurrent.Callable;
import java.util.*;
import java.nio.file.Path;
import javafx.animation.*;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

public final class ChatApp extends Application {
    private final AccountApi api = new AccountApi(Integer.getInteger("chat.port", 5000));
    private final VBox card = new VBox(12);
    private final Label status = new Label();
    private final TextField name = new TextField();
    private final PasswordField password = new PasswordField();
    private final Label heading = new Label();
    private boolean signedIn;
    private Identity identity;
    private String username;
    private final Map<String,String> keys = new HashMap<>();
    private final Map<String,TextArea> conversations = new HashMap<>();
    private String currentPeer;
    private Timeline timer;
    private FriendChannel channel;
    private int connectionId;
    private final VBox friendsPane = new VBox(10);

    @Override public void start(Stage stage) {
        var brand = new Label("◈    NHÓM 03    /    CHAT");
        brand.getStyleClass().add("brand");
        heading.getStyleClass().add("heading");
        status.setWrapText(true);
        status.setMinHeight(50);
        name.setPromptText("Tên đăng nhập");
        password.setPromptText("Mật khẩu");
        var root = new VBox(18, brand, heading, card, status);
        var scene = new Scene(root, 580, 690);
        scene.getStylesheets().add(getClass().getResource("/chat.css").toExternalForm());
        form(false);
        stage.setScene(scene);
        stage.setTitle("Nhóm 03 · Tài khoản");
        stage.setMinWidth(570);
        stage.setMinHeight(710);
        stage.show();
        timer = new Timeline(new KeyFrame(Duration.seconds(1), event -> {
            if (signedIn && !card.isDisabled() && !api.active()) {
                form(false);
                message("Phiên đã hết hạn. Hãy đăng nhập lại.", true);
            }
        }));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
    }

    private Button button(String text, boolean primary, Runnable action) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setDefaultButton(primary);
        button.setOnAction(event -> action.run());
        return button;
    }

    private void form(boolean register) {
        disconnect();
        signedIn = false;
        identity = null;
        conversations.clear();
        friendsPane.getChildren().clear();
        password.clear();
        heading.setText(register ? "Tạo tài khoản" : "Đăng nhập");
        message("", false);
        var submit = button(register ? "Đăng ký" : "Đăng nhập", true, () -> {
            String username = name.getText().strip();
            String secret = password.getText();
            password.clear();
            run(() -> {
                if (register) {
                    api.register(username, secret);
                    return "Đã tạo tài khoản. Hãy đăng nhập.";
                }
                api.login(username, secret);
                this.username = username;
                return profile();
            }, false);
        });
        var toggle = button(register ? "Quay về đăng nhập" : "Tạo tài khoản mới",
                            false, () -> form(!register));
        card.getChildren().setAll(new Label("Tên đăng nhập"), name,
                new Label("Mật khẩu · ít nhất 12 ký tự"), password, submit, toggle);
    }

    private String profile() throws Exception {
        var user = api.me();
        return "Tên đăng nhập    " + user.username() + "\nMã tài khoản       " + user.id();
    }

    private void account(String details) {
        if (channel == null) connectFriends();
        signedIn = true;
        heading.setText("Tài khoản của bạn");
        var info = new Label(details);
        info.setWrapText(true);
        info.getStyleClass().add("profile");
        card.getChildren().setAll(info,
                button("Bạn bè", false, this::friends),
                button("Làm mới thông tin", true, () -> run(this::profile, false)),
                button("Đăng xuất", false, () -> run(() -> {
                    api.logout();
                    return "Đã đăng xuất.";
                }, true)));
    }

    private void disconnect() {
        if (channel != null) channel.close();
        channel = null;
        resetKeys();
    }

    @Override public void stop() {
        timer.stop();
        disconnect();
    }

    private void friends() {
        currentPeer = null;
        heading.setText("Bạn bè");
        card.getChildren().setAll(friendsPane);
        message("", false);
    }

    private void connectFriends() {
        disconnect();
        var input = new TextField();
        input.setPromptText("Tên người muốn kết bạn");
        var list = new VBox(8);
        var scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefHeight(190);
        var add = button("Gửi lời mời", true, () -> {
            String peer = input.getText().strip();
            if (!peer.matches("[a-z0-9_]{3,32}")) {
                message("Tên đăng nhập không hợp lệ.", true);
                return;
            }
            channel.send("add", peer);
        });
        add.setDisable(true);
        friendsPane.getChildren().setAll(new javafx.scene.layout.HBox(8, input, add), scroll,
                button("Kết nối lại", false, this::connectFriends),
                button("Về tài khoản", false, () -> run(this::profile, false)));
        if (identity == null) {
            var unlock = button("Mở khóa chat E2EE", false, this::unlock);
            friendsPane.getChildren().add(1, unlock);
        }
        message("Đang kết nối danh sách bạn bè…", false);
        int generation = ++connectionId;
        channel = new FriendChannel(event -> javafx.application.Platform.runLater(() -> {
            if (channel == null || generation != connectionId) return;
            switch (event.path("type").asText()) {
                case "contacts" -> {
                    if (add.isDisabled() && friendsPane.getParent() != null) message("Đã kết nối.", false);
                    if (add.isDisabled() && identity != null)
                        channel.send(Map.of("type", "publish", "key", identity.publicKey()));
                    add.setDisable(false);
                    updateKeys(event.path("contacts"));
                    list.getChildren().clear();
                    for (var contact : event.path("contacts")) {
                        String peer = contact.path("name").asText();
                        String state = contact.path("state").asText();
                        boolean online = contact.path("online").asBoolean();
                        String detail = switch (state) {
                            case "sent" -> "Đã gửi lời mời";
                            case "received" -> "Mời bạn kết bạn";
                            default -> online ? "Trực tuyến" : "Ngoại tuyến";
                        };
                        if (identity != null && online && state.equals("friends") && !keys.containsKey(peer))
                            detail = contact.path("keys").size() > 1
                                    ? "Có nhiều khóa, chỉ mở một thiết bị"
                                    : "Chờ bạn mở khóa E2EE";
                        var actions = new javafx.scene.layout.HBox(6);
                        if (state.equals("received"))
                            actions.getChildren().add(button("Chấp nhận", false, () -> channel.send("add", peer)));
                        if (online)
                            actions.getChildren().add(button("Gửi tín hiệu", false, () -> channel.send("ping", peer)));
                        if (identity != null && keys.containsKey(peer))
                            actions.getChildren().add(button("Chat E2EE", false, () -> chat(peer)));
                        actions.getChildren().add(button("Xóa", false, () -> channel.send("remove", peer)));
                        list.getChildren().add(new VBox(4, new Label(peer + " · " + detail), actions));
                    }
                    if (list.getChildren().isEmpty()) list.getChildren().add(new Label("Chưa có bạn bè."));
                }
                case "chat" -> incoming(event);
                case "ping" -> message("Nhận tín hiệu từ " + event.path("from").asText(), false);
                case "ok" -> message("Máy chủ đã nhận yêu cầu.", false);
                case "offline" -> {
                    resetKeys();
                    add.setDisable(true);
                    list.getChildren().setAll(new Label("Đã mất kết nối."));
                    message("Mất kết nối. Hãy kết nối lại hoặc kiểm tra phiên.", true);
                }
                case "error" -> message(switch (event.path("code").asText()) {
                    case "unknown" -> "Không tìm thấy người dùng.";
                    case "offline" -> "Người nhận đang ngoại tuyến.";
                    case "key_changed", "no_key" -> "Khóa đã thay đổi. Hãy xác minh lại.";
                    case "busy" -> "Hàng đợi đầy. Hãy thử lại.";
                    default -> "Yêu cầu không hợp lệ hoặc chưa kết bạn.";
                }, true);
            }
        }));
        api.connect(channel);
    }

    private void unlock() {
        heading.setText("Khóa riêng của " + username);
        var pass = new PasswordField();
        pass.setPromptText("Mật khẩu riêng · ít nhất 12 ký tự");
        var dir = Path.of(System.getProperty("chat.home",
                System.getProperty("user.home") + "/.nhom03"));
        boolean exists = java.nio.file.Files.exists(dir.resolve(username + ".vault"));
        var hint = new Label(exists ? "Nhập mật khẩu để mở khóa trên thiết bị này."
                : "Tạo mật khẩu riêng cho khóa trên máy này. Không dùng mật khẩu đăng nhập.");
        hint.setWrapText(true);
        var submit = button(exists ? "Mở khóa" : "Tạo khóa", true, () -> {
            char[] phrase = pass.getText().toCharArray();
            pass.clear();
            card.setDisable(true);
            var task = new Task<Identity>() {
                @Override protected Identity call() throws Exception {
                    try { return new Identity(dir, username, phrase); }
                    finally { Arrays.fill(phrase, '\0'); }
                }
            };
            task.setOnSucceeded(e -> {
                card.setDisable(false);
                identity = task.getValue();
                connectFriends();
                friends();
            });
            task.setOnFailed(e -> {
                card.setDisable(false);
                message("Không mở được khóa. Kiểm tra mật khẩu, độ dài và tệp khóa.", true);
            });
            Thread.startVirtualThread(task);
        });
        card.getChildren().setAll(hint, pass, submit, button("Quay lại", false, this::friends));
    }

    private void resetKeys() {
        if (identity != null) keys.keySet().forEach(identity::forget);
        keys.clear();
        if (currentPeer != null) friends();
    }

    private void updateKeys(com.fasterxml.jackson.databind.JsonNode contacts) {
        if (identity == null) return;
        Map<String,String> next = new HashMap<>();
        for (var contact : contacts) {
            var devices = contact.path("keys");
            if (devices.size() == 1 && contact.path("state").asText().equals("friends"))
                next.put(contact.path("name").asText(), devices.get(0).asText());
        }
        for (var peer : keys.keySet()) {
            if (!keys.get(peer).equals(next.get(peer))) {
                identity.forget(peer);
                conversations.remove(peer);
                if (peer.equals(currentPeer)) {
                    friends();
                    message("Thiết bị đã ngắt hoặc đổi khóa. Cần xác minh lại.", true);
                }
            }
        }
        keys.clear();
        keys.putAll(next);
    }

    private TextArea transcript(String peer) {
        return conversations.computeIfAbsent(peer, ignored -> {
            var area = new TextArea();
            area.setEditable(false);
            area.setWrapText(true);
            area.setPrefHeight(200);
            return area;
        });
    }

    private void chat(String peer) {
        String key = keys.get(peer);
        if (key == null) return;
        currentPeer = peer;
        heading.setText("Chat · " + peer);
        message("", false);
        var back = button("Về bạn bè", false, this::friends);
        if (!identity.trusted(peer, key)) {
            var hint = new Label("So sánh toàn bộ mã dưới đây trực tiếp hoặc qua cuộc gọi với "
                    + peer + ". Chỉ xác nhận khi hai bên thấy cùng mã.");
            hint.setWrapText(true);
            try {
                var code = identity.comparison(peer, key);
                var label = new Label(code.substring(0, 35) + "\n" + code.substring(36));
                label.setStyle("-fx-font-family: Consolas; -fx-font-size: 18px;");
                card.getChildren().setAll(hint, label, button("Mã trùng khớp", false, () -> {
                    if (key.equals(keys.get(peer))) {
                        identity.verify(peer, key);
                        chat(peer);
                    }
                }), back);
            } catch (Exception e) {
                friends();
                message("Không thể xác minh khóa.", true);
            }
            return;
        }
        var area = transcript(peer);
        var input = new TextField();
        input.setPromptText("Tin nhắn · tối đa 1024 byte UTF-8");
        var send = button("Gửi tin", true, () -> {
            String text = input.getText();
            try {
                String box = identity.seal(peer, key, text);
                channel.send(Map.of("type", "chat", "to", peer, "key", key, "box", box));
                area.appendText("Tôi › " + text + "\n");
                input.clear();
            } catch (Exception e) {
                message("Không gửi được. Kiểm tra khóa và độ dài tin nhắn.", true);
            }
        });
        card.getChildren().setAll(new Label("E2EE  ·  Đã xác minh  ·  " + username), area, input, send, back);
        message("Chỉ gửi khi cả hai đã xác minh. Chưa có xác nhận đã đọc.", false);
    }

    private void incoming(com.fasterxml.jackson.databind.JsonNode event) {
        String peer = event.path("from").asText();
        String key = event.path("key").asText();
        if (identity == null || !key.equals(keys.get(peer)) || !identity.trusted(peer, key)) {
            message("Đã bỏ qua tin chưa xác minh. Hãy đối chiếu mã với " + peer + ".", true);
            return;
        }
        try {
            String text = identity.open(peer, key, event.path("box").asText());
            transcript(peer).appendText(peer + " › " + text + "\n");
            message("Đã nhận tin mã hóa từ " + peer + ".", false);
        } catch (Exception e) {
            message("Đã từ chối tin trùng hoặc không xác thực được.", true);
        }
    }

    private void message(String text, boolean error) {
        status.setText(text);
        status.setStyle(error ? "-fx-text-fill: #ae2839" : "-fx-text-fill: #00685e");
    }

    private void run(Callable<String> operation, boolean logout) {
        card.setDisable(true);
        message("Đang kết nối…", false);
        var task = new Task<String>() {
            @Override protected String call() throws Exception { return operation.call(); }
        };
        task.setOnSucceeded(event -> {
            card.setDisable(false);
            if (api.active()) {
                account(task.getValue());
                message("Đã kết nối với máy chủ.", false);
            } else {
                form(false);
                message(task.getValue(), false);
            }
        });
        task.setOnFailed(event -> {
            card.setDisable(false);
            if (api.active()) account("Chưa tải được thông tin.");
            else if (signedIn) form(false);
            var cause = task.getException();
            message(logout ? "Đã xóa phiên trên máy. Chưa xác nhận thu hồi trên server."
                    : cause instanceof AccountApi.Problem ? cause.getMessage()
                    : "Không nhận được phản hồi hợp lệ. Hãy kiểm tra máy chủ.", true);
        });
        Thread.startVirtualThread(task);
    }

    public static void main(String[] args) { launch(args); }
}
