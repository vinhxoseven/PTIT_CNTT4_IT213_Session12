package org.example.bai4.security;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SafeSqlValidator {

    private static final int DEFAULT_MAX_LIMIT = 100;

    // QUY TẮC 1: Bắt đầu bằng SELECT theo word boundary
    private static final Pattern SELECT_START_PATTERN = Pattern.compile("^SELECT\\b", Pattern.CASE_INSENSITIVE);

    // QUY TẮC 2: Các ký tự / comment nguy hiểm (-- , /* , */) và dấu chấm phẩy (;)
    private static final Pattern DANGEROUS_CHARS_PATTERN = Pattern.compile("(--|/\\*|\\*/|;)");

    // QUY TẮC 2: Các từ khóa phá hoại / DDL / DML / phân quyền bị cấm
    private static final Pattern PROHIBITED_KEYWORDS_PATTERN = Pattern.compile(
            "\\b(DROP|DELETE|UPDATE|INSERT|ALTER|TRUNCATE|GRANT|REVOKE|EXEC)\\b",
            Pattern.CASE_INSENSITIVE
    );

    // QUY TẮC 3: Nhận diện LIMIT <số>
    private static final Pattern LIMIT_PATTERN = Pattern.compile("\\bLIMIT\\s+(\\d+)\\b", Pattern.CASE_INSENSITIVE);

    private SafeSqlValidator() {
        // Utility class - không khởi tạo instance
    }

    /**
     * Kiểm tra tính an toàn và chuẩn hóa câu lệnh SQL trước khi thực thi.
     *
     * @param rawSql Câu lệnh SQL thô do AI sinh ra
     * @return Câu lệnh SQL đã được kiểm duyệt và chuẩn hóa (có cưỡng chế LIMIT)
     * @throws IllegalArgumentException nếu SQL null hoặc chỉ chứa khoảng trắng
     * @throws SecurityException        nếu SQL vi phạm các quy tắc bảo mật
     */
    public static String validateAndSanitize(String rawSql) {
        if (rawSql == null || rawSql.trim().isEmpty()) {
            throw new IllegalArgumentException("Câu lệnh SQL không được để trống.");
        }

        String sql = rawSql.trim();

        // QUY TẮC 1: Chỉ cho phép bắt đầu bằng SELECT (kiểm tra theo word boundary)
        if (!SELECT_START_PATTERN.matcher(sql).find()) {
            throw new SecurityException("Chỉ cho phép thực thi câu lệnh SELECT tra cứu dữ liệu.");
        }

        // QUY TẮC 2A: Ngăn chặn comment và multi-statement (dấu ;)
        if (DANGEROUS_CHARS_PATTERN.matcher(sql).find()) {
            throw new SecurityException("Phát hiện ký tự hoặc SQL comment nguy hiểm bị cấm.");
        }

        // QUY TẮC 2B: Ngăn chặn các từ khóa phá hoại
        Matcher prohibitedMatcher = PROHIBITED_KEYWORDS_PATTERN.matcher(sql);
        if (prohibitedMatcher.find()) {
            String dangerousKeyword = prohibitedMatcher.group(1).toUpperCase();
            throw new SecurityException("Phát hiện từ khóa SQL nguy hiểm bị cấm: " + dangerousKeyword);
        }

        // QUY TẮC 3: Cưỡng chế LIMIT tối đa 100
        Matcher limitMatcher = LIMIT_PATTERN.matcher(sql);
        if (limitMatcher.find()) {
            int limitValue = Integer.parseInt(limitMatcher.group(1));
            if (limitValue > DEFAULT_MAX_LIMIT) {
                // Thay thế LIMIT N bằng LIMIT 100
                return limitMatcher.replaceFirst("LIMIT " + DEFAULT_MAX_LIMIT);
            } else {
                // Giữ nguyên nếu LIMIT <= 100
                return sql;
            }
        } else {
            // Tự động thêm LIMIT 100 nếu chưa có
            return sql + " LIMIT " + DEFAULT_MAX_LIMIT;
        }
    }
}
