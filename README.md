# HỆ THỐNG HỒ SƠ SỨC KHỎE ĐIỆN TỬ (HealthRecord)

**Sinh viên thực hiện:** Huỳnh Khánh Linh  
**MSSV:** B2306627

---

## 1. Giới thiệu

**HealthRecord** là hệ thống quản lý hồ sơ sức khỏe điện tử dành cho cá nhân và gia đình, hỗ trợ lưu trữ tập trung thông tin y tế, nhắc lịch tự động và tích hợp AI hỗ trợ dự đoán nguy cơ tim mạch cũng như tư vấn sức khỏe dựa trên tài liệu y khoa (RAG).

### Các chức năng chính
- **Quản lý đa hồ sơ & chia sẻ quyền truy cập:** Tạo và quản lý nhiều hồ sơ sức khỏe (bản thân, người thân), chia sẻ hồ sơ với người khác theo quyền xem/chỉnh sửa.
- **Theo dõi sức khỏe tổng quát:** Dashboard tổng quan, theo dõi chỉ số cơ thể (chiều cao, cân nặng, BMI, huyết áp, đường huyết...) qua biểu đồ trực quan.
- **Lịch uống thuốc & nhắc nhở tự động:** Quản lý liệu trình dùng thuốc, danh mục thuốc và tự động gửi thông báo nhắc lịch qua **Email** và **Telegram Bot**.
- **Lịch hẹn khám & Sổ tiêm chủng:** Quản lý lịch tái khám, phác đồ tiêm ngừa và lịch hẹn mũi tiêm tiếp theo.
- **Kho tài liệu y tế & Thẻ BHYT:** Lưu trữ đơn thuốc, kết quả xét nghiệm, phiếu khám (tích hợp Cloudinary và trích xuất thông tin tài liệu y tế) cùng thẻ BHYT điện tử.
- **Dự đoán nguy cơ tim mạch (AI):** Mô hình mạng nơ-ron lượng tử lai (**Quantum Neural Network** với PyTorch & PennyLane) đánh giá nguy cơ mắc bệnh tim mạch từ chỉ số sức khỏe.
- **Tư vấn sức khỏe AI (RAG):** Chatbot tư vấn có ngữ cảnh hồ sơ sức khỏe và lịch sử hội thoại, kết hợp truy xuất tài liệu y khoa bằng **LangChain + FAISS + Semantic Chunking** và Gemini/OpenAI.
- **Bản đồ cơ sở y tế:** Tìm kiếm bệnh viện, phòng khám, nhà thuốc gần nhất với **Leaflet & OpenStreetMap**.
- **Cộng đồng & Trò chuyện thời gian thực:** Diễn đàn chia sẻ kinh nghiệm sức khỏe (có kiểm duyệt/hỗ trợ AI) và tính năng chat realtime qua **WebSocket (STOMP/SockJS)**.
- **Quản trị hệ thống (Admin):** Quản lý người dùng, bài viết cộng đồng và nạp/xóa tài liệu tri thức cho hệ thống RAG.

---

## 2. Kiến trúc & Công nghệ

Hệ thống được tách làm 3 thành phần độc lập:

| Thành phần | Thư mục | Công nghệ chính | Cổng mặc định |
| :--- | :--- | :--- | :---: |
| **Frontend** | `frontend/` | Vue 3, Vite, Pinia, Vue Router, Bootstrap 5, Chart.js, Leaflet, STOMP/SockJS | `5173` (dev) / `4173` (preview) |
| **Backend** | `backend/` | Spring Boot 3.2.5 (Java 17), Spring Security + JWT, Spring Data JPA, WebSocket, Mail, Cloudinary | `8080` |
| **AI Service** | `ai/` | Python, FastAPI, Uvicorn, PyTorch, PennyLane, LangChain, FAISS | `8000` |
| **Database** | — | PostgreSQL 14+ (có sẵn file thiết kế `database_powerdesigner.sql`) | `5432` |

### Cấu trúc thư mục
```text
project-lv-main/
├── ai/                         # FastAPI AI server (Quantum Cardio Prediction & RAG)
│   ├── api/app.py              # Điểm khởi chạy FastAPI
│   ├── src/                    # Model, data processing, train, evaluate, rag_service
│   ├── weights/                # Trọng số mô hình & scaler đã huấn luyện
│   ├── vector_store/           # Chỉ mục FAISS và metadata tài liệu RAG
│   └── start_ai.bat            # Script khởi chạy nhanh trên Windows
├── backend/                    # Spring Boot REST API & WebSocket server
│   ├── src/main/java/...       # Controllers, Services, Entities, Repositories, Security
│   ├── src/main/resources/     # application.properties
│   └── pom.xml
├── frontend/                   # Vue 3 SPA
│   ├── src/                    # Views, Components, Layouts, Router, Pinia Stores
│   ├── vite.config.js
│   └── package.json
└── database_powerdesigner.sql  # Script thiết kế cơ sở dữ liệu
```

---

## 3. Yêu cầu môi trường

- **Java:** JDK 17+
- **Node.js:** 18+ (kèm npm)
- **Python:** 3.9+
- **PostgreSQL:** 14+

---

## 4. Hướng dẫn cài đặt & khởi chạy

### Bước 1: Thiết lập Cơ sở dữ liệu & Biến môi trường (`.env`)

1. Tạo một database trống trên PostgreSQL (ví dụ: `healthrecord`).  
   Backend cấu hình `spring.jpa.hibernate.ddl-auto=update` kèm `DatabaseMigrationConfig`, nên các bảng sẽ tự động được tạo/cập nhật khi chạy lần đầu.
2. Tạo tệp `backend/.env` và cấu hình các biến môi trường cần thiết:

```env
SERVER_PORT=8080

# PostgreSQL
DB_URL=jdbc:postgresql://localhost:5432/healthrecord
DB_USERNAME=postgres
DB_PASSWORD=your_password

# JWT (JWT_SECRET tối thiểu 32 ký tự)
JWT_SECRET=your_super_secret_jwt_key_at_least_32_characters
JWT_ACCESS_EXPIRATION=900000
JWT_REFRESH_EXPIRATION=604800000

# Gemini AI (tư vấn sức khỏe & diễn đàn)
GEMINI_API_KEY=your_gemini_api_key
GEMINI_API_URL=https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent
AI_FORUM_GEMINI_KEY=your_gemini_api_key
AI_FORUM_GEMINI_MODEL=gemini-2.5-flash

# Python AI Service
AI_PYTHON_URL=http://localhost:8000
AI_PYTHON_API_KEY=your_internal_key

# OpenAI (cho dịch vụ RAG trong thư mục ai/)
OPENAI_API_KEY=your_openai_api_key
OPENAI_CHAT_MODEL=gpt-4o-mini

# Mail (SMTP nhắc lịch)
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your_email@gmail.com
MAIL_PASSWORD=your_app_password

# Cloudinary (lưu trữ ảnh/tài liệu)
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_API_KEY=your_api_key
CLOUDINARY_API_SECRET=your_api_secret

# Telegram Bot (nhắc lịch uống thuốc)
TELEGRAM_BOT_TOKEN=your_telegram_bot_token
TELEGRAM_BOT_USERNAME=your_bot_username
```

> **Lưu ý:** Dịch vụ RAG (`ai/src/rag_service.py`) tự động đọc `OPENAI_API_KEY` từ `ai/.env` hoặc `backend/.env`.

### Bước 2: Khởi chạy AI Service (FastAPI)

Mở terminal tại thư mục `ai/`:

```bash
cd ai
pip install -r requirements.txt
uvicorn api.app:app --host 0.0.0.0 --port 8000
```

*(Trên Windows có thể chạy trực tiếp tệp `ai/start_ai.bat`. Nếu cần huấn luyện lại mô hình dự đoán tim mạch, chạy `python run_pipeline.py`.)*

### Bước 3: Khởi chạy Backend (Spring Boot)

- **Cách 1 (IntelliJ IDEA):** Mở thư mục `backend/`, đợi Maven tải dependencies và chạy lớp `HealthrecordApplication.java`.
- **Cách 2 (Terminal):** Mở terminal tại thư mục `backend/`:
  ```bash
  cd backend
  # Windows
  .\mvnw.cmd spring-boot:run

  # Linux / macOS
  ./mvnw spring-boot:run
  ```
  Backend mặc định chạy tại **http://localhost:8080**.

### Bước 4: Khởi chạy Frontend (Vue 3 + Vite)

Mở terminal tại thư mục `frontend/`:

```bash
cd frontend
npm install
npm run dev
```

Frontend mặc định chạy tại **http://localhost:5173** (chế độ production preview dùng `npm run build && npm run preview` tại cổng **4173**).

---

## 5. Phân quyền tài khoản

Hệ thống hỗ trợ 3 vai trò: `USER`, `DOCTOR` và `ADMIN`. Tài khoản đăng ký mới mặc định có quyền `USER`.

Để nâng cấp tài khoản lên quyền quản trị viên (`ADMIN`):
1. Truy cập **http://localhost:5173/register** và đăng ký tài khoản mới.
2. Mở pgAdmin hoặc `psql` kết nối tới database `healthrecord` và chạy lệnh:
   ```sql
   UPDATE users SET role = 'ADMIN' WHERE email = 'email_vua_dang_ky@gmail.com';
   ```
3. Đăng nhập lại để truy cập trang quản trị tại `/admin`.
