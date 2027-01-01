# Ngày 5–6 · Giao tin ngoại tuyến và tệp

Xem [kiểm tra độc lập của Cường cho #16](client/docs/issue-16.md) với 12 test Java mỗi chế độ và minh chứng khởi động lại JavaFX.

## Chạy thử

Dùng cùng phiên bản cho server và cả hai client. Theo [hướng dẫn cài đặt](client/README.md) và [cấu hình TLS](DAY4.md). Dùng tài khoản thử, mỗi tài khoản có một thiết bị giữ khóa. Tạo tài khoản, kết bạn, mở khóa riêng, đối chiếu mã đầy đủ qua kênh tin cậy rồi xác nhận ở cả hai phía.

1. Gửi tin tiếng Việt theo hai hướng. A đăng xuất. B vẫn có thể mở Chat E2EE với A vì server đã lưu khóa công khai.
2. B gửi tin và chọn **Gửi tệp** để gửi một tệp nhị phân tối đa 256 KiB. Chờ máy chủ nhận từng yêu cầu. Bản hiển thị trên máy gửi chỉ là bản lưu cục bộ. Nếu server báo lỗi hoặc mất kết nối trước khi báo nhận, cần kiểm tra lại và gửi lại khi cần.
3. A đăng nhập, vào Bạn bè và mở đúng kho khóa. Client tự lấy tin đang chờ. Chọn **Lưu tệp** và tên mới để xuất bản rõ do người dùng chọn. So sánh SHA-256 của tệp gốc và bản tải bằng Get-FileHash.
4. Khởi động lại client, mở khóa, kiểm tra lịch sử và xác nhận không hiện lặp. Thử mất kết nối trước ACK rồi kết nối lại. Thử tệp quá cỡ và sai mật khẩu kho khóa.

![Hai cửa sổ JavaFX trên cùng một máy](client/docs/day5.png)

## Giao thức và dữ liệu

- Lần publish đầu gắn khóa công khai với tài khoản trong directory. Cần giữ vault gốc. Chưa hỗ trợ thay khóa hoặc phục hồi khi mất vault. Dữ liệu tài khoản cũ được giữ khi khởi động lại SQLite.
- chat vận chuyển box HPKE chứa JSON của Archive.Content. Tin tối đa 1024 byte UTF-8. Tên tệp và nội dung nằm trong bản mã. Giới hạn WebSocket 710000 byte tính cả Base64. Chỉ triển khai một tiến trình Flask đa luồng.
- pending giữ bản mã cùng hai tài khoản, khóa công khai và ID SHA-256 của chuỗi box. Giới hạn 256 mục hoặc 16 MiB Base64 mỗi người nhận. Khi bỏ kết bạn, xóa các tin đang chờ giữa hai bên.
- Client xác thực, giải mã và lưu thành công trước khi gửi ack kèm id. Server chỉ xóa đúng bản ghi của tài khoản và khóa đích. Khi ngắt trước ack, server thử lại sau khi kết nối và mở khóa. ID đã có trong lịch sử giúp tránh hiển thị hai lần. ACK xác nhận lưu trên thiết bị, không phải xác nhận đọc.
- Lịch sử và khóa bạn đã xác minh nằm trong ~/.nhom03/<username>.history, mã hóa AES-GCM. Giữ riêng thư mục dữ liệu theo môi trường. Mở hội thoại đọc toàn bộ lịch sử cục bộ, phù hợp dữ liệu demo nhỏ.

## Nghiệm thu

Kiểm tra Python bằng python -m unittest discover -s tests -v. Kiểm tra Java bằng python client/check_api.py và python client/check_api.py --tls với biến môi trường theo DAY4.md. Mốc tích hợp có 4 bài Python và cùng 9 bài Java mỗi chế độ. Kiểm tra số skipped bằng 0.

### Kiểm thử qua Tailscale ngày 01/01/2027 (#19)

Bản 46942cc, máy chính chạy Flask bằng Python 3.13.11 với SQLite tạm. Laptop phụ chạy hai client Java 21.0.12.1 trong Nhom03Test.exe, gọi trực tiếp ba bài trong [FriendsTest](client/src/test/java/com/nhom03/chat/FriendsTest.java). Kết nối HTTPS/WSS dùng chứng chỉ có SAN khớp IP Tailscale của máy chính. Gói thử không thuộc bản phát hành.

| Bài kiểm thử | Kết quả trên laptop |
| --- | --- |
| twoClients | Đạt. Kết bạn, theo dõi trạng thái và hủy kết bạn. |
| encryptedChat | Đạt. Gửi và giải mã tin hai chiều. |
| offlineFileAndRetry | Đạt. Đối chiếu từng byte tệp 256 KiB, kết nối lại khi mất ACK và đọc lịch sử. |

Nhật ký máy chủ lúc 12 giờ 12 ghi nhận 6 lượt đăng ký, 6 lượt đăng nhập và 9 kết nối WebSocket từ laptop. Để thử lại, cấu hình TLS theo DAY4.md, chạy server trên máy chính và chạy FriendsTest trên máy phụ với test.port trùng cổng server, CHAT_TLS_HOST trùng SAN và CHAT_CERT trỏ đến chứng chỉ công khai.

### Demo JavaFX trên LAN ngày 01/01/2027 (#19)

Lúc 12 giờ 16, máy chính chạy Flask và một client JavaFX với tài khoản `may_chinh`. Laptop phụ chạy một client JavaFX với tài khoản `laptop_phu`. Bản 919bc0e giữ nguyên mã ứng dụng của 46942cc. Hai máy dùng Java 21.0.12.1 và JavaFX 21.0.8.

Các client đăng ký, đăng nhập, kết bạn và mở khóa. Bộ thử tự động đối chiếu mã xác minh của hai bên trước khi xác nhận trên giao diện. Máy chính gửi câu hỏi, laptop trả lời rồi máy chính xác nhận đã nhận. Cả hai lịch sử hiển thị đủ ba tin tiếng Việt theo đúng thứ tự.

Nhật ký Flask ghi nhận hai kết nối WebSocket từ hai địa chỉ LAN riêng biệt. Tin nhắn đi qua WSS trên LAN. RustDesk dùng để điều khiển laptop. Bộ thử dùng Tailscale để đồng bộ các bước, đối chiếu mã và thu ảnh cửa sổ JavaFX. Các ảnh dưới đây chỉ minh chứng chat văn bản. Bài thử tệp và mất ACK được ghi riêng ở trên.

| Máy chính | Laptop phụ |
| --- | --- |
| ![Máy chính gửi và nhận phản hồi](client/docs/lan-main.png) | ![Laptop nhận tin và trả lời](client/docs/lan-laptop.png) |
