# ProcureVN — E-Procurement B2B Prototype

Nền tảng thu mua B2B kết nối doanh nghiệp mua hàng (**Buyer**) với nhà cung cấp (**Supplier**), có **Admin** xác minh tài khoản, cô lập dữ liệu đa doanh nghiệp, bảo mật báo giá kín, phân tích AI mô phỏng và kiểm toán thao tác (`audit_logs`).

## Kiến trúc công nghệ
- **Backend**: Spring Boot 3.5.16 (Java 21 target), Spring Security 6 (JWT stateless + Verification Gate kiểm tra trạng thái live trong DB), Spring Data JPA (`ddl-auto: validate`), Flyway (`V1__init_schema.sql`, `V2__seed_demo_data.sql`), Swagger/OpenAPI.
- **Database**: PostgreSQL 16 (`docker-compose.yml`, port `5432`).
- **Frontend**: React 18, TypeScript, Vite, Tailwind CSS v4, React Router v6, Recharts v2, Lucide React.

## Khởi chạy nhanh
1. **Khởi động PostgreSQL**:
   ```powershell
   docker compose up -d
   ```
2. **Chạy Backend** (Flyway tự migrate V1 & seed V2 demo):
   ```powershell
   cd D:\project\backend
   mvn spring-boot:run
   ```
   - Health check: `http://localhost:8080/api/health`
   - Swagger UI: `http://localhost:8080/swagger-ui/index.html`
3. **Chạy Frontend**:
   ```powershell
   cd D:\project\frontend
   npm install
   npm run dev
   ```
   - Giao diện: `http://localhost:5173`

## Deploy miễn phí lên Render (Blueprint)
1. Đăng nhập `https://dashboard.render.com` bằng tài khoản GitHub.
2. Chọn **New + → Blueprint**, sau đó chọn repository `GiaHuy1007/eprocurement`.
3. Nhấn **Apply** — Render tự động đọc [render.yaml](render.yaml), dựng PostgreSQL 16 (`procurevn-db`) và build [Dockerfile](Dockerfile) (gộp sẵn React + Spring Boot vào 1 service duy nhất tại region Singapore), đồng thời tự chạy Flyway (`V1__init_schema.sql`, `V2__seed_demo_data.sql`).
4. Sau khi trạng thái chuyển **Live**, mở URL HTTPS do Render cấp để sử dụng hoặc gửi cho người không làm IT trải nghiệm trực tiếp.

> **Lưu ý gói Free trên Render:** Service web tự ngủ sau 15 phút không có truy cập (mở lại cần chờ ~30–60 giây để khởi động); tệp đính kèm tải lên lưu tạm trong `/app/uploads` của container nên sẽ mất khi redeploy hoặc khởi động lại; database PostgreSQL gói Free lưu dữ liệu trong 30 ngày.

## Tài khoản mẫu (`V2__seed_demo_data.sql`)

| Vai trò | Doanh nghiệp | Email | Mật khẩu | Trạng thái |
|---|---|---|---|---|
| `ADMIN` | ProcureVN Platform | `admin@procurevn.demo` | `Admin@123456` | `APPROVED` |
| `BUYER_ADMIN` | Công ty TNHH Thương mại An Việt | `buyer@anviet.demo` | `Demo@123456` | `APPROVED` (Demo) |
| `BUYER_STAFF` | Công ty TNHH Thương mại An Việt | `staff@anviet.demo` | `Demo@123456` | `APPROVED` (Demo) |
| `BUYER_APPROVER` | Công ty TNHH Thương mại An Việt | `approver@anviet.demo` | `Demo@123456` | `APPROVED` (Demo) |
| `SUPPLIER` | Công ty CP Bao Bì Minh Phát | `sales@minhphat.demo` | `Demo@123456` | `APPROVED` (Demo) |
| `SUPPLIER` | Công ty TNHH Carton Đại Nam | `sales@dainam.demo` | `Demo@123456` | `APPROVED` (Demo) |
| `SUPPLIER` | Công ty TNHH Bao Bì Tân Tiến | `sales@tantien.demo` | `Demo@123456` | `APPROVED` (Demo) |
| `SUPPLIER` | Công ty TNHH In Ấn & Bao Bì Phú Gia | `sales@phugia.demo` | `Demo@123456` | `PENDING` (Demo) |

> **Lưu ý dữ liệu mẫu:** Toàn bộ doanh nghiệp, 3 giao dịch lịch sử (`PO-2026-001` đến `PO-2026-003`) và yêu cầu báo giá mở sẵn (`RFQ-2026-DEMO-04`) đều được gắn cờ `is_demo_data = TRUE`. Dashboard cho phép chuyển đổi giữa **Tất cả (gồm demo)** và **Chỉ dữ liệu thực tế**.

## Kịch bản demo 8 bước
1. Đăng nhập `admin@procurevn.demo` → xác minh doanh nghiệp chờ duyệt (`Phú Gia`) và xem `Lịch sử hoạt động`.
2. Đăng nhập `staff@anviet.demo` hoặc `buyer@anviet.demo` → tạo RFQ 500 thùng carton (có ngân sách nội bộ ẩn) ở trạng thái `Nháp (PR)`.
3. Phát hành RFQ và mời 3 nhà cung cấp (`Minh Phát`, `Đại Nam`, `Tân Tiến`).
4. Đăng nhập từng Supplier → xem RFQ được mời (không thấy `targetBudget` hay báo giá đối thủ), trao đổi làm rõ tách riêng (polling 12 giây) và nộp báo giá qua biểu mẫu chính thức.
5. Quay lại Buyer → mở tab **So sánh báo giá** (hoặc mở sẵn `RFQ-2026-DEMO-04`) và xem phân tích **AI Mô phỏng** kèm nhãn *"AI Mô phỏng — Quyết định cuối do người có thẩm quyền"*.
6. Nhân viên Buyer chọn 1 báo giá → gửi trình duyệt; đăng nhập `approver@anviet.demo` → xem bảng so sánh + AI và **Phê duyệt** (hoặc **Từ chối** bắt buộc lý do).
7. Người duyệt phát hành đơn đặt hàng (`PO-YYYY-NNN`); Supplier thắng thầu xác nhận và cập nhật tiến độ `CONFIRMED → DELIVERING → COMPLETED`; Buyer đánh giá NCC sau hoàn tất.
8. Mở **Dashboard** phía Buyer & Supplier để xem số liệu trực tiếp từ DB (tổng RFQ, tỷ lệ phản hồi, số PO, tổng giá trị, thời gian xử lý TB) và biểu đồ Recharts.

## Kiểm thử tự động
```powershell
cd D:\project\backend; mvn test
cd D:\project\frontend; npm run build
```

## Giới hạn bản Prototype
- **AI đánh giá** (`SimulatedAiScorer`) là mô phỏng chấm điểm trọng số quy tắc (Giá 40%, Giao hàng 25%, Thanh toán 15%, Uy tín lịch sử 20%), không gọi mô hình LLM bên ngoài.
- **Quên mật khẩu** in liên kết reset ra log console backend thay vì gửi email SMTP.
- **Tin nhắn làm rõ** dùng REST polling 12 giây (chưa dùng WebSocket).
- Chưa tích hợp ERP thực tế, chữ ký số hay cổng thanh toán.
