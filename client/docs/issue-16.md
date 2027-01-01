# Kiểm tra tệp và lịch sử mã hóa · Issue #16

Lê Ngọc Kiên Cường · 2380600252 · 01/01/2027

Mã ứng dụng ở `435f87a` (PR #20), bổ sung ba ca JUnit trong `694d70e`. Máy Windows chạy JDK 21.0.13.1, Maven 3.9.11 và Python 3.13.15. Flask đa luồng, SQLite và kho khóa thử tạm trên cùng máy.

## Kết quả

| Phép thử | Kết quả quan sát |
|---|---|
| Python | 4/4 đạt |
| Java với Flask qua HTTP/WS | 12/12 đạt, 0 bỏ qua |
| Cùng bộ Java qua HTTPS/WSS | 12/12 đạt, 0 bỏ qua |
| Tệp 262.144 byte | Nhận đúng từng byte. Tên tệp tiếng Việt và chiều nhận được giữ khi mở lại. |
| Tệp 262.145 byte | Client từ chối khi giải mã JSON và khi lưu trực tiếp. Không tạo mục lịch sử. |
| Sai mật khẩu rồi nhập đúng | Kho khóa giữ nguyên từng byte. Mở lại đúng danh tính và khóa liên lạc đã xác minh. |
| Sao chép bản ghi sang kho khóa khác cùng tên tài khoản và mật khẩu | Client từ chối đọc và không xác nhận bản ghi hợp lệ. |
| Mất kết nối trước ACK | FriendsTest.offlineFileAndRetry nhận lại cùng ID, lịch sử có đúng một tệp và không giao lại trong khoảng chờ sau ACK. |

## Kiểm tra JavaFX qua HTTPS/WSS

Một client thử dùng API Java để gửi một tin và một tệp đến cửa sổ JavaFX. Sau khi nhận, đóng hẳn tiến trình Java, mở tiến trình mới với cùng thư mục khóa, đăng nhập lại và thử sai mật khẩu kho khóa. Sau khi nhập đúng, cửa sổ hiển thị đúng hai dòng ban đầu, mỗi dòng một lần.

| Lúc nhận | Sai mật khẩu sau khi mở lại | Mở đúng kho khóa |
|---|---|---|
| ![Nhận tệp](issue16-received.png) | ![Sai mật khẩu](issue16-wrong.png) | ![Lịch sử sau khi khởi động lại](issue16-restart.png) |

Dữ liệu mẫu gồm các byte 0–255 lặp 1.024 lần. Sau lần mở lại, công cụ thử đọc tệp từ Archive và so sánh với bản gốc. Hai bản khớp từng byte, SHA-256 là `2312394bd99545d9de131c24efb781e765ac1aec243f2ed9347597a793a415e9`.

Phạm vi lần thử này không bao gồm hộp thoại chọn và lưu tệp của Windows hoặc hai máy vật lý. Cảnh báo JavaFX khi công cụ thử nạp thư viện qua classpath không ngăn hai lần mở cửa sổ. Xem [kịch bản demo thủ công và minh chứng LAN của nhóm](../../DAY5.md).

## Chạy lại

Cài môi trường theo [README client](../README.md). Từ gốc repo, chạy hai lệnh đầu. Để chạy lệnh thứ ba, đặt CHAT_TEST_CERT và CHAT_TEST_KEY theo [hướng dẫn TLS](../../DAY4.md) với chứng chỉ có SAN 127.0.0.1.

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
.\.venv\Scripts\python.exe client/check_api.py
.\.venv\Scripts\python.exe client/check_api.py --tls
```

Các lệnh trên chạy bộ tự động. Để kiểm tra giao diện riêng, theo DAY5.md, gửi một tin và một tệp rồi đóng hẳn client nhận. Mở lại với cùng tài khoản và thư mục khóa. Thử mật khẩu kho khóa sai rồi đúng, đếm số dòng và lưu tệp ra tên khác để đối chiếu với bản gốc.
