package com.nhom03.chat;

import java.util.concurrent.Callable;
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
    private Timeline timer;

    @Override public void start(Stage stage) {
        var brand = new Label("◈    NHÓM 03    /    CHAT");
        brand.getStyleClass().add("brand");
        heading.getStyleClass().add("heading");
        status.setWrapText(true);
        status.setMinHeight(50);
        name.setPromptText("Tên đăng nhập");
        password.setPromptText("Mật khẩu");
        var root = new VBox(18, brand, heading, card, status);
        var scene = new Scene(root, 440, 520);
        scene.getStylesheets().add(getClass().getResource("/chat.css").toExternalForm());
        form(false);
        stage.setScene(scene);
        stage.setTitle("Nhóm 03 · Tài khoản");
        stage.setMinWidth(430);
        stage.setMinHeight(550);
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
        signedIn = false;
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
        signedIn = true;
        heading.setText("Tài khoản của bạn");
        var info = new Label(details);
        info.setWrapText(true);
        info.getStyleClass().add("profile");
        card.getChildren().setAll(info,
                button("Làm mới thông tin", true, () -> run(this::profile, false)),
                button("Đăng xuất", false, () -> run(() -> {
                    api.logout();
                    return "Đã đăng xuất.";
                }, true)));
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
