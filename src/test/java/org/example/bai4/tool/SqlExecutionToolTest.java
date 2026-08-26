package org.example.bai4.tool;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Kiểm thử SqlExecutionTool")
class SqlExecutionToolTest {

    private final SqlExecutionTool tool = new SqlExecutionTool();

    @Test
    @DisplayName("Thực thi câu lệnh SELECT hợp lệ được thêm LIMIT 100 thành công")
    void testExecuteValidQuery() {
        String rawSql = "SELECT id, tracking_code FROM deliveries WHERE status = 'PENDING'";
        List<Map<String, Object>> result = tool.executeSqlQuery(rawSql);

        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertEquals("SELECT id, tracking_code FROM deliveries WHERE status = 'PENDING' LIMIT 100", result.get(0).get("executed_sql"));
    }

    @Test
    @DisplayName("Thực thi câu lệnh SQL nguy hiểm bị chặn bởi SafeSqlValidator")
    void testExecuteDangerousQueryBlocked() {
        String dangerousSql = "DELETE FROM deliveries WHERE status = 'CANCELLED'";
        assertThrows(SecurityException.class, () -> tool.executeSqlQuery(dangerousSql));
    }
}
