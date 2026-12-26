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
