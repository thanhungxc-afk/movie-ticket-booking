package com.cinema.movieticket.config;

import com.cinema.movieticket.entity.Role;
import com.cinema.movieticket.entity.User;
import com.cinema.movieticket.entity.FoodBeverage;
import com.cinema.movieticket.repository.RoleRepository;
import com.cinema.movieticket.repository.UserRepository;
import com.cinema.movieticket.repository.FoodBeverageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.io.IOException;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final FoodBeverageRepository foodBeverageRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) throws Exception {
        // Fix existing poster URLs that are missing leading slashes
        try {
            jdbcTemplate.execute("UPDATE movies SET poster_url = '/' + poster_url WHERE poster_url NOT LIKE '/%' AND poster_url NOT LIKE 'http%' AND poster_url IS NOT NULL");
        } catch (Exception e) {
            System.err.println("Error updating existing poster URLs: " + e.getMessage());
        }

        // Shift bookings dates dynamically to match "today" so the test dashboard shows revenue and check-ins
        try {
            jdbcTemplate.execute("UPDATE bookings SET " +
                    "booking_time = DATEADD(day, DATEDIFF(day, booking_time, GETDATE()), booking_time), " +
                    "paid_at = DATEADD(day, DATEDIFF(day, paid_at, GETDATE()), paid_at), " +
                    "confirmed_at = DATEADD(day, DATEDIFF(day, confirmed_at, GETDATE()), confirmed_at), " +
                    "validated_at = DATEADD(day, DATEDIFF(day, validated_at, GETDATE()), validated_at)");
            System.out.println("Dynamically shifted bookings date to today.");
        } catch (Exception e) {
            System.err.println("Error shifting bookings date: " + e.getMessage());
        }

        // Sync static poster files from src to target in dev mode so Tomcat can serve them immediately
        try {
            Path srcDir = Paths.get("src/main/resources/static/images/posters").toAbsolutePath().normalize();
            Path destDir = Paths.get("target/classes/static/images/posters").toAbsolutePath().normalize();
            if (Files.exists(srcDir) && Files.exists(destDir)) {
                try (var stream = Files.list(srcDir)) {
                    stream.forEach(file -> {
                        try {
                            Path targetFile = destDir.resolve(file.getFileName());
                            if (!Files.exists(targetFile)) {
                                Files.copy(file, targetFile, StandardCopyOption.REPLACE_EXISTING);
                                System.out.println("Synced missing poster: " + file.getFileName());
                            }
                        } catch (IOException e) {
                            // ignore copy errors
                        }
                    });
                }
            }
        } catch (Exception e) {
            System.err.println("Error syncing poster directories: " + e.getMessage());
        }

        // Init Roles individually if not present
        if (roleRepository.findByName("ROLE_ADMIN").isEmpty()) {
            roleRepository.save(Role.builder().name("ROLE_ADMIN").build());
        }
        if (roleRepository.findByName("ROLE_STAFF").isEmpty()) {
            roleRepository.save(Role.builder().name("ROLE_STAFF").build());
        }
        if (roleRepository.findByName("ROLE_CUSTOMER").isEmpty()) {
            roleRepository.save(Role.builder().name("ROLE_CUSTOMER").build());
        }

        // Init Admin User
        Role adminRole = roleRepository.findByName("ROLE_ADMIN").orElseThrow();
        User admin = userRepository.findByUsername("admin").orElse(new User());
        admin.setUsername("admin");
        admin.setPassword(passwordEncoder.encode("123"));
        admin.setFullName("Quản trị viên");
        admin.setEmail("admin@gmail.com");
        admin.setStatus("ACTIVE");
        admin.setRoles(Collections.singleton(adminRole));
        userRepository.save(admin);

        // Init Staff User
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseThrow();
        User staff = userRepository.findByUsername("staff").orElse(new User());
        staff.setUsername("staff");
        staff.setPassword(passwordEncoder.encode("123"));
        staff.setFullName("Nhân viên bán vé");
        staff.setEmail("staff@gmail.com");
        staff.setStatus("ACTIVE");
        staff.setRoles(Collections.singleton(staffRole));
        userRepository.save(staff);

        // Init Food & Beverage
        if (foodBeverageRepository.count() == 0) {
            foodBeverageRepository.save(FoodBeverage.builder()
                    .name("Bắp ngọt lớn")
                    .price(new java.math.BigDecimal("55000"))
                    .description("Bắp rang vị ngọt truyền thống thơm lừng, size L")
                    .status("ACTIVE")
                    .build());            foodBeverageRepository.save(FoodBeverage.builder()
                    .name("Bắp phô mai lớn")
                    .price(new java.math.BigDecimal("65000"))
                    .description("Bắp rang lắc bột phô mai mặn ngọt đậm đà, size L")
                    .status("ACTIVE")
                    .build());
            foodBeverageRepository.save(FoodBeverage.builder()
                    .name("Coca Cola 32oz")
                    .price(new java.math.BigDecimal("39000"))
                    .description("Nước ngọt có ga giải khát mát lạnh, size L")
                    .status("ACTIVE")
                    .build());
            foodBeverageRepository.save(FoodBeverage.builder()
                    .name("Combo Đơn")
                    .price(new java.math.BigDecimal("85000"))
                    .description("1 Bắp ngọt lớn + 1 Coca Cola lớn")
                    .status("ACTIVE")
                    .build());
            foodBeverageRepository.save(FoodBeverage.builder()
                    .name("Combo Đôi")
                    .price(new java.math.BigDecimal("125000"))
                    .description("1 Bắp ngọt lớn + 2 Coca Cola lớn")
                    .status("ACTIVE")
                    .build());
        }

        // Seed extra test data if not already seeded
        try {
            Integer avatarCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM movies WHERE title = 'Avatar 3: Fire and Ash'", Integer.class);
            if (avatarCount != null && avatarCount == 0) {
                seedExtraTestData();
            }
        } catch (Exception e) {
            System.err.println("Error checking/seeding extra test data: " + e.getMessage());
        }
    }

    private void seedExtraTestData() {
        System.out.println("Seeding extra test data...");
        try {
            // Movies
            jdbcTemplate.execute("SET IDENTITY_INSERT movies ON");
            jdbcTemplate.execute("INSERT INTO movies (id, title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES (6, N'Avatar 3: Fire and Ash', N'Cuộc chiến sinh tồn mới của hành tinh Pandora với bộ tộc tro tàn.', 165, 'Action, Sci-Fi', '/images/posters/avatar-3.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-12-18', 'COMING_SOON', 0.0, 0)");
            jdbcTemplate.execute("INSERT INTO movies (id, title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES (7, N'Spider-Man: Beyond the Spider-Verse', N'Miles Morales phải đối mặt với Spot và định mệnh của đa vũ trụ.', 140, 'Animation, Action', '/images/posters/spider-man-multiverse.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-06-15', 'NOW_SHOWING', 4.9, 1)");
            jdbcTemplate.execute("INSERT INTO movies (id, title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES (8, N'Despicable Me 5', N'Gru và gia đình cùng các Minions tinh nghịch chống lại ác nhân mới.', 95, 'Animation, Comedy', '/images/posters/despicable-me-5.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-07-05', 'NOW_SHOWING', 4.3, 1)");
            jdbcTemplate.execute("INSERT INTO movies (id, title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES (9, N'Dune: Part Three', N'Sự trỗi dậy của Paul Atreides trong việc dẫn dắt quân đoàn Arrakis.', 160, 'Adventure, Sci-Fi', '/images/posters/dune-3.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-11-20', 'COMING_SOON', 0.0, 0)");
            jdbcTemplate.execute("INSERT INTO movies (id, title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES (10, N'Inside Out 3', N'Các cảm xúc mới xuất hiện khi Riley chính thức bước vào tuổi trưởng thành.', 100, 'Animation, Comedy', '/images/posters/inside-out-3.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-06-25', 'NOW_SHOWING', 4.6, 1)");
            jdbcTemplate.execute("INSERT INTO movies (id, title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES (11, N'Đất Rừng Phương Nam: Phần 2', N'Hành trình tiếp theo của bé An tìm cha giữa miền Tây Nam Bộ.', 115, 'Drama, Adventure', '/images/posters/dat-rung-2.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-05-15', 'NOW_SHOWING', 4.2, 0)");
            jdbcTemplate.execute("INSERT INTO movies (id, title, description, duration_minutes, genre, poster_url, trailer_url, release_date, status, avg_rating, review_count) VALUES (12, N'Mai', N'Câu chuyện tình yêu đầy trăn trở và cảm xúc của Mai và Dương.', 130, 'Romance, Drama', '/images/posters/mai.jpg', 'https://www.youtube.com/embed/dQw4w9WgXcQ', '2026-02-10', 'ENDED', 4.5, 1)");
            jdbcTemplate.execute("SET IDENTITY_INSERT movies OFF");

            // Showtimes
            jdbcTemplate.execute("SET IDENTITY_INSERT showtimes ON");
            jdbcTemplate.execute("INSERT INTO showtimes (id, movie_id, theater_id, start_time, end_time, price, status) VALUES (8, 7, 1, '2026-07-20 13:00:00', '2026-07-20 15:20:00', 90000.00, 'OPEN')");
            jdbcTemplate.execute("INSERT INTO showtimes (id, movie_id, theater_id, start_time, end_time, price, status) VALUES (9, 7, 2, '2026-07-20 18:00:00', '2026-07-20 20:20:00', 95000.00, 'OPEN')");
            jdbcTemplate.execute("INSERT INTO showtimes (id, movie_id, theater_id, start_time, end_time, price, status) VALUES (10, 8, 3, '2026-07-19 14:00:00', '2026-07-19 15:35:00', 80000.00, 'OPEN')");
            jdbcTemplate.execute("INSERT INTO showtimes (id, movie_id, theater_id, start_time, end_time, price, status) VALUES (11, 8, 1, '2026-07-21 16:00:00', '2026-07-21 17:35:00', 85000.00, 'OPEN')");
            jdbcTemplate.execute("INSERT INTO showtimes (id, movie_id, theater_id, start_time, end_time, price, status) VALUES (12, 10, 2, '2026-07-19 16:30:00', '2026-07-19 18:10:00', 80000.00, 'OPEN')");
            jdbcTemplate.execute("INSERT INTO showtimes (id, movie_id, theater_id, start_time, end_time, price, status) VALUES (13, 10, 3, '2026-07-21 19:30:00', '2026-07-21 21:10:00', 85000.00, 'OPEN')");
            jdbcTemplate.execute("INSERT INTO showtimes (id, movie_id, theater_id, start_time, end_time, price, status) VALUES (14, 11, 1, '2026-07-20 20:00:00', '2026-07-20 22:00:00', 75000.00, 'OPEN')");
            jdbcTemplate.execute("SET IDENTITY_INSERT showtimes OFF");

            // Bookings
            jdbcTemplate.execute("SET IDENTITY_INSERT bookings ON");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES (6, 4, 8, 90000.00, '2026-07-19 12:00:00', 'CONFIRMED', 'TCK-1907-0006', N'Đã thanh toán qua MoMo', '2026-07-19 12:05:00', '2026-07-19 12:10:00', 1)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by, validated_at, validated_by) VALUES (7, 5, 9, 190000.00, '2026-07-19 13:00:00', 'CONFIRMED', 'TCK-1907-0007', N'Chuyển khoản BIDV', '2026-07-19 13:02:00', '2026-07-19 13:10:00', 1, '2026-07-20 18:15:00', 2)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES (8, 6, 10, 240000.00, '2026-07-19 14:00:00', 'CONFIRMED', 'TCK-1907-0008', N'Chuyển khoản AgriBank', '2026-07-19 14:05:00', '2026-07-19 14:15:00', 1)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at) VALUES (9, 7, 11, 255000.00, '2026-07-19 15:00:00', 'AWAITING_CONFIRM', 'TCK-1907-0009', N'Đã chuyển tiền, GD: 887126', '2026-07-19 15:05:00')");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by, validated_at, validated_by) VALUES (10, 8, 12, 80000.00, '2026-07-19 15:30:00', 'CONFIRMED', 'TCK-1907-0010', N'Đã thanh toán MoMo', '2026-07-19 15:32:00', '2026-07-19 15:40:00', 1, '2026-07-19 16:35:00', 3)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES (11, 4, 13, 295000.00, '2026-07-19 16:00:00', 'CONFIRMED', 'TCK-1907-0011', N'Đã ck VCB', '2026-07-19 16:02:00', '2026-07-19 16:10:00', 1)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES (12, 5, 14, 150000.00, '2026-07-19 16:30:00', 'PENDING', 'TCK-1907-0012')");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES (13, 6, 8, 180000.00, '2026-07-19 08:30:00', 'CANCELLED', 'TCK-1907-0013')");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES (14, 7, 3, 75000.00, '2026-07-19 11:30:00', 'CONFIRMED', 'TCK-1907-0014', N'Chuyển khoản Vietinbank', '2026-07-19 11:35:00', '2026-07-19 11:45:00', 1)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at) VALUES (15, 8, 5, 140000.00, '2026-07-19 17:00:00', 'AWAITING_CONFIRM', 'TCK-1907-0015', N'Đã chuyển khoản thành công', '2026-07-19 17:05:00')");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES (16, 4, 6, 90000.00, '2026-07-19 12:45:00', 'CONFIRMED', 'TCK-1907-0016', N'Đã chuyển khoản Techcombank', '2026-07-19 12:48:00', '2026-07-19 12:55:00', 1)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES (17, 5, 7, 190000.00, '2026-07-19 13:45:00', 'CONFIRMED', 'TCK-1907-0017', N'Thanh toán qua ZaloPay', '2026-07-19 13:48:00', '2026-07-19 13:55:00', 1)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by, validated_at, validated_by) VALUES (18, 6, 1, 90000.00, '2026-07-19 09:30:00', 'CONFIRMED', 'TCK-1907-0018', N'Đã thanh toán MoMo', '2026-07-19 09:32:00', '2026-07-19 09:40:00', 1, '2026-07-19 13:50:00', 2)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code, payment_note, paid_at, confirmed_at, confirmed_by) VALUES (19, 7, 2, 190000.00, '2026-07-19 14:15:00', 'CONFIRMED', 'TCK-1907-0019', N'Đã chuyển khoản Vietcombank', '2026-07-19 14:18:00', '2026-07-19 14:25:00', 1)");
            jdbcTemplate.execute("INSERT INTO bookings (id, user_id, showtime_id, total_price, booking_time, status, ticket_code) VALUES (20, 8, 3, 75000.00, '2026-07-19 18:00:00', 'PENDING', 'TCK-1907-0020')");
            jdbcTemplate.execute("SET IDENTITY_INSERT bookings OFF");

            // Booking seats
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (6, 8, 12, 90000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (7, 9, 23, 95000.00), (7, 9, 24, 95000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (8, 10, 48, 80000.00), (8, 10, 49, 80000.00), (8, 10, 50, 80000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (9, 11, 13, 85000.00), (9, 11, 14, 85000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (10, 12, 21, 80000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (11, 13, 51, 85000.00), (11, 13, 52, 85000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (12, 14, 6, 75000.00), (12, 14, 7, 75000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (13, 8, 16, 90000.00), (13, 8, 17, 90000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (14, 3, 33, 75000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (15, 5, 44, 70000.00), (15, 5, 45, 70000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (16, 6, 46, 90000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (17, 7, 51, 95000.00), (17, 7, 52, 95000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (18, 1, 8, 90000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (19, 2, 14, 95000.00), (19, 2, 15, 95000.00)");
            jdbcTemplate.execute("INSERT INTO booking_seats (booking_id, showtime_id, seat_id, price) VALUES (20, 3, 30, 75000.00)");

            // Booking foods
            jdbcTemplate.execute("INSERT INTO booking_foods (booking_id, food_beverage_id, quantity, price) VALUES (9, 7, 1, 85000.00)");
            jdbcTemplate.execute("INSERT INTO booking_foods (booking_id, food_beverage_id, quantity, price) VALUES (11, 8, 1, 125000.00)");

            // Reviews
            jdbcTemplate.execute("INSERT INTO reviews (user_id, movie_id, rating, comment) VALUES (4, 7, 5, N'Đa vũ trụ nhện quá tuyệt vời, hoạt họa đỉnh cao không thể chê vào đâu được!')");
            jdbcTemplate.execute("INSERT INTO reviews (user_id, movie_id, rating, comment) VALUES (5, 8, 4, N'Minions dễ thương và hài hước như mọi khi, trẻ con cực kì thích.')");
            jdbcTemplate.execute("INSERT INTO reviews (user_id, movie_id, rating, comment) VALUES (8, 10, 5, N'Inside Out 3 chạm đến cảm xúc sâu thẳm, cực kì ý nghĩa cho lứa tuổi trưởng thành.')");
            jdbcTemplate.execute("INSERT INTO reviews (user_id, movie_id, rating, comment) VALUES (4, 12, 4, N'Phim Mai xúc động, dàn diễn viên diễn xuất rất tự nhiên và lấy nước mắt.')");

            System.out.println("Extra test data seeded successfully!");
        } catch (Exception ex) {
            System.err.println("Failed to seed extra test data: " + ex.getMessage());
        }
    }
}
