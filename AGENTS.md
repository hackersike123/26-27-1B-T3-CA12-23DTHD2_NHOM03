# Nhóm 03 · IV.4 · Hướng dẫn tiếp nhận dự án

## Trước khi làm

1. Đọc README.md, server/README.md, client/README.md và Issue đang phụ trách. Chạy `git status -sb`, `git remote -v`, `git fetch origin`, `git log -5 --oneline origin/main`. Kiểm tra PR đã merge trên GitHub. Tài liệu này mô tả đến ngày 5, trạng thái hiện tại phải đối chiếu với mã nguồn và kiểm thử.
2. Dùng repo hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03. Nếu thư mục có sửa đổi dở, giữ nguyên và tạo worktree riêng. Tránh lấy bản thử nghiệm cũ trong Codex có các route REST /api/contacts, /api/presence, /api/keys. PR #6 là JavaFX, giao thức bạn bè ngày 3 dùng WebSocket.
3. Tạo Issue trước khi code, đúng một người phụ trách, label và milestone theo ngày. Xác nhận MSSV, tên và email sinh viên của người đang làm bằng `git var GIT_AUTHOR_IDENT`. Mỗi người tự dùng máy, tài khoản và danh tính của mình. Tạo nhánh từ origin/main theo mẫu feature/<MSSV>-issue-<số>-<tên-ngắn>. Không ghi đè lịch sử hay thay đổi bảo vệ main.
4. Commit theo từng phần bằng feat:, fix:, refactor: hoặc docs:. Kiểm tra diff và loại file build, mật khẩu, khóa, DB, token. Đẩy nhánh cá nhân, mở PR mô tả thay đổi, tác động, kết quả và ảnh chụp chạy thật, liên kết Issue. Cập nhật bảng README với PR thật. Một thành viên khác nhận xét và Approve sau lần push cuối trước khi merge. Hạn nhóm cung cấp là 05/01/2027.

## Hiện trạng và kiểm tra

- Ngày 1, PR #4: Flask, SQLite, PBKDF2-HMAC-SHA-256, token Bearer 24 giờ. Ngày 2, PR #6: JavaFX, AccountApi. Ngày 3, Issue #7: server/friends.py, FriendChannel.java, ChatApp.java và FriendsTest.java.
- Từ gốc repo, dùng Python 3.11+, JDK 21 và Maven 3.9 trên PATH. Xem client/README.md để cài và chạy. Cài lại requirements.txt nếu thiếu flask_sock. Chạy `.venv\Scripts\python.exe -m unittest discover -s tests -v` và `.venv\Scripts\python.exe client/check_api.py`. Mốc ngày 3 có 4 test Python và 4 test Java, 0 skipped. Chạy riêng mvn test sẽ bỏ qua kiểm thử tích hợp.
- Khi lỗi: ghi nhánh, SHA, phiên bản công cụ, lệnh và lỗi đầu tiên. Kiểm tra Flask chạy đa luồng, cổng, token hết hạn, trạng thái cả hai client. Tái hiện trên DB tạm, sửa đúng nguyên nhân và chạy lại cả hai bộ test. Không xóa DB của người dùng. Ghi rõ phần chưa kiểm chứng.
- Mỗi lần bàn giao, cập nhật trạng thái đã test, giới hạn, Issue, PR và việc còn lại ở đây và trong README. Phân biệt bản thử cục bộ, nhánh đã push và mã đã merge.

## Phần tiếp theo theo kế hoạch sáu ngày

Ngày 4 do Cường phụ trách. Ngày 5 và 6 chưa chốt phân công. Nhóm chốt người phụ trách trước khi giao Issue.

- Ngày 4: người phụ trách client chọn thư viện E2EE và quản lý khóa cục bộ, xác minh danh tính liên lạc. Người phụ trách server thống nhất định dạng bản mã, định tuyến giữa bạn bè và cấu hình TLS cho hai máy. Tách từng đầu việc thành Issue riêng. Kiểm tra hai máy trao đổi được tin, sửa bản mã bị từ chối, server không thấy nội dung hay khóa riêng.
- Ngày 5: chia Issue cho chuyển tệp mã hóa, hàng đợi offline có xác nhận và chống giao trùng, lịch sử mã hóa trên máy. Thử tệp nhị phân, khởi động lại và mất mạng giữa chừng.
- Ngày 6: phân công kiểm thử từ clone sạch trên hai máy, chụp minh chứng, đối chiếu bảng đóng góp và phiếu thuyết minh với PR thực tế. Chỉ ghi hoàn thành khi có kết quả.
- Giới hạn mốc ngày 3: một tiến trình Flask đa luồng, cùng máy, HTTP/WS loopback và tài khoản thử. Tín hiệu ping chỉ kiểm tra đường truyền. Chưa có chat E2EE, TLS, truyền tệp hay lưu tin nhắn.

## Bàn giao ngày 4

- Lê Ngọc Kiên Cường phụ trách #9, #10, #11 và #12, tích hợp tại feature/2380600252-issue-12-chat. Đã push và mở [PR #13](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/13). Kiểm tra trạng thái PR trên GitHub trước khi lấy mã.
- Đã chạy 4 test Python, 7 test Java HTTP/WS và 7 test Java HTTPS/WSS, 0 skipped. Hai cửa sổ JavaFX trên cùng máy trao đổi được tin. Chứng chỉ sai SAN bị từ chối. Xem DAY4.md để chạy lại.
- Chưa kiểm tra hai máy vật lý. Cần bổ sung ảnh và kết quả thực tế. Chưa có tệp, offline hoặc lịch sử mã hóa. Vẫn dùng một tiến trình Flask đa luồng.

## Bàn giao tích hợp 01/01/2027

- PR #13 đã merge vào main tại 3e6c808. Nhánh tích hợp feature/2380602450-issue-19-integration gồm #14 server và #15 client. Kiểm tra GitHub trước khi kết luận bản đang chạy. Xem DAY5.md để chạy thử và hiểu giao thức hiện tại, đặc biệt ACK, giới hạn tệp và khóa đã lưu.
- Tuấn tích hợp và kiểm thử #14, #15, #19. Cường kiểm tra lại client #16, Hoàng tổng hợp và điều phối review #17, Tiến kiểm thử và hướng dẫn demo #18. Chờ xác nhận tài khoản Minh để phối hợp kiểm tra hai máy. Không ghi nhận hoàn thành thay thành viên khác.
- Kiểm thử trên máy phát triển đạt 4 Python và 9 Java mỗi chế độ, bao gồm tệp 256 KiB và mất kết nối trước ACK. Luồng hai cửa sổ JavaFX cùng máy đạt. Đã chạy 3/3 ca FriendsTest qua Tailscale giữa server máy chính và hai client Java trên laptop phụ tại 46942cc. Xem DAY5.md. #19 đã demo chat tiếng Việt hai chiều qua HTTPS/WSS trên LAN tại 919bc0e, mỗi máy một client JavaFX. Ảnh trong client/docs/lan-main.png và lan-laptop.png. Chỉ ghi nhận chat văn bản trong lần demo LAN. Kiểm thử tệp và mất ACK là lượt riêng qua Tailscale.
- Nếu WSS bị kẹt với tệp lớn, kiểm tra receive_bytes=65536 trong server/app.py và chạy lại FriendsTest.offlineFileAndRetry. Không hạ kiểm tra TLS. Chạy lại toàn bộ sau thay đổi, cập nhật tình trạng review và bàn giao trước 03/01.
- PR tích hợp [#20](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/20). Kiểm tra phê duyệt trên commit mới nhất trước khi gộp.

## Cập nhật #16 · Đọc trước các mốc cũ

- PR #20 đã merge tại 435f87a. Cường đã push nhánh feature/2380600252-issue-16-client-testing và mở [PR #21](https://github.com/hackersike123/26-27-1B-T3-CA12-23DTHD2_NHOM03/pull/21) cho #16. Chờ thành viên khác nhận xét, Approve sau lần push cuối và merge. Kiểm tra GitHub để biết trạng thái hiện tại.
- Python 4/4, Java 12/12 mỗi chế độ HTTP/WS và HTTPS/WSS, 0 bỏ qua. JavaFX trên một máy nhận tệp 256 KiB, khởi động lại JVM, thử sai mật khẩu rồi mở đúng, khớp từng byte và không lặp. Chưa thử hộp thoại tệp Windows hay hai máy trong lượt #16. [Kết quả và ảnh](client/docs/issue-16.md).
- Hoàng phụ trách #17, Tiến phụ trách #18. Dùng số liệu theo đúng phiên bản chạy. Mốc PR #20 có 9 test Java, PR #21 bổ sung 3 test.
