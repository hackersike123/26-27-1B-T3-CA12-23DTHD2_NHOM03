# Hệ thống Chat với Mã hóa End-to-End (E2EE)

Đồ án cuối kỳ của Nhóm 03, sử dụng Java và Python để xây dựng ứng dụng nhắn tin mã hóa đầu cuối.

## Mục tiêu

Ứng dụng hướng tới việc giữ nội dung tin nhắn và tệp đính kèm trong phạm vi các thiết bị tham gia cuộc trò chuyện. Client mã hóa dữ liệu trước khi gửi, còn server định tuyến và lưu tạm bản mã khi người nhận ngoại tuyến. Client của người nhận giải mã dữ liệu để hiển thị.

## Phạm vi chức năng dự kiến

| Thành phần | Chức năng |
| --- | --- |
| **Client** | Đăng ký, đăng nhập, quản lý danh sách bạn bè và hiển thị trạng thái trực tuyến. |
| **Client** | Sinh cặp khóa, lưu khóa bí mật trên thiết bị và dùng khóa công khai của người liên lạc để thiết lập phiên chat. |
| **Client** | Gửi và nhận tin nhắn văn bản, tệp đính kèm và lưu lịch sử trò chuyện dưới dạng mã hóa. |
| **Server** | Quản lý tài khoản, xác thực đăng nhập, lưu và phân phối khóa công khai. |
| **Server** | Theo dõi trạng thái kết nối, chuyển tiếp bản mã theo thời gian thực và chuyển các tin đang chờ khi người nhận kết nối lại. |

## Luồng gửi tin nhắn

1. Client lấy khóa công khai của người nhận và xác thực khóa trước khi thiết lập phiên.
2. Client người gửi mã hóa nội dung và tạo dữ liệu xác thực cho bản mã.
3. Server chuyển tiếp bản mã hoặc lưu tạm để gửi khi người nhận trực tuyến.
4. Client người nhận xác thực bản mã và giải mã để hiển thị nội dung.

## Thiết kế bảo mật

Server lưu mật khẩu bằng PBKDF2-HMAC-SHA-256 với salt riêng và 600.000 vòng lặp. Mốc ngày 3 hỗ trợ tài khoản, bạn bè và tín hiệu thử trên cùng máy. Ngày 4 đã thử chat E2EE và TLS với hai client trên cùng máy. Xem [hướng dẫn và minh chứng](DAY4.md). Ngày 5 đã kiểm tra [server và client trên hai máy qua Tailscale](DAY5.md). Đã [demo chat hai chiều trên LAN, mỗi máy một client JavaFX](DAY5.md#demo-javafx-trên-lan-ngày-01012027-19).

Xem [tệp, lịch sử mã hóa, hàng đợi ngoại tuyến và kiểm thử ngày 5–6](DAY5.md).

## Công nghệ và cách chạy

Đọc [hướng dẫn bàn giao](AGENTS.md) trước khi tiếp nhận công việc.

- Ngôn ngữ phát triển: **Java** và **Python**.
- Xem hướng dẫn chạy [server Flask](server/README.md) và [Java Client, kiểm thử và kế hoạch 6 ngày](client/README.md).

## Bảng đóng góp

| MSSV | Họ và tên | Công việc đã thực hiện | Pull Requests (Merge Requests) |
| --- | --- | --- | --- |
| 2380602450 | Nguyen Duy Tuan | Cập nhật bảng đóng góp và quy tắc bỏ qua tệp Git (Issue #1). Xây dựng và kiểm thử API tài khoản ngày 1 (Issue #3). Bạn bè, trạng thái và WebSocket ngày 3 (Issue #7). Tích hợp ngoại tuyến, tệp và lịch sử mã hóa (#14, #15). Kiểm thử qua Tailscale và demo JavaFX trên LAN (#19). | [#2](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/2), [#4](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/4), [#8](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/8), [#20](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/20) |
| 2380600252 | Lê Ngọc Kiên Cường | Java Client ngày 2, tích hợp API tài khoản, quản lý phiên và kiểm thử (Issue #5). Ngày 4 tích hợp chat E2EE, chuyển bản mã, TLS và thử hai client trên cùng máy (#9–#12). Ngày 5 kiểm tra tệp, sai khóa và lịch sử sau khi mở lại (#16). | [#6](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/6), [#13](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/13), [#21](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/21) |
