# Java Client · Ngày 5

Ứng dụng JavaFX dùng API Flask của ngày 1 trên cùng máy. Chỉ dùng tài khoản thử nghiệm vì server phát triển dùng HTTP cục bộ. Xem [chat E2EE, TLS và kiểm thử ngày 4](../DAY4.md).

## Chạy trên Windows

Cài JDK 21, Maven 3.9 và Python 3.11 trở lên. Đặt JAVA_HOME trỏ đến JDK và kiểm tra bằng `mvn -v`. Maven tải thư viện trong lần chạy đầu tiên.

Mở PowerShell tại thư mục gốc của repo và chạy server.

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m flask --app server.app:create_app run --host 127.0.0.1 --port 5000
```

Mở PowerShell thứ hai tại thư mục gốc.

```powershell
cd client
mvn clean compile javafx:run
```

Chọn **Tạo tài khoản mới**, nhập tên gồm 3–32 ký tự a–z, 0–9 hoặc dấu gạch dưới. Mật khẩu từ 12 ký tự đến 1024 byte UTF-8. Sau khi đăng ký, nhập lại mật khẩu để đăng nhập.

![Đăng nhập](docs/login.png)
![Thông tin tài khoản thử](docs/account.png)

## Cách hoạt động

- ChatApp chạy yêu cầu mạng trên luồng nền và khóa các nút trong lúc chờ.
- AccountApi gửi JSON đến /api/register và /api/login. Token chỉ nằm trong bộ nhớ. Client gửi Bearer token khi gọi /api/me và /api/logout.
- Khi đến expires_at hoặc server trả 401 cho phiên, client yêu cầu đăng nhập lại. Nếu đăng xuất khi mất mạng, client xóa token và cảnh báo vì phiên phía server có thể còn hiệu lực. Đóng cửa sổ không thu hồi phiên trên server.

## Kiểm thử

Từ thư mục gốc, chạy lệnh sau với Maven trên PATH.

```powershell
.\.venv\Scripts\python.exe client/check_api.py
```

Script tạo Flask và SQLite tạm ở cổng trống, chạy JUnit rồi dọn dữ liệu. Bộ 12 bài kiểm tra gồm tài khoản, WebSocket, E2EE, tệp ngoại tuyến và lịch sử. Xem [kết quả và ảnh kiểm thử #16](docs/issue-16.md). Chạy riêng `mvn test` trong client sẽ bỏ qua bài cần Flask.

Kiểm tra giao diện bằng cách đăng nhập rồi nhấn **Làm mới thông tin**. Đăng xuất phải đưa người dùng về màn hình đăng nhập. Để thử hết phiên, chạy server thử với SESSION_TTL_SECONDS ngắn và đợi quá thời hạn.

## Thử hai client ngày 3

Chạy một Flask và hai cửa sổ JavaFX theo lệnh trên. Đăng nhập bằng hai tài khoản thử khác nhau, mở **Bạn bè** ở cả hai. A nhập tên B và chọn **Gửi lời mời**. B chọn **Chấp nhận**. Cả hai thấy **Trực tuyến**. Chọn **Gửi tín hiệu** ở A và kiểm tra B hiện đúng tên A. A về tài khoản rồi đăng xuất, B phải thấy A ngoại tuyến. **Xóa** dùng để hủy lời mời, từ chối hoặc xóa bạn. Khi mất mạng, dùng **Kết nối lại**. Nếu phiên hết hạn hãy đăng nhập lại.

## Kế hoạch đề xuất cho sáu ngày

| Ngày | Công việc | Kết quả cần kiểm tra |
|---|---|---|
| 1 | Tuấn xây dựng API tài khoản và phiên · PR #4 | Bộ kiểm thử Flask đạt |
| 2 | Cường tích hợp JavaFX với Flask · Issue #5 | Đăng ký, đăng nhập, xem tài khoản, thu hồi phiên |
| 3 | Thống nhất giao thức, danh sách bạn bè, trạng thái và WebSocket | Hai client hiển thị trạng thái và trao đổi dữ liệu thử |
| 4 | Quản lý và xác thực khóa, tích hợp thư viện E2EE, chuyển tiếp bản mã | Hai máy đọc được tin, từ chối bản mã bị sửa |
| 5 | Gửi tệp, lịch sử mã hóa và tin nhắn ngoại tuyến | Nhận lại đúng nội dung khi kết nối lại |
| 6 | Kiểm thử hai máy, sửa lỗi, hoàn thiện tài liệu và demo | Chạy lại từ bản clone sạch và đối chiếu PR từng thành viên |

![Hai client kết bạn và gửi tín hiệu](docs/friends.png)
