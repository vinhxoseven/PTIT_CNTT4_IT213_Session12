package org.example.bai4.tool;

import org.example.bai4.security.SafeSqlValidator;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Tool cho phép AI Data Analyst Agent thực thi truy vấn SQL.
 * Bắt buộc đi qua lớp phòng vệ SafeSqlValidator trước khi gửi xuống database.
 */
@Component
public class SqlExecutionTool {

    /**
     * Thực thi câu lệnh SQL một cách an toàn.
     *
     * @param rawSql Câu lệnh SQL thô do AI sinh ra
     * @return Danh sách kết quả truy vấn
     */
    public List<Map<String, Object>> executeSqlQuery(String rawSql) {
        // Bắt buộc sanitize và validate trước khi thực thi
        String safeSql = SafeSqlValidator.validateAndSanitize(rawSql);

        // Chỉ thực thi safeSql (tuyệt đối không dùng rawSql)
        return executeDatabaseQuery(safeSql);
    }

    /**
     * Mô phỏng hoặc gọi tầng JDBC/Database thực thi SQL an toàn.
     *
     * @param safeSql SQL đã được xác thực và làm sạch
     * @return Kết quả truy vấn
     */
    protected List<Map<String, Object>> executeDatabaseQuery(String safeSql) {
        // Trong môi trường production, safeSql sẽ được truyền cho JdbcTemplate:
        // return jdbcTemplate.queryForList(safeSql);
        return List.of(Map.of("executed_sql", safeSql, "status", "SUCCESS"));
    }
}
