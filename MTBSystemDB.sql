-- ============================================================
-- MOVIE TICKET BOOKING SYSTEM - DATABASE INITIALIZATION SCRIPT
-- Target: Microsoft SQL Server
-- Naming: snake_case (auto maps to camelCase in JPA Entities)
-- ============================================================

DROP DATABASE IF EXISTS movie_ticket_booking;
GO

CREATE DATABASE movie_ticket_booking;
GO

USE movie_ticket_booking;
GO

-- ============================================================
-- 1. ROLES & USERS (Spring Security)
-- ============================================================

CREATE TABLE roles (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE, -- ROLE_ADMIN, ROLE_STAFF, ROLE_CUSTOMER
    created_at DATETIME DEFAULT GETDATE()
);
GO

CREATE TABLE users (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    full_name NVARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    phone VARCHAR(20) DEFAULT NULL,
    avatar_url VARCHAR(255) DEFAULT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, LOCKED, INACTIVE
    created_at DATETIME DEFAULT GETDATE(),
    updated_at DATETIME DEFAULT GETDATE()
);
GO

-- Intermediate table for many-to-many User <-> Role
CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
);
GO

-- ============================================================
-- 2. MOVIES
-- ============================================================

CREATE TABLE movies (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    title NVARCHAR(200) NOT NULL,
    description NVARCHAR(MAX) DEFAULT NULL,
    duration_minutes INT NOT NULL,
    genre NVARCHAR(100) DEFAULT NULL,
    poster_url VARCHAR(255) DEFAULT NULL,
    trailer_url VARCHAR(255) DEFAULT NULL,
    release_date DATE DEFAULT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'COMING_SOON', -- NOW_SHOWING, COMING_SOON, ENDED
    -- Denormalized rating cache: tránh phải SELECT AVG() từ reviews mỗi lần load trang chi tiết phim
    avg_rating DECIMAL(2,1) NOT NULL DEFAULT 0,
    review_count INT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT GETDATE(),
    updated_at DATETIME DEFAULT GETDATE()
);
GO

-- ============================================================
-- 3. THEATERS & SEATS
-- ============================================================

CREATE TABLE theaters (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    name NVARCHAR(100) NOT NULL,
    location NVARCHAR(255) NOT NULL,
    total_seats INT NOT NULL DEFAULT 0,
    created_at DATETIME DEFAULT GETDATE(),
    updated_at DATETIME DEFAULT GETDATE()
);
GO

CREATE TABLE seats (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    theater_id BIGINT NOT NULL,
    seat_row VARCHAR(5) NOT NULL,
    seat_number INT NOT NULL,
    type VARCHAR(20) NOT NULL DEFAULT 'NORMAL', -- NORMAL, VIP, COUPLE
    created_at DATETIME DEFAULT GETDATE(),
    CONSTRAINT fk_seats_theater FOREIGN KEY (theater_id) REFERENCES theaters(id) ON DELETE CASCADE,
    CONSTRAINT uq_seat_per_theater UNIQUE (theater_id, seat_row, seat_number)
);
GO

-- ============================================================
-- 4. SHOWTIMES
-- ============================================================

CREATE TABLE showtimes (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    movie_id BIGINT NOT NULL,
    theater_id BIGINT NOT NULL,
    start_time DATETIME NOT NULL,
    end_time DATETIME NOT NULL,
    price DECIMAL(10,2) NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN', -- OPEN, CLOSED, CANCELLED
    created_at DATETIME DEFAULT GETDATE(),
    updated_at DATETIME DEFAULT GETDATE(),
    CONSTRAINT fk_showtimes_movie FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE NO ACTION,
    CONSTRAINT fk_showtimes_theater FOREIGN KEY (theater_id) REFERENCES theaters(id) ON DELETE NO ACTION
);
GO

CREATE INDEX idx_showtimes_movie ON showtimes(movie_id);
CREATE INDEX idx_showtimes_theater_time ON showtimes(theater_id, start_time);
GO

-- ============================================================
-- 5. BOOKINGS & BOOKING_SEATS
-- Luồng thanh toán đơn giản: Customer tự báo đã thanh toán -> Admin/Staff xác nhận
-- ============================================================

CREATE TABLE bookings (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    showtime_id BIGINT NOT NULL,
    total_price DECIMAL(10,2) NOT NULL DEFAULT 0,
    booking_time DATETIME DEFAULT GETDATE(),

    -- State machine:
    -- PENDING          : vừa chọn ghế, chưa báo đã thanh toán
    -- AWAITING_CONFIRM : customer đã bấm "Tôi đã thanh toán", chờ Admin/Staff duyệt
    -- CONFIRMED        : Admin/Staff đã xác nhận tiền vào -> vé hợp lệ
    -- CANCELLED        : khách hủy, hết hạn giữ ghế, hoặc admin từ chối
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    ticket_code VARCHAR(50) DEFAULT NULL UNIQUE,

    -- Customer tự khai báo đã thanh toán
    payment_note NVARCHAR(255) DEFAULT NULL, -- VD: "Đã chuyển khoản, mã GD: FT2606xxxx"
    paid_at DATETIME NULL DEFAULT NULL,       -- thời điểm customer bấm "Tôi đã thanh toán"

    -- Admin/Staff xác nhận thanh toán
    confirmed_at DATETIME NULL DEFAULT NULL,
    confirmed_by BIGINT DEFAULT NULL,

    -- Staff check vé tại cửa rạp (UC07/UC11)
    validated_at DATETIME NULL DEFAULT NULL,
    validated_by BIGINT DEFAULT NULL,

    created_at DATETIME DEFAULT GETDATE(),
    updated_at DATETIME DEFAULT GETDATE(),

    CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_bookings_showtime FOREIGN KEY (showtime_id) REFERENCES showtimes(id) ON DELETE NO ACTION,
    CONSTRAINT fk_bookings_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES users(id) ON DELETE NO ACTION,
    CONSTRAINT fk_bookings_validated_by FOREIGN KEY (validated_by) REFERENCES users(id) ON DELETE NO ACTION
);
GO

CREATE INDEX idx_bookings_user ON bookings(user_id);
CREATE INDEX idx_bookings_showtime_status ON bookings(showtime_id, status);
GO

-- Intermediate table: which seats belong to which booking
CREATE TABLE booking_seats (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    showtime_id BIGINT NOT NULL,
    seat_id BIGINT NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    created_at DATETIME DEFAULT GETDATE(),
    CONSTRAINT fk_booking_seats_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
    CONSTRAINT fk_booking_seats_showtime FOREIGN KEY (showtime_id) REFERENCES showtimes(id) ON DELETE NO ACTION,
    CONSTRAINT fk_booking_seats_seat FOREIGN KEY (seat_id) REFERENCES seats(id) ON DELETE NO ACTION,
    -- Chống trùng ghế: 1 ghế chỉ thuộc về 1 booking cho mỗi suất chiếu
    CONSTRAINT uq_seat_per_showtime UNIQUE (showtime_id, seat_id)
);
GO

-- ============================================================
-- 6. REVIEWS (đánh giá sao 1-5 + comment)
-- Điều kiện nghiệp vụ (kiểm tra ở Service layer, không enforce bằng FK):
--   Customer chỉ được review sau khi có booking status = CONFIRMED cho phim đó.
-- ============================================================

CREATE TABLE reviews (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    movie_id BIGINT NOT NULL,
    rating TINYINT NOT NULL,           -- 1 to 5
    comment NVARCHAR(1000) DEFAULT NULL,
    created_at DATETIME DEFAULT GETDATE(),
    updated_at DATETIME DEFAULT GETDATE(),

    CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_reviews_movie FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE CASCADE,
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    -- Mỗi customer chỉ review 1 lần / phim
    CONSTRAINT uq_review_user_movie UNIQUE (user_id, movie_id)
);
GO

CREATE INDEX idx_reviews_movie ON reviews(movie_id);
GO

-- ============================================================
-- SEED DATA
-- ============================================================

INSERT INTO roles (name) VALUES ('ROLE_ADMIN'), ('ROLE_STAFF'), ('ROLE_CUSTOMER');
GO

INSERT INTO users (username, password, full_name, email, phone, status) VALUES
('admin', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'System Admin', 'admin@cinema.vn', '0900000001', 'ACTIVE'),
('staff01', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Nguyễn Văn Staff', 'staff01@cinema.vn', '0900000002', 'ACTIVE'),
('customer01', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Trần Thị Khách', 'customer01@gmail.com', '0900000003', 'ACTIVE');

INSERT INTO user_roles (user_id, role_id) VALUES (1, 1), (2, 2), (3, 3);
GO

INSERT INTO theaters (name, location, total_seats) VALUES
(N'CGV Vincom Bà Triệu', N'191 Bà Triệu, Hai Bà Trưng, Hà Nội', 20),
(N'Lotte Cinema Liễu Giai', N'2A Liễu Giai, Ba Đình, Hà Nội', 20);
GO

INSERT INTO movies (title, description, duration_minutes, genre, poster_url, release_date, status) VALUES
(N'Avengers: Doomsday', N'The Avengers face their greatest threat yet.', 150, 'Action, Sci-Fi', '/images/posters/avengers-doomsday.jpg', '2026-05-01', 'NOW_SHOWING'),
(N'Lật Mặt 8', N'Phim hài gia đình Việt Nam.', 120, 'Comedy, Drama', '/images/posters/lat-mat-8.jpg', '2026-04-20', 'NOW_SHOWING'),
(N'Zootopia 2', N'The animal city returns.', 105, 'Animation, Family', '/images/posters/zootopia-2.jpg', '2026-07-15', 'COMING_SOON');
GO

INSERT INTO seats (theater_id, seat_row, seat_number, type) VALUES
(1, 'A', 1, 'NORMAL'), (1, 'A', 2, 'NORMAL'), (1, 'A', 3, 'NORMAL'), (1, 'A', 4, 'NORMAL'), (1, 'A', 5, 'NORMAL'),
(1, 'B', 1, 'NORMAL'), (1, 'B', 2, 'NORMAL'), (1, 'B', 3, 'NORMAL'), (1, 'B', 4, 'NORMAL'), (1, 'B', 5, 'NORMAL'),
(1, 'C', 1, 'VIP'),    (1, 'C', 2, 'VIP'),    (1, 'C', 3, 'VIP'),    (1, 'C', 4, 'VIP'),    (1, 'C', 5, 'VIP'),
(1, 'D', 1, 'VIP'),    (1, 'D', 2, 'VIP'),    (1, 'D', 3, 'VIP'),    (1, 'D', 4, 'VIP'),    (1, 'D', 5, 'VIP');
GO

INSERT INTO showtimes (movie_id, theater_id, start_time, end_time, price, status) VALUES
(1, 1, '2026-06-27 19:00:00', '2026-06-27 21:30:00', 90000.00, 'OPEN'),
(2, 1, '2026-06-27 20:00:00', '2026-06-27 22:00:00', 75000.00, 'OPEN');
GO

-- Booking mẫu: customer01 đã được Admin xác nhận thanh toán cho showtime 1 (Avengers: Doomsday)
INSERT INTO bookings (user_id, showtime_id, total_price, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(3, 1, 180000.00, 'CONFIRMED', 'TCK-20260626-0001', N'Đã chuyển khoản qua Vietcombank', '2026-06-26 09:50:00', '2026-06-26 10:15:00', 1);
GO

INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES
(1, 1, 1, 90000.00),  -- seat A1
(1, 1, 2, 90000.00);  -- seat A2
GO

-- Review mẫu: customer01 đã xem phim 1 (vì đã có booking CONFIRMED ở trên) -> được phép review
INSERT INTO reviews (user_id, movie_id, rating, comment) VALUES
(3, 1, 5, N'Phim hay, hiệu ứng hình ảnh tuyệt vời, đáng đồng tiền bát gạo!');
GO

-- Cập nhật cache rating cho movie sau khi có review (bình thường việc này do trigger hoặc Service layer làm tự động)
UPDATE movies
SET avg_rating = 5.0, review_count = 1
WHERE id = 1;
GO

USE movie_ticket_booking;
GO

-- 1. Bổ sung cột status vào bảng seats (Quản lý trạng thái ghế)
ALTER TABLE seats 
ADD status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';
GO

-- 2. Tạo bảng quản lý danh mục Bắp nước
CREATE TABLE food_beverages (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    name NVARCHAR(150) NOT NULL,
    price DECIMAL(10,2) NOT NULL DEFAULT 0,
    description NVARCHAR(500) DEFAULT NULL,
    image_url VARCHAR(255) DEFAULT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, INACTIVE
    created_at DATETIME DEFAULT GETDATE(),
    updated_at DATETIME DEFAULT GETDATE()
);
GO

-- 3. Tạo bảng trung gian lưu bắp nước trong mỗi Booking
CREATE TABLE booking_foods (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    food_beverage_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    price DECIMAL(10,2) NOT NULL, -- Giá bán thực tế tại thời điểm mua
    created_at DATETIME DEFAULT GETDATE(),
    CONSTRAINT fk_booking_foods_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE CASCADE,
    CONSTRAINT fk_booking_foods_food FOREIGN KEY (food_beverage_id) REFERENCES food_beverages(id) ON DELETE NO ACTION
);
GO

-- ============================================================
-- MOVIE TICKET BOOKING SYSTEM - TEST DATA INSERTION SCRIPT
-- Target: Microsoft SQL Server
-- Naming: snake_case (auto maps to camelCase in JPA Entities)
-- Date reference: Today is 2026-07-19. Showtimes are set around today.
-- ============================================================
USE movie_ticket_booking;
GO
-- 1. CLEAN UP EXISTING TRANSACTION DATA TO AVOID DUPLICATE KEY CONFLICTS
DELETE FROM booking_seats;
DELETE FROM booking_foods;
DELETE FROM bookings;
DELETE FROM reviews;
DELETE FROM showtimes;
DELETE FROM seats;
DELETE FROM theaters;
DELETE FROM movies;
DELETE FROM food_beverages;
DELETE FROM user_roles;
DELETE FROM users;
DELETE FROM roles;
GO
-- RESET IDENTITY VALUES SO IDS START EXACTLY FROM 1
DBCC CHECKIDENT ('roles', RESEED, 0);
DBCC CHECKIDENT ('users', RESEED, 0);
DBCC CHECKIDENT ('theaters', RESEED, 0);
DBCC CHECKIDENT ('seats', RESEED, 0);
DBCC CHECKIDENT ('movies', RESEED, 0);
DBCC CHECKIDENT ('showtimes', RESEED, 0);
DBCC CHECKIDENT ('bookings', RESEED, 0);
DBCC CHECKIDENT ('booking_seats', RESEED, 0);
DBCC CHECKIDENT ('reviews', RESEED, 0);
DBCC CHECKIDENT ('food_beverages', RESEED, 0);
DBCC CHECKIDENT ('booking_foods', RESEED, 0);
GO
-- 2. INSERT ROLES
INSERT INTO roles (name) VALUES ('ROLE_ADMIN'), ('ROLE_STAFF'), ('ROLE_CUSTOMER');
GO
-- 3. INSERT USERS (Passwords are BCrypt-encoded for the value '1')
-- Password for admin in DataInitializer will be updated to 'asdasdasd123123123' upon startup, 
-- and staff will be updated to '123' if username is exactly 'staff'.
-- Here we insert staff01, staff02, customer01 to customer05 with BCrypt hash of '1'
-- Hash of '1': $2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi
INSERT INTO users (username, password, full_name, email, phone, status) VALUES
('admin', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'System Admin', 'admin@cinema.vn', '0900000001', 'ACTIVE'), -- id: 1
('staff01', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Nguyễn Văn Staff', 'staff01@cinema.vn', '0900000002', 'ACTIVE'), -- id: 2
('staff02', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Trần Thị Staff', 'staff02@cinema.vn', '0900000003', 'ACTIVE'), -- id: 3
('customer01', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Trần Thị Khách', 'customer01@gmail.com', '0901112223', 'ACTIVE'), -- id: 4
('customer02', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Nguyễn Văn An', 'customer02@gmail.com', '0902223334', 'ACTIVE'), -- id: 5
('customer03', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Lê Thị Bình', 'customer03@gmail.com', '0903334445', 'ACTIVE'), -- id: 6
('customer04', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Phạm Hồng Thái', 'customer04@gmail.com', '0904445556', 'ACTIVE'), -- id: 7
('customer05', '$2a$10$VE1jvKO36ZdA3rUbwl7be.oM0kefgqWT8ZEqjZK3UcEpsEfSPzgIi', N'Vũ Thị Diệp', 'customer05@gmail.com', '0905556667', 'ACTIVE'); -- id: 8
GO
-- Assign Roles
INSERT INTO user_roles (user_id, role_id) VALUES 
(1, 1), -- admin -> ROLE_ADMIN
(2, 2), -- staff01 -> ROLE_STAFF
(3, 2), -- staff02 -> ROLE_STAFF
(4, 3), -- customer01 -> ROLE_CUSTOMER
(5, 3), -- customer02 -> ROLE_CUSTOMER
(6, 3), -- customer03 -> ROLE_CUSTOMER
(7, 3), -- customer04 -> ROLE_CUSTOMER
(8, 3); -- customer05 -> ROLE_CUSTOMER
GO
-- 4. INSERT THEATERS
INSERT INTO theaters (name, location, total_seats) VALUES
(N'CGV Vincom Bà Triệu', N'191 Bà Triệu, Hai Bà Trưng, Hà Nội', 20), -- id: 1
(N'Lotte Cinema Liễu Giai', N'2A Liễu Giai, Ba Đình, Hà Nội', 20), -- id: 2
(N'BHD Star Phạm Ngọc Thạch', N'Chùa Bộc, Đống Đa, Hà Nội', 20); -- id: 3
GO
-- 5. INSERT SEATS (20 seats per theater: A, B (NORMAL), C (VIP), D (COUPLE))
-- Theater 1 (CGV Vincom Bà Triệu) - ids: 1 to 20
INSERT INTO seats (theater_id, seat_row, seat_number, type, status) VALUES
(1, 'A', 1, 'NORMAL', 'ACTIVE'), (1, 'A', 2, 'NORMAL', 'ACTIVE'), (1, 'A', 3, 'NORMAL', 'ACTIVE'), (1, 'A', 4, 'NORMAL', 'ACTIVE'), (1, 'A', 5, 'NORMAL', 'ACTIVE'),
(1, 'B', 1, 'NORMAL', 'ACTIVE'), (1, 'B', 2, 'NORMAL', 'ACTIVE'), (1, 'B', 3, 'NORMAL', 'ACTIVE'), (1, 'B', 4, 'NORMAL', 'ACTIVE'), (1, 'B', 5, 'NORMAL', 'ACTIVE'),
(1, 'C', 1, 'VIP', 'ACTIVE'),    (1, 'C', 2, 'VIP', 'ACTIVE'),    (1, 'C', 3, 'VIP', 'ACTIVE'),    (1, 'C', 4, 'VIP', 'ACTIVE'),    (1, 'C', 5, 'VIP', 'ACTIVE'),
(1, 'D', 1, 'COUPLE', 'ACTIVE'), (1, 'D', 2, 'COUPLE', 'ACTIVE'), (1, 'D', 3, 'COUPLE', 'ACTIVE'), (1, 'D', 4, 'COUPLE', 'ACTIVE'), (1, 'D', 5, 'COUPLE', 'ACTIVE');
GO
-- Theater 2 (Lotte Cinema Liễu Giai) - ids: 21 to 40
INSERT INTO seats (theater_id, seat_row, seat_number, type, status) VALUES
(2, 'A', 1, 'NORMAL', 'ACTIVE'), (2, 'A', 2, 'NORMAL', 'ACTIVE'), (2, 'A', 3, 'NORMAL', 'ACTIVE'), (2, 'A', 4, 'NORMAL', 'ACTIVE'), (2, 'A', 5, 'NORMAL', 'ACTIVE'),
(2, 'B', 1, 'NORMAL', 'ACTIVE'), (2, 'B', 2, 'NORMAL', 'ACTIVE'), (2, 'B', 3, 'NORMAL', 'ACTIVE'), (2, 'B', 4, 'NORMAL', 'ACTIVE'), (2, 'B', 5, 'NORMAL', 'ACTIVE'),
(2, 'C', 1, 'VIP', 'ACTIVE'),    (2, 'C', 2, 'VIP', 'ACTIVE'),    (2, 'C', 3, 'VIP', 'ACTIVE'),    (2, 'C', 4, 'VIP', 'ACTIVE'),    (2, 'C', 5, 'VIP', 'ACTIVE'),
(2, 'D', 1, 'COUPLE', 'ACTIVE'), (2, 'D', 2, 'COUPLE', 'ACTIVE'), (2, 'D', 3, 'COUPLE', 'ACTIVE'), (2, 'D', 4, 'COUPLE', 'ACTIVE'), (2, 'D', 5, 'COUPLE', 'ACTIVE');
GO
-- Theater 3 (BHD Star Phạm Ngọc Thạch) - ids: 41 to 60
INSERT INTO seats (theater_id, seat_row, seat_number, type, status) VALUES
(3, 'A', 1, 'NORMAL', 'ACTIVE'), (3, 'A', 2, 'NORMAL', 'ACTIVE'), (3, 'A', 3, 'NORMAL', 'ACTIVE'), (3, 'A', 4, 'NORMAL', 'ACTIVE'), (3, 'A', 5, 'NORMAL', 'ACTIVE'),
(3, 'B', 1, 'NORMAL', 'ACTIVE'), (3, 'B', 2, 'NORMAL', 'ACTIVE'), (3, 'B', 3, 'NORMAL', 'ACTIVE'), (3, 'B', 4, 'NORMAL', 'ACTIVE'), (3, 'B', 5, 'NORMAL', 'ACTIVE'),
(3, 'C', 1, 'VIP', 'ACTIVE'),    (3, 'C', 2, 'VIP', 'ACTIVE'),    (3, 'C', 3, 'VIP', 'ACTIVE'),    (3, 'C', 4, 'VIP', 'ACTIVE'),    (3, 'C', 5, 'VIP', 'ACTIVE'),
(3, 'D', 1, 'COUPLE', 'ACTIVE'), (3, 'D', 2, 'COUPLE', 'ACTIVE'), (3, 'D', 3, 'COUPLE', 'ACTIVE'), (3, 'D', 4, 'COUPLE', 'ACTIVE'), (3, 'D', 5, 'COUPLE', 'ACTIVE');
GO
-- 6. INSERT MOVIES
INSERT INTO movies (title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES
(N'Avengers: Doomsday', N'Phim siêu anh hùng hấp dẫn nhất vũ trụ điện ảnh Marvel.', 150, 'Action, Sci-Fi', '/images/posters/avengers-doomsday.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-05-01', 'NOW_SHOWING', 4.5, 2), -- id: 1
(N'Lật Mặt 8', N'Phim gia đình, hài hước, kịch tính của đạo diễn Lý Hải.', 120, 'Comedy, Drama', '/images/posters/lat-mat-8.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-04-20', 'NOW_SHOWING', 4.8, 1), -- id: 2
(N'Zootopia 2', N'Hành trình phá án hài hước của cảnh sát thỏ và cáo.', 105, 'Animation, Family', '/images/posters/zootopia-2.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-08-15', 'COMING_SOON', 0.0, 0), -- id: 3
(N'Thám tử lừng danh Conan: Movie 29', N'Vụ án mạng bí ẩn tại hòn đảo hoang dã.', 110, 'Anime, Mystery', '/images/posters/conan-29.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-07-10', 'NOW_SHOWING', 4.0, 1), -- id: 4
(N'Deadpool & Wolverine', N'Cặp đôi lầy lội nhất vũ trụ điện ảnh Marvel hợp sức.', 127, 'Action, Comedy', '/images/posters/deadpool-wolverine.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-07-01', 'NOW_SHOWING', 4.7, 1), -- id: 5
(N'Avatar 3: Fire and Ash', N'Cuộc chiến sinh tồn mới của hành tinh Pandora với bộ tộc tro tàn.', 165, 'Action, Sci-Fi', '/images/posters/avatar-3.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-12-18', 'COMING_SOON', 0.0, 0), -- id: 6
(N'Spider-Man: Beyond the Spider-Verse', N'Miles Morales phải đối mặt với Spot và định mệnh của đa vũ trụ.', 140, 'Animation, Action', '/images/posters/spider-man-multiverse.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-06-15', 'NOW_SHOWING', 4.9, 1), -- id: 7
(N'Despicable Me 5', N'Gru và gia đình cùng các Minions tinh nghịch chống lại ác nhân mới.', 95, 'Animation, Comedy', '/images/posters/despicable-me-5.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-07-05', 'NOW_SHOWING', 4.3, 1), -- id: 8
(N'Dune: Part Three', N'Sự trỗi dậy của Paul Atreides trong việc dẫn dắt quân đoàn Arrakis.', 160, 'Adventure, Sci-Fi', '/images/posters/dune-3.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-11-20', 'COMING_SOON', 0.0, 0), -- id: 9
(N'Inside Out 3', N'Các cảm xúc mới xuất hiện khi Riley chính thức bước vào tuổi trưởng thành.', 100, 'Animation, Comedy', '/images/posters/inside-out-3.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-06-25', 'NOW_SHOWING', 4.6, 1), -- id: 10
(N'Đất Rừng Phương Nam: Phần 2', N'Hành trình tiếp theo của bé An tìm cha giữa miền Tây Nam Bộ.', 115, 'Drama, Adventure', '/images/posters/dat-rung-2.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-05-15', 'NOW_SHOWING', 4.2, 0), -- id: 11
(N'Mai', N'Câu chuyện tình yêu đầy trăn trở và cảm xúc của Mai và Dương.', 130, 'Romance, Drama', '/images/posters/mai.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-02-10', 'ENDED', 4.5, 1); -- id: 12
GO

-- 7. INSERT SHOWTIMES (Dates set around 2026-07-19)
INSERT INTO showtimes (movie_id, theater_id, start_time, end_time, price, status) VALUES
(1, 1, '2026-07-19 14:00:00', '2026-07-19 16:30:00', 90000.00, 'OPEN'), -- id: 1 (Avengers - T1)
(1, 1, '2026-07-19 19:00:00', '2026-07-19 21:30:00', 95000.00, 'OPEN'), -- id: 2 (Avengers - T1)
(2, 2, '2026-07-19 15:00:00', '2026-07-19 17:00:00', 75000.00, 'OPEN'), -- id: 3 (Lật Mặt 8 - T2)
(2, 2, '2026-07-19 20:00:00', '2026-07-19 22:00:00', 80000.00, 'OPEN'), -- id: 4 (Lật Mặt 8 - T2)
(4, 3, '2026-07-20 10:00:00', '2026-07-20 11:50:00', 70000.00, 'OPEN'), -- id: 5 (Conan - T3)
(5, 3, '2026-07-19 18:00:00', '2026-07-19 20:07:00', 90000.00, 'OPEN'), -- id: 6 (Deadpool - T3)
(5, 3, '2026-07-20 21:00:00', '2026-07-20 23:07:00', 95000.00, 'OPEN'), -- id: 7 (Deadpool - T3)
(7, 1, '2026-07-20 13:00:00', '2026-07-20 15:20:00', 90000.00, 'OPEN'), -- id: 8 (Spider-Man - T1)
(7, 2, '2026-07-20 18:00:00', '2026-07-20 20:20:00', 95000.00, 'OPEN'), -- id: 9 (Spider-Man - T2)
(8, 3, '2026-07-19 14:00:00', '2026-07-19 15:35:00', 80000.00, 'OPEN'), -- id: 10 (Despicable Me 5 - T3)
(8, 1, '2026-07-21 16:00:00', '2026-07-21 17:35:00', 85000.00, 'OPEN'), -- id: 11 (Despicable Me 5 - T1)
(10, 2, '2026-07-19 16:30:00', '2026-07-19 18:10:00', 80000.00, 'OPEN'), -- id: 12 (Inside Out 3 - T2)
(10, 3, '2026-07-21 19:30:00', '2026-07-21 21:10:00', 85000.00, 'OPEN'), -- id: 13 (Inside Out 3 - T3)
(11, 1, '2026-07-20 20:00:00', '2026-07-20 22:00:00', 75000.00, 'OPEN'); -- id: 14 (Đất Rừng - T1)
GO

-- 8. INSERT FOOD & BEVERAGES
INSERT INTO food_beverages (name, price, description, status) VALUES
(N'Bắp ngọt lớn', 55000.00, N'Bắp rang vị ngọt truyền thống thơm lừng, size L', 'ACTIVE'), -- id: 1
(N'Bắp phô mai lớn', 65000.00, N'Bắp rang lắc bột phô mai mặn ngọt đậm đà, size L', 'ACTIVE'), -- id: 2
(N'Bắp caramel lớn', 65000.00, N'Bắp rang áo đường caramel ngọt béo ngậy, size L', 'ACTIVE'), -- id: 3
(N'Coca Cola 32oz', 39000.00, N'Nước ngọt có ga giải khát mát lạnh, size L', 'ACTIVE'), -- id: 4
(N'Pepsi 32oz', 39000.00, N'Nước ngọt Pepsi mát lạnh sảng khoái, size L', 'ACTIVE'), -- id: 5
(N'Nước suối Aquafina', 20000.00, N'Nước suối tinh khiết đóng chai 500ml', 'ACTIVE'), -- id: 6
(N'Combo Đơn', 85000.00, N'1 Bắp ngọt lớn + 1 Coca Cola lớn', 'ACTIVE'), -- id: 7
(N'Combo Đôi', 125000.00, N'1 Bắp ngọt lớn + 2 Coca Cola lớn', 'ACTIVE'); -- id: 8
GO

-- 9. INSERT BOOKINGS
-- Booking 1: CONFIRMED + CHECKED IN (Customer 1, Showtime 2, 2 seats A1, A2 @ 95000 = 190,000đ)
-- User id: 4, Showtime id: 2, Confirmed by: 1, Validated by: 2 (staff01)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by, validated_at, validated_by) VALUES
(4, 2, 190000.00, '2026-07-19 10:00:00', 'CONFIRMED', 'TCK-1907-0001', N'Khách đã thanh toán chuyển khoản VCB', '2026-07-19 10:05:00', '2026-07-19 10:15:00', 1, '2026-07-19 18:45:00', 2); -- id: 1
GO

-- Booking 2: AWAITING_CONFIRM (Customer 2, Showtime 2, 2 seats B1, B2 @ 95000 = 190,000đ + 1 Combo Đơn @ 85,000đ = 275,000đ)
-- User id: 5, Showtime id: 2
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at) VALUES
(5, 2, 275000.00, '2026-07-19 11:10:00', 'AWAITING_CONFIRM', 'TCK-1907-0002', N'Đã chuyển khoản Techcombank, mã GD Tech-889912', '2026-07-19 11:15:00'); -- id: 2
GO

-- Booking 3: PENDING (Customer 3, Showtime 4, 1 VIP seat C1 @ 80000đ = 80,000đ)
-- User id: 6, Showtime id: 4
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES
(6, 4, 80000.00, '2026-07-19 11:20:00', 'PENDING', 'TCK-1907-0003'); -- id: 3
GO

-- Booking 4: CANCELLED (Customer 4, Showtime 4, 2 VIP seats C2, C3 @ 80000 = 160,000đ)
-- User id: 7, Showtime id: 4
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES
(7, 4, 160000.00, '2026-07-19 09:00:00', 'CANCELLED', 'TCK-1907-0004'); -- id: 4
GO

-- Booking 5: CONFIRMED + NOT CHECKED IN YET (Customer 5, Showtime 6, 2 Couple seats D1, D2 @ 90000 = 180,000đ + 1 Combo Đôi @ 125,000đ = 305,000đ)
-- User id: 8, Showtime id: 6, Confirmed by: 1
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(8, 6, 305000.00, '2026-07-19 10:30:00', 'CONFIRMED', 'TCK-1907-0005', N'Thanh toán chuyển khoản MB Bank', '2026-07-19 10:35:00', '2026-07-19 10:45:00', 1); -- id: 5

-- Booking 6: CONFIRMED (Customer 1, Showtime 8, seat C2 @ 90,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(4, 8, 90000.00, '2026-07-19 12:00:00', 'CONFIRMED', 'TCK-1907-0006', N'Đã thanh toán qua MoMo', '2026-07-19 12:05:00', '2026-07-19 12:10:00', 1);

-- Booking 7: CONFIRMED + CHECKED IN (Customer 2, Showtime 9, seats A3, A4 @ 95000 = 190,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by, validated_at, validated_by) VALUES
(5, 9, 190000.00, '2026-07-19 13:00:00', 'CONFIRMED', 'TCK-1907-0007', N'Chuyển khoản BIDV', '2026-07-19 13:02:00', '2026-07-19 13:10:00', 1, '2026-07-20 18:15:00', 2);

-- Booking 8: CONFIRMED (Customer 3, Showtime 10, seats B3, B4, B5 @ 80000 = 240,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(6, 10, 240000.00, '2026-07-19 14:00:00', 'CONFIRMED', 'TCK-1907-0008', N'Chuyển khoản AgriBank', '2026-07-19 14:05:00', '2026-07-19 14:15:00', 1);

-- Booking 9: AWAITING_CONFIRM (Customer 4, Showtime 11, seats C3, C4 @ 85000 = 170,000đ + Combo Đơn @ 85,000đ = 255,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at) VALUES
(7, 11, 255000.00, '2026-07-19 15:00:00', 'AWAITING_CONFIRM', 'TCK-1907-0009', N'Đã chuyển tiền, GD: 887126', '2026-07-19 15:05:00');

-- Booking 10: CONFIRMED + CHECKED IN (Customer 5, Showtime 12, seat A1 @ 80,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by, validated_at, validated_by) VALUES
(8, 12, 80000.00, '2026-07-19 15:30:00', 'CONFIRMED', 'TCK-1907-0010', N'Đã thanh toán MoMo', '2026-07-19 15:32:00', '2026-07-19 15:40:00', 1, '2026-07-19 16:35:00', 3);

-- Booking 11: CONFIRMED (Customer 1, Showtime 13, seats C1, C2 @ 85000 = 170,000đ + Combo Đôi @ 125000 = 295,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(4, 13, 295000.00, '2026-07-19 16:00:00', 'CONFIRMED', 'TCK-1907-0011', N'Đã ck VCB', '2026-07-19 16:02:00', '2026-07-19 16:10:00', 1);

-- Booking 12: PENDING (Customer 2, Showtime 14, seats B1, B2 @ 75000 = 150,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES
(5, 14, 150000.00, '2026-07-19 16:30:00', 'PENDING', 'TCK-1907-0012');

-- Booking 13: CANCELLED (Customer 3, Showtime 8, seats D1, D2 @ 90000 = 180,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES
(6, 8, 180000.00, '2026-07-19 08:30:00', 'CANCELLED', 'TCK-1907-0013');

-- Booking 14: CONFIRMED (Customer 4, Showtime 3, seat C3 @ 75,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(7, 3, 75000.00, '2026-07-19 11:30:00', 'CONFIRMED', 'TCK-1907-0014', N'Chuyển khoản Vietinbank', '2026-07-19 11:35:00', '2026-07-19 11:45:00', 1);

-- Booking 15: AWAITING_CONFIRM (Customer 5, Showtime 5, seats A4, A5 @ 70000 = 140,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at) VALUES
(8, 5, 140000.00, '2026-07-19 17:00:00', 'AWAITING_CONFIRM', 'TCK-1907-0015', N'Đã chuyển khoản thành công', '2026-07-19 17:05:00');

-- Booking 16: CONFIRMED (Customer 1, Showtime 6, seat B1 @ 90,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(4, 6, 90000.00, '2026-07-19 12:45:00', 'CONFIRMED', 'TCK-1907-0016', N'Đã chuyển khoản Techcombank', '2026-07-19 12:48:00', '2026-07-19 12:55:00', 1);

-- Booking 17: CONFIRMED (Customer 2, Showtime 7, seats C1, C2 @ 95000 = 190,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(5, 7, 190000.00, '2026-07-19 13:45:00', 'CONFIRMED', 'TCK-1907-0017', N'Thanh toán qua ZaloPay', '2026-07-19 13:48:00', '2026-07-19 13:55:00', 1);

-- Booking 18: CONFIRMED + CHECKED IN (Customer 3, Showtime 1, seat B3 @ 90,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by, validated_at, validated_by) VALUES
(6, 1, 90000.00, '2026-07-19 09:30:00', 'CONFIRMED', 'TCK-1907-0018', N'Đã thanh toán MoMo', '2026-07-19 09:32:00', '2026-07-19 09:40:00', 1, '2026-07-19 13:50:00', 2);

-- Booking 19: CONFIRMED (Customer 4, Showtime 2, seats C4, C5 @ 95000 = 190,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES
(7, 2, 190000.00, '2026-07-19 14:15:00', 'CONFIRMED', 'TCK-1907-0019', N'Đã chuyển khoản Vietcombank', '2026-07-19 14:18:00', '2026-07-19 14:25:00', 1);

-- Booking 20: PENDING (Customer 5, Showtime 3, seat B5 @ 75,000đ)
INSERT INTO bookings (user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES
(8, 3, 75000.00, '2026-07-19 18:00:00', 'PENDING', 'TCK-1907-0020');
GO

-- 10. INSERT BOOKING SEATS
-- Booking 1 seats: A1, A2 in Theater 1 (ids: 1, 2)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES
(1, 2, 1, 95000.00),
(1, 2, 2, 95000.00);
GO

-- Booking 2 seats: B1, B2 in Theater 1 (ids: 6, 7)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES
(2, 2, 6, 95000.00),
(2, 2, 7, 95000.00);
GO

-- Booking 3 seats: C1 in Theater 2 (id: 31 = Theater 2, Row C, Seat 1)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES
(3, 4, 31, 80000.00);
GO

-- Booking 4 seats: C2, C3 in Theater 2 (ids: 32, 33 = Theater 2, Row C, Seats 2, 3)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES
(4, 4, 32, 80000.00),
(4, 4, 33, 80000.00);
GO

-- Booking 5 seats: D1, D2 in Theater 3 (ids: 56, 57 = Theater 3, Row D, Seats 1, 2)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES
(5, 6, 56, 90000.00),
(5, 6, 57, 90000.00);

-- Booking 6: seat C2 (seat_id: 12)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (6, 8, 12, 90000.00);

-- Booking 7: seats A3, A4 (seat_ids: 23, 24)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (7, 9, 23, 95000.00), (7, 9, 24, 95000.00);

-- Booking 8: seats B3, B4, B5 (seat_ids: 48, 49, 50)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (8, 10, 48, 80000.00), (8, 10, 49, 80000.00), (8, 10, 50, 80000.00);

-- Booking 9: seats C3, C4 (seat_ids: 13, 14)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (9, 11, 13, 85000.00), (9, 11, 14, 85000.00);

-- Booking 10: seat A1 (seat_id: 21)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (10, 12, 21, 80000.00);

-- Booking 11: seats C1, C2 (seat_ids: 51, 52)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (11, 13, 51, 85000.00), (11, 13, 52, 85000.00);

-- Booking 12: seats B1, B2 (seat_ids: 6, 7)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (12, 14, 6, 75000.00), (12, 14, 7, 75000.00);

-- Booking 13: seats D1, D2 (seat_ids: 16, 17)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (13, 8, 16, 90000.00), (13, 8, 17, 90000.00);

-- Booking 14: seat C3 (seat_id: 33)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (14, 3, 33, 75000.00);

-- Booking 15: seats A4, A5 (seat_ids: 44, 45)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (15, 5, 44, 70000.00), (15, 5, 45, 70000.00);

-- Booking 16: seat B1 (seat_id: 46)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (16, 6, 46, 90000.00);

-- Booking 17: seats C1, C2 (seat_ids: 51, 52)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (17, 7, 51, 95000.00), (17, 7, 52, 95000.00);

-- Booking 18: seat B3 (seat_id: 8)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (18, 1, 8, 90000.00);

-- Booking 19: seats C4, C5 (seat_ids: 14, 15)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (19, 2, 14, 95000.00), (19, 2, 15, 95000.00);

-- Booking 20: seat B5 (seat_id: 30)
INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (20, 3, 30, 75000.00);
GO

-- 11. INSERT BOOKING FOODS
-- Booking 2 food order: 1 Combo Đơn (id: 7)
INSERT INTO booking_foods (booking_id, food_beverage_id, quantity, price) VALUES
(2, 7, 1, 85000.00);
GO

-- Booking 5 food order: 1 Combo Đôi (id: 8)
INSERT INTO booking_foods (booking_id, food_beverage_id, quantity, price) VALUES
(5, 8, 1, 125000.00);

-- Booking 9: 1 Combo Đơn (id: 7) @ 85,000đ
INSERT INTO booking_foods (booking_id, food_beverage_id, quantity, price) VALUES (9, 7, 1, 85000.00);

-- Booking 11: 1 Combo Đôi (id: 8) @ 125,000đ
INSERT INTO booking_foods (booking_id, food_beverage_id, quantity, price) VALUES (11, 8, 1, 125000.00);
GO

-- 12. INSERT REVIEWS
INSERT INTO reviews (user_id, movie_id, rating, comment) VALUES
(4, 1, 5, N'Phim đỉnh cao, kỹ xảo hoành tráng, các nhân vật phản diện quá xuất sắc!'),
(5, 1, 4, N'Nội dung lôi cuốn kịch tính từ đầu đến cuối, nhạc phim rất hay.'),
(6, 2, 5, N'Lật Mặt 8 quá tuyệt vời! Rất hài hước nhưng cũng ngập tràn cảm xúc gia đình.'),
(4, 4, 4, N'Vụ án hóc búa, Conan thắt nút mở nút cực kì logic.'),
(5, 5, 5, N'Cực kì bựa và giải trí! Sự kết hợp hoàn hảo giữa Deadpool và Wolverine.');
GO

