# Ngày 4 · Chat văn bản giữa hai bạn đang trực tuyến

Cường phụ trách #9 chuyển bản mã, #10 TLS, #11 khóa và #12 giao diện, tích hợp. Đã kiểm tra trên **một máy** với hai cửa sổ JavaFX, hai tài khoản thử và một Flask đa luồng. Chờ minh chứng hai máy vật lý.

## Thử ngay trên cùng máy

Theo [hướng dẫn client](client/README.md) để chạy server và mở hai cửa sổ JavaFX trong hai terminal. Mặc định ứng dụng dùng HTTP/WS trên 127.0.0.1. Chỉ dùng tài khoản thử. Muốn thử TLS ngay trên cùng máy, làm theo phần dưới với IP 127.0.0.1.

1. Đăng ký và đăng nhập hai tên khác nhau. Trong **Bạn bè**, bên A gửi lời mời và bên B chấp nhận.
2. Cả hai chọn **Mở khóa chat E2EE**. Lần đầu đặt mật khẩu riêng dài ít nhất 12 ký tự, khác mật khẩu đăng nhập. Các lần sau nhập lại mật khẩu này. Không gửi mật khẩu mở khóa cho server.
3. Nhấn **Chat E2EE**. So sánh đủ tám nhóm ký tự trực tiếp hoặc qua cuộc gọi đã biết người bên kia. Nếu khác, dừng và kiểm tra thiết bị. Khi giống nhau, cả hai bấm **Mã trùng khớp** rồi mới gửi. Tin đến trước khi xác minh sẽ bị bỏ qua.
4. Gửi tin theo cả hai hướng. Mỗi tin tối đa 1024 byte UTF-8. Dòng của người gửi là bản hiển thị cục bộ. Phản hồi ok chỉ xác nhận server đã xử lý yêu cầu.
5. Khi mất kết nối, vào Bạn bè → Kết nối lại. Mở một thiết bị cho mỗi tài khoản. Đối chiếu lại khi đổi khóa hoặc kết nối lại.

## HTTPS và WSS cho buổi thử LAN

Dùng mạng riêng và tài khoản thử. Không công khai Flask phát triển ra Internet. Máy chủ cần OpenSSL và môi trường Python theo [server](server/README.md). Chạy PowerShell từ thư mục gốc. Thay IP ví dụ bằng địa chỉ LAN thật của server. Dùng thư mục mới cho từng lần cấp chứng chỉ.

```powershell
$ip = "192.168.1.20"
$dir = Join-Path $env:TEMP ("nhom03-" + [guid]::NewGuid())
New-Item -ItemType Directory $dir
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -days 7 -keyout "$dir/server.key" -out "$dir/server.crt" -subj "/CN=nhom03" -addext "subjectAltName=IP:$ip,IP:127.0.0.1" -addext "basicConstraints=critical,CA:FALSE"
Get-FileHash "$dir/server.crt" -Algorithm SHA256
.\.venv\Scripts\python.exe -m flask --app server.app:create_app run --host $ip --port 5000 --with-threads --cert "$dir/server.crt" --key "$dir/server.key"
```

Chỉ chuyển **server.crt** đến mỗi client. Giữ server.key trên máy chủ, giới hạn quyền đọc và dọn sau buổi thử. Đối chiếu SHA-256 của tệp chứng chỉ qua kênh độc lập trước khi chạy. Nếu tường lửa chặn, chỉ cho phép cổng 5000 từ máy thử trong mạng riêng.

Trên cả hai máy, mở PowerShell từ thư mục gốc, sửa IP và đường dẫn phù hợp.

```powershell
$env:CHAT_TLS_HOST = "192.168.1.20"
$env:CHAT_CERT = (Resolve-Path .\server.crt).Path
Get-FileHash $env:CHAT_CERT -Algorithm SHA256
mvn -f client/pom.xml clean compile javafx:run
```

Nếu chứng chỉ hết hạn hoặc IP khác SAN, cấp lại và đối chiếu lại. Không tắt xác minh TLS. Muốn về chế độ cục bộ, mở terminal mới không đặt hai biến trên.

## Kiểm thử bằng DB tạm

Từ thư mục gốc với Maven trên PATH, chạy các lệnh sau. Hai biến CHAT_TEST chỉ cần trên máy chạy bộ kiểm thử TLS, trong terminal đã tạo chứng chỉ có SAN 127.0.0.1.

```powershell
.\.venv\Scripts\python.exe -m unittest discover -s tests -v
.\.venv\Scripts\python.exe client/check_api.py
$env:CHAT_TEST_CERT = "$dir/server.crt"
$env:CHAT_TEST_KEY = "$dir/server.key"
.\.venv\Scripts\python.exe client/check_api.py --tls
```

Đã đạt 4 test Python và cùng 7 test Java ở mỗi chế độ, không bỏ qua test nào. Có kiểm tra người lạ bị từ chối, hai chiều qua Flask, khóa lưu lại, sai mật khẩu mở khóa, sửa bản mã và phát lại trong phiên. Thử riêng chứng chỉ sai SAN bị từ chối. Hai ảnh dưới là bản chụp ứng dụng chạy trên một máy qua TLS, không phải hai máy LAN.

![So sánh mã](client/docs/day4-verify.png)
![Cửa sổ thứ nhất](client/docs/day4-cuong.png)
![Cửa sổ thứ hai](client/docs/day4-tuan.png)

## Giao thức và giới hạn

- Mỗi kết nối gửi `publish` với trường `key` là khóa công khai X25519 Base64. Server chỉ giữ khóa trong bộ nhớ, trả danh sách keys cho bạn bè hai chiều. Nhiều khóa khác nhau cùng online sẽ chặn thao tác chat trên giao diện.
- Lệnh `chat` chứa to, key của đích và box Base64. Server xác định from và khóa gửi từ phiên, kiểm tra quan hệ, chỉ chuyển tới socket có khóa đích. Không lưu chat trong SQLite. Server vẫn biết tài khoản, khóa công khai, thời điểm và độ dài.
- [Bouncy Castle HPKE](https://downloads.bouncycastle.org/java/docs/bcprov-jdk18on-javadoc/org/bouncycastle/crypto/hpke/HPKE.html) chế độ Auth, X25519, HKDF-SHA256, AES-256-GCM. Mỗi tin tạo ngữ cảnh mới, info là nhom03/chat/v1, AAD là tên gửi và nhận nối bằng dấu hai chấm. Box gồm 32 byte encapsulation và bản mã có thẻ xác thực. Không có cơ chế ratchet.
- Khóa riêng ở ~/.nhom03/<username>.vault, dùng PBKDF2-HMAC-SHA256 600.000 vòng và AES-GCM. Không có khôi phục mật khẩu. Không gửi hoặc commit vault. Dùng thư mục riêng cho các môi trường server khác nhau.
- Chống phát lại giới hạn 2048 mã encapsulation gần nhất trong bộ nhớ. Chưa có lưu lịch sử mã hóa, gửi tệp hoặc hàng đợi offline. Đây là bản demo chưa qua kiểm định độc lập.

## Minh chứng còn thiếu

Chạy trên hai máy vật lý, chụp hai phía cùng mã xác minh và trao đổi hai chiều, ghi phiên bản, SHA và kết quả. Ẩn dữ liệu riêng, không chụp mật khẩu, token hoặc khóa bí mật. Bổ sung vào PR trước khi xác nhận tiêu chí hai máy.
