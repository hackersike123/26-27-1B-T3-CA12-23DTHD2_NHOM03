# Server ngày 1

Server lưu mật khẩu bằng PBKDF2-HMAC-SHA-256 với salt riêng và 600.000 vòng lặp.

### Chạy server ngày 1

Yêu cầu Python 3.11 trở lên. Từ thư mục gốc của repo, chạy trong PowerShell:

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m flask --app server.app:create_app run --host 127.0.0.1
```

Server phát triển lắng nghe tại `http://127.0.0.1:5000` và tạo SQLite trong thư mục `instance/`. Ngày 1 dùng HTTP trên loopback để phát triển cục bộ.

| Phương thức | Đường dẫn | Dữ liệu |
| --- | --- | --- |
| GET | `/api/health` | Kiểm tra server và kết nối SQLite |
| POST | `/api/register` | JSON gồm `username` và `password` |
| POST | `/api/login` | JSON gồm `username` và `password`, trả token và thời điểm hết hạn |
| GET | `/api/me` | Header `Authorization: Bearer <token>` |
| POST | `/api/logout` | Header `Authorization: Bearer <token>` để thu hồi phiên |

Tên đăng nhập gồm 3–32 chữ cái ASCII viết thường, chữ số hoặc dấu gạch dưới. Mật khẩu cần ít nhất 12 ký tự và tối đa 1024 byte UTF-8.

### Chạy kiểm thử ngày 1

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
```

## WebSocket ngày 3

Chạy Flask đa luồng trong một tiến trình. Client kết nối ws://127.0.0.1:5000/api/ws với header Authorization: Bearer <token>. Phiên thiếu, hết hạn hoặc bị thu hồi sẽ bị đóng với mã 1008. Giới hạn mỗi lệnh 2048 byte.

- Gửi JSON {"type":"add","to":"bob"} để mời hoặc chấp nhận. Hai lời mời ngược chiều tạo quan hệ bạn bè trong SQLite. remove xóa cả hai chiều. ping gửi tín hiệu cố định cho bạn đang online.
- Server trả {"type":"ok"} hoặc {"type":"error","code":"invalid"}. Các mã khác gồm unknown, offline, busy và forbidden. Người nhận thấy {"type":"ping","from":"alice"}. Phản hồi ok cho biết server đã xử lý yêu cầu, chưa xác nhận thiết bị nhận.
- Server gửi {"type":"contacts","contacts":[{"name":"bob","state":"friends","online":true}]} lúc kết nối và khi danh sách thay đổi. Các trạng thái chờ là sent và received. Chỉ bạn bè thấy trạng thái online. Mỗi kết nối kiểm tra thay đổi khoảng 0,5 giây một lần. Trạng thái trực tuyến tồn tại trong bộ nhớ khi có ít nhất một WebSocket hoạt động.

## Ngày 4

WebSocket bổ sung publish và chat. Khóa công khai tồn tại theo kết nối, chỉ chuyển bản mã giữa bạn bè có khóa đích phù hợp. Không cần đổi schema. Xem [giao thức, lệnh chạy TLS và kiểm thử](../DAY4.md).
