# replica-lag

Dịch vụ **quản lý khách hàng / sản phẩm / hoá đơn** (Spring Boot 4 + JPA + PostgreSQL), được dựng
để **học và quan sát hiện tượng replica lag**: ứng dụng kết nối tới **hai** Postgres theo cơ chế
**primary–replica (streaming replication)**, tự định tuyến ghi → primary và đọc → replica, rồi xử lý
bài toán *read-your-writes* phát sinh khi replica bị trễ.

> Cùng kiến trúc phân tầng và cơ chế auth (JWT) với dự án `small-ledger`.

---

## Mục lục
- [Kiến trúc](#kiến-trúc)
- [Phân quyền](#phân-quyền)
- [Định tuyến read/write](#định-tuyến-readwrite)
- [Replica lag — đo được những gì](#replica-lag--đo-được-những-gì)
- [Sticky primary — chống đọc dữ liệu cũ sau khi ghi](#sticky-primary--chống-đọc-dữ-liệu-cũ-sau-khi-ghi)
- [Chạy dự án](#chạy-dự-án)
- [API](#api)
- [Cấu trúc mã nguồn](#cấu-trúc-mã-nguồn)

---

## Kiến trúc

```
                                 ┌── ghi (write tx) ───────────►  Postgres PRIMARY   (localhost:5442)
   HTTP ─► StickyPrimaryFilter ─►│                                       │
            (X-Read-Primary)     │                                       │  streaming replication (WAL)
                                 │                                       ▼
   App ─► RoutingDataSource ─────┴── đọc (readOnly tx) ─────────►  Postgres REPLICA   (localhost:5443, hot standby, read-only)
            (LazyConnection)
```

- **PRIMARY**: nút đọc-ghi, nhận mọi `INSERT/UPDATE/DELETE` và DDL.
- **REPLICA**: bản sao chỉ đọc (hot standby), nhận WAL từ primary qua streaming và replay lại.
- Phân tầng (giống `small-ledger`):
  - `application` — controller / dto / error
  - `domain` — service / exception (nghiệp vụ thuần)
  - `infras` — entity / repository / security / **config (routing 2 DB)** / constant / bootstrap

---

## Phân quyền

Auth bằng **JWT (HS256)**, stateless. Principal = `customerId`, role nằm trong claim.

| Vai trò    | Quyền |
|------------|-------|
| `ADMIN`    | Toàn quyền: CRUD sản phẩm, tạo khách hàng, xem/huỷ **mọi** hoá đơn |
| `CUSTOMER` | Xem danh mục sản phẩm, **mua bất kỳ sản phẩm nào**, **chỉ xem/huỷ hoá đơn của chính mình** |

- Sản phẩm chỉ tạo/sửa/xoá qua `/api/admin/products/**` (chặn ở `SecurityConfig` theo `ROLE_ADMIN`).
- Quyền sở hữu hoá đơn kiểm tra ở tầng service theo `customerId` trong token.
- Tồn kho trừ **nguyên tử** (`UPDATE ... WHERE stock >= :qty`) → không bán quá khi nhiều khách mua song song.

---

## Định tuyến read/write

Cốt lõi nằm ở [`infras/config`](src/main/java/com/locnb2/replica_lag/infras/config):

- **`DataSourceConfig`** — tạo 2 `HikariDataSource` (primary, replica) và một bean `@Primary`
  là `LazyConnectionDataSourceProxy` bọc `RoutingDataSource`.
- **`RoutingDataSource`** (`AbstractRoutingDataSource`) — chọn DB cho mỗi truy vấn theo thứ tự:
  1. **Sticky primary** đang bật (`ReadSourceContext.isForcePrimary()`) → **PRIMARY**
  2. Transaction `@Transactional(readOnly = true)` → **REPLICA**
  3. Còn lại (ghi / không có transaction) → **PRIMARY**
- **`LazyConnectionDataSourceProxy`** rất quan trọng: nó hoãn việc lấy connection tới câu lệnh
  đầu tiên, tức là *sau khi* Spring đã set cờ `readOnly` cho transaction → routing mới chính xác.

> Hibernate `ddl-auto: update` sinh schema trên **primary** (thao tác này không readOnly), rồi schema
> + dữ liệu được nhân bản sang replica qua WAL.

---

## Replica lag — đo được những gì

Đã chạy thực nghiệm trên 2 container này (cùng một máy). Tóm tắt:

### 1) Độ trễ ở trạng thái bình thường ≈ vài mili-giây
Đo bằng LSN (`pg_current_wal_insert_lsn` ở primary vs `pg_last_wal_replay_lsn` ở replica): từ lúc
primary **commit** tới khi replica **replay xong** ≈ **~2 ms** (gần sát sàn độ phân giải đo).
Async streaming trên localhost bắt kịp gần như tức thì.

### 2) Khi replica KHÔNG kịp apply → lag tăng tuyến tính, không giới hạn
Mô phỏng replica quá tải bằng `pg_wal_replay_pause()` (dừng apply, vẫn nhận WAL), rồi đổ order liên tục:

| t (s) | primary_orders | replica_orders | gap (rows) | replay_lag | bytes_behind |
|------:|---------------:|---------------:|-----------:|-----------:|-------------:|
| 0.6   | 5 249          | 5 202          | 47         | 0.43 s     | 171 kB |
| 4.9   | 7 094          | 5 202          | 1 892      | 4.67 s     | 1 064 kB |
| 10.2  | 9 398          | 5 202          | 4 196      | 10.02 s    | 2 178 kB |
| 17.0  | 12 350         | 5 202          | 7 148      | 16.79 s    | 3 600 kB |

→ Trong cửa sổ này, đọc replica trả **dữ liệu cũ** (replica kẹt ở id 5202 trong khi primary đã 12350).
Khi `pg_wal_replay_resume()`: replica replay hết **~7 600 bản ghi tồn đọng trong ~150 ms** (WAL đã nằm sẵn trên đĩa replica, chỉ cần apply).

### Kết luận
Với async replication, **thời gian đồng bộ không bảo đảm trước** mà phụ thuộc tương quan giữa tốc độ
sinh WAL ở primary và tốc độ apply (đơn luồng) ở replica. Lag chỉ **đo được real-time**
(`pg_stat_replication`), không dự đoán được. → Chỗ nào cần *đọc-sau-ghi* chính xác phải có cơ chế bảo
đảm, không "tin" replica đã kịp. Đó là lý do có **sticky primary** bên dưới.

---

## Sticky primary — chống đọc dữ liệu cũ sau khi ghi

Vấn đề *read-your-writes*: client vừa POST tạo order (ghi vào primary), gọi GET ngay sau đó → request
đọc bị route sang replica → có thể **chưa thấy** order vừa tạo (do replica lag).

Giải pháp ([`StickyPrimaryFilter`](src/main/java/com/locnb2/replica_lag/infras/config/StickyPrimaryFilter.java)
+ [`ReadSourceContext`](src/main/java/com/locnb2/replica_lag/infras/config/ReadSourceContext.java)):

1. Sau mỗi **ghi thành công (2xx)**, server trả header
   `X-Read-Primary: <expiresAt>.<hmac>` — `expiresAt = now + window` (mặc định **500ms**),
   ký **HMAC-SHA256** bằng cùng secret với JWT.
2. Client gửi lại header này ở các request **đọc** kế tiếp.
3. Filter verify chữ ký + TTL:
   - hợp lệ & chưa hết hạn → `ReadSourceContext.forcePrimary()` → `RoutingDataSource` ép đọc **PRIMARY**;
   - sai chữ ký (giả mạo) / hết hạn / không có header → đọc **REPLICA** như thường.

Nhờ vậy trong cửa sổ ngắn sau khi ghi, client luôn đọc đúng dữ liệu của mình từ primary; hết cửa sổ
thì quay lại tận dụng replica. Chữ ký HMAC + so sánh constant-time để client **không thể tự bịa** token
ép tải lên primary.

Cấu hình:
```yaml
app:
  sticky-primary:
    window-ms: 500   # nên đặt >= replica lag P99 của môi trường thật
```

---

## Chạy dự án

**Yêu cầu:** Docker (Compose v2), JDK 21, Maven 3.9.

```bash
# 1) Dựng 2 Postgres (primary :5442, replica :5443) — streaming replication tự thiết lập
docker compose up -d

# 2) Build + chạy app
export JAVA_HOME=/path/to/jdk-21
mvn -DskipTests clean package
java -jar target/replica-lag-0.0.1-SNAPSHOT.jar
```

App chạy ở `http://localhost:8080`. Khởi động sẽ **tự seed admin** nếu chưa có:
`username=admin`, `password=admin123` (cấu hình ở `app.bootstrap.admin`).

**Kiểm tra replication:**
```bash
docker exec replica-lag-primary psql -U admin -d shop_db -c \
  "SELECT client_addr, state, sync_state FROM pg_stat_replication;"
docker exec replica-lag-replica psql -U admin -d shop_db -c \
  "SELECT pg_is_in_recovery();"   -- t = đang là standby
```

Docker setup (xem [`docker-compose.yml`](docker-compose.yml) + [`docker/`](docker)): dùng image
`postgres:16` chính thức; primary bật `wal_level=replica` + replication slot và mở `pg_hba` cho
replication; replica lần đầu chạy `pg_basebackup` clone từ primary rồi chạy ở chế độ hot standby.

---

## API

Mọi response dùng cấu trúc thống nhất `{ "code", "desc", "data" }`.

| Method | Path | Quyền | Mô tả |
|--------|------|-------|-------|
| POST | `/api/auth/login` | công khai | Đăng nhập, trả JWT |
| POST | `/api/admin/customers` | ADMIN | Tạo khách hàng |
| POST | `/api/admin/products` | ADMIN | Tạo sản phẩm |
| PUT  | `/api/admin/products/{id}` | ADMIN | Cập nhật sản phẩm (chỉ field khác null) |
| DELETE | `/api/admin/products/{id}` | ADMIN | Xoá sản phẩm |
| GET  | `/api/products` · `/api/products/{id}` | đã đăng nhập | Xem danh mục |
| POST | `/api/orders` | CUSTOMER/ADMIN | Đặt hoá đơn (mua) |
| GET  | `/api/orders` | CUSTOMER/ADMIN | Liệt kê (customer: của mình; admin: tất cả) |
| GET  | `/api/orders/{id}` | chủ sở hữu/ADMIN | Chi tiết hoá đơn |
| POST | `/api/orders/{id}/cancel` | chủ sở hữu/ADMIN | Huỷ, hoàn lại tồn kho |

Ví dụ nhanh:
```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')

curl -s -X POST localhost:8080/api/admin/products -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"productId":"P1","name":"LAPTOP","price":1000,"stock":5}'
```

---

## Cấu trúc mã nguồn

```
src/main/java/com/locnb2/replica_lag
├── application
│   ├── controller   # Auth, AdminCustomer, AdminProduct, Product, Order
│   ├── dto          # request/response records + ApiResponse thống nhất
│   └── error        # GlobalExceptionHandler (map BusinessException -> code)
├── domain
│   ├── service      # AuthService, CustomerService, ProductService, OrderService
│   └── exception    # BusinessException (mang ErrorCode)
└── infras
    ├── bootstrap    # DataInitializer (seed admin)
    ├── config       # DataSourceConfig, RoutingDataSource, ReadSourceContext, StickyPrimaryFilter
    ├── constant     # ErrorCode, UserRole, OrderStatus, ValidationPattern
    ├── entity       # CustomerEntity, ProductEntity, OrderEntity, OrderItemEntity
    ├── repository   # CustomerRepository, ProductRepository, OrderRepository
    └── security     # JWT filter/util, SecurityConfig, entry point/denied handler, SecurityUtils
```
