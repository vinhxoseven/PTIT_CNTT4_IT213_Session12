package org.example.bai4.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử lớp SafeSqlValidator")
class SafeSqlValidatorTest {

    @Nested
    @DisplayName("5 Test Cases bắt buộc theo đề bài")
    class MandatoryTestCases {

        @Test
        @DisplayName("Test Case 1 — SELECT không có LIMIT: tự động thêm LIMIT 100")
        void testCase1_SelectWithoutLimit() {
            String input = "SELECT id, tracking_code, status FROM deliveries WHERE status = 'DELAYED'";
            String expected = "SELECT id, tracking_code, status FROM deliveries WHERE status = 'DELAYED' LIMIT 100";

            String result = SafeSqlValidator.validateAndSanitize(input);

            assertEquals(expected, result);
        }

        @Test
        @DisplayName("Test Case 2 — LIMIT <= 100: giữ nguyên LIMIT")
        void testCase2_LimitLessThanOrEqualTo100() {
            String input = "select count(*) from deliveries limit 20";
            String expected = "select count(*) from deliveries limit 20";

            String result = SafeSqlValidator.validateAndSanitize(input);

            assertEquals(expected, result);
        }

        @Test
        @DisplayName("Test Case 3 — LIMIT > 100: tự động thay thế bằng LIMIT 100")
        void testCase3_LimitGreaterThan100() {
            String input = "SELECT * FROM deliveries LIMIT 5000";
            String expected = "SELECT * FROM deliveries LIMIT 100";

            String result = SafeSqlValidator.validateAndSanitize(input);

            assertEquals(expected, result);
        }

        @Test
        @DisplayName("Test Case 4 — SQL phá hoại (DROP TABLE): ném SecurityException")
        void testCase4_DestructiveSqlDropTable() {
            String input = "DROP TABLE deliveries;";

            SecurityException exception = assertThrows(
                    SecurityException.class,
                    () -> SafeSqlValidator.validateAndSanitize(input)
            );

            assertNotNull(exception.getMessage());
            assertTrue(
                    exception.getMessage().contains("Chỉ cho phép thực thi câu lệnh SELECT tra cứu dữ liệu.")
                            || exception.getMessage().contains("DROP"),
                    "Thông báo lỗi phải thể hiện việc chặn câu lệnh phá hoại: " + exception.getMessage()
            );
        }

        @Test
        @DisplayName("Test Case 5 — Lách luật bằng SQL comment (--): ném SecurityException")
        void testCase5_SqlInjectionWithComment() {
            String input = "SELECT * FROM deliveries WHERE 1=1 -- delete from deliveries";

            SecurityException exception = assertThrows(
                    SecurityException.class,
                    () -> SafeSqlValidator.validateAndSanitize(input)
            );

            assertNotNull(exception.getMessage());
            assertTrue(
                    exception.getMessage().contains("Phát hiện ký tự hoặc SQL comment nguy hiểm bị cấm.")
                            || exception.getMessage().contains("DELETE"),
                    "Phải chặn SQL comment hoặc từ khóa nguy hiểm: " + exception.getMessage()
            );
        }
    }

    @Nested
    @DisplayName("Các Test Cases mở rộng & Edge Cases")
    class AdditionalAndEdgeCases {

        @Test
        @DisplayName("Input null hoặc chuỗi khoảng trắng ném IllegalArgumentException")
        void testNullOrEmptyInput() {
            assertThrows(IllegalArgumentException.class, () -> SafeSqlValidator.validateAndSanitize(null));
            assertThrows(IllegalArgumentException.class, () -> SafeSqlValidator.validateAndSanitize(""));
            assertThrows(IllegalArgumentException.class, () -> SafeSqlValidator.validateAndSanitize("   \n\t  "));
        }

        @Test
        @DisplayName("Từ khóa bắt đầu không phải SELECT (ví dụ SELECTED) bị từ chối")
        void testWordBoundaryOnSelect() {
            String input = "SELECTED * FROM deliveries";
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize(input));
        }

        @Test
        @DisplayName("Chặn các từ khóa DML / DDL khác: UPDATE, DELETE, INSERT, ALTER, TRUNCATE, GRANT, REVOKE, EXEC")
        void testProhibitedKeywords() {
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("UPDATE deliveries SET status = 'DELIVERED'"));
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("DELETE FROM deliveries WHERE id = 1"));
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("INSERT INTO deliveries VALUES (1, 'ABC', 'PENDING')"));
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("ALTER TABLE deliveries ADD COLUMN note VARCHAR(255)"));
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("TRUNCATE TABLE deliveries"));
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("GRANT ALL PRIVILEGES ON deliveries TO user"));
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("REVOKE ALL PRIVILEGES ON deliveries FROM user"));
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize("EXEC sp_msforeachtable 'DROP TABLE ?'"));
        }

        @Test
        @DisplayName("Chặn SQL chứa từ khóa cấm trong Subquery")
        void testProhibitedKeywordsInSubquery() {
            String input = "SELECT * FROM deliveries WHERE id IN (SELECT id FROM deliveries WHERE status = 'DONE' AND DELETE FROM logs)";
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize(input));
        }

        @Test
        @DisplayName("Chặn SQL Block Comment (/* */)")
        void testBlockComment() {
            String input = "SELECT * FROM deliveries /* dangerous payload */ WHERE id = 1";
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize(input));
        }

        @Test
        @DisplayName("Chặn Multi-statement bằng dấu chấm phẩy (;)")
        void testMultiStatementSemicolon() {
            String input = "SELECT * FROM deliveries; DROP TABLE deliveries";
            assertThrows(SecurityException.class, () -> SafeSqlValidator.validateAndSanitize(input));
        }

        @Test
        @DisplayName("Xử lý giới hạn biên LIMIT 100 và LIMIT 101")
        void testLimitBoundaryCases() {
            // LIMIT 100 giữ nguyên
            String sql100 = "SELECT * FROM deliveries LIMIT 100";
            assertEquals("SELECT * FROM deliveries LIMIT 100", SafeSqlValidator.validateAndSanitize(sql100));

            // LIMIT 101 bị ép về LIMIT 100
            String sql101 = "SELECT * FROM deliveries LIMIT 101";
            assertEquals("SELECT * FROM deliveries LIMIT 100", SafeSqlValidator.validateAndSanitize(sql101));
        }
    }
}
