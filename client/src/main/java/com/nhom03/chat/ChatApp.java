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
    private final Map<String,List<com.fasterxml.jackson.databind.JsonNode>> deferred = new HashMap<>();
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
        deferred.clear();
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
        for (var entry : next.entrySet()) {
            try {
                if (identity.archive.matches(entry.getKey(), entry.getValue()))
                    identity.verify(entry.getKey(), entry.getValue());
            } catch (Exception e) {
                message("Không đọc được khóa đã xác minh. Hãy đối chiếu lại.", true);
            }
        }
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
                        try {
                            identity.archive.pin(peer, key);
                        } catch (Exception failure) {
                            message("Không thể lưu xác minh.", true);
                            return;
                        }
                        identity.verify(peer, key);
                        var waiting = deferred.remove(peer);
                        if (waiting != null) waiting.forEach(this::incoming);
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
        try {
            area.clear();
            for (var entry : identity.archive.entries(peer))
                area.appendText((entry.mine() ? "Tôi" : peer) + " › " + entry.content().display() + "\n");
        } catch (Exception e) {
            message("Lịch sử bị lỗi hoặc không mở được.", true);
            card.getChildren().setAll(back);
            return;
        }
        var input = new TextField();
        input.setPromptText("Tin nhắn · tối đa 1024 byte UTF-8");
        var send = button("Gửi tin", true, () -> {
            if (sendContent(peer, key, Archive.Content.text(input.getText()))) input.clear();
        });
        var attach = button("Gửi tệp", false, () -> {
            var chooser = new javafx.stage.FileChooser();
            var file = chooser.showOpenDialog(card.getScene().getWindow());
            if (file == null || !peer.equals(currentPeer)) return;
            try (var stream = java.nio.file.Files.newInputStream(file.toPath())) {
                byte[] bytes = stream.readNBytes(Archive.MAX_FILE + 1);
                if (bytes.length > Archive.MAX_FILE) {
                    message("Tệp vượt giới hạn 256 KiB.", true);
                    return;
                }
                sendContent(peer, key, new Archive.Content(null, file.getName(), bytes));
            } catch (Exception e) { message("Không đọc được tệp.", true); }
        });
        var download = button("Lưu tệp", false, () -> saveAttachment(peer));
        card.getChildren().setAll(new Label("E2EE  ·  Đã xác minh  ·  " + username), area, input,
                new javafx.scene.layout.HBox(8, send, attach, download), back);
        message("Tệp tối đa 256 KiB. Có thể gửi khi bạn bè ngoại tuyến.", false);
    }

    private void saveAttachment(String peer) {
        try {
            var files = identity.archive.entries(peer).stream()
                    .filter(entry -> entry.content().data() != null).toList();
            if (files.isEmpty()) {
                message("Chưa có tệp trong cuộc trò chuyện.", false);
                return;
            }
            var dialog = new ChoiceDialog<>(files.getLast(), files);
            dialog.setTitle("Lưu tệp");
            dialog.setHeaderText("Chọn tệp để lưu trên máy");
            var selected = dialog.showAndWait();
            if (selected.isEmpty() || !peer.equals(currentPeer)) return;
            var content = selected.get().content();
            var chooser = new javafx.stage.FileChooser();
            chooser.setInitialFileName(content.filename());
            var file = chooser.showSaveDialog(card.getScene().getWindow());
            if (file == null || !peer.equals(currentPeer)) return;
            java.nio.file.Files.write(file.toPath(), content.data(), java.nio.file.StandardOpenOption.CREATE_NEW);
            message("Đã lưu tệp.", false);
        } catch (Exception e) { message("Không lưu được. Hãy chọn tên tệp mới.", true); }
    }

    private boolean sendContent(String peer, String key, Archive.Content content) {
        try {
            String box = identity.seal(peer, key, content.encode());
            identity.archive.save(peer, Archive.id(box), true, content);
            channel.send(Map.of("type", "chat", "to", peer, "key", key, "box", box));
            transcript(peer).appendText("Tôi › " + content.display() + "\n");
            message("Đã lưu trên máy, đang gửi…", false);
            return true;
        } catch (Exception e) {
            message("Không gửi được. Kiểm tra khóa, dung lượng và dữ liệu.", true);
            return false;
        }
    }

    private void incoming(com.fasterxml.jackson.databind.JsonNode event) {
        String peer = event.path("from").asText();
        String key = event.path("key").asText();
        if (identity == null || !key.equals(keys.get(peer))) return;
        if (!identity.trusted(peer, key)) {
            deferred.computeIfAbsent(peer, ignored -> new ArrayList<>()).add(event);
            message("Có tin chờ. Hãy đối chiếu mã với " + peer + ".", false);
            return;
        }
        try {
            String box = event.path("box").asText();
            String id = Archive.id(box);
            if (!id.equals(event.path("id").asText())) throw new IllegalArgumentException();
            if (!identity.archive.contains(peer, id)) {
                var content = Archive.Content.decode(identity.open(peer, key, box));
                identity.archive.save(peer, id, false, content);
                transcript(peer).appendText(peer + " › " + content.display() + "\n");
                message("Đã nhận tin mã hóa từ " + peer + ".", false);
            }
            channel.send(Map.of("type", "ack", "id", id));
        } catch (Exception e) {
            message("Không xác thực hoặc lưu được tin. Chưa xác nhận với máy chủ.", true);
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
