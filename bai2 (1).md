1. Phân tích nguyên nhân kỹ thuật gây lỗi Stdio Pollution
   Cơ chế hoạt động của MCP Stdio Transport: Client (Claude Desktop) và Server (Spring Boot Application) kết nối với nhau thông qua cơ chế IPC (Inter-Process Communication). Luồng Standard Output (System.out / file descriptor 1) của tiến trình Server được MCP Client lắng nghe và xem là kênh dữ liệu duy nhất để truyền nhận các khung tin chuẩn JSON-RPC 2.0 (phân cách nhau bởi ký tự xuống dòng \n).

Nguyên nhân tê liệt: Khi Spring Boot khởi chạy ở cấu hình mặc định:

Ký tự ASCII Spring Banner in ra System.out.

Toàn bộ log khởi động framework (Tomcat/Netty context, Bean initialization, Hibernate log,...) liên tục được ghi đè vào System.out.

Khi Claude Desktop đọc luồng stdout, parser JSON-RPC nhận được chuỗi text thuần túy:

Plaintext
.   ____          _            __ _ _
/\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
...
Parser không thể biên dịch chuỗi này thành cấu trúc JSON hợp lệ, lập tức ném ngoại lệ Unexpected token và chủ động đóng kết nối (Connection Terminated).

2. Bản vá mã nguồn Java (LogisticsMcpServerApplication.java)
   Sử dụng SpringApplication builder để thiết lập chế độ hiển thị Banner thành Banner.Mode.OFF trước khi khởi chạy context:

Java
package com.rikkei.mcp;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class LogisticsMcpServerApplication {
public static void main(String[] args) {
SpringApplication app = new SpringApplication(LogisticsMcpServerApplication.class);

        // Tắt hoàn toàn Spring Boot ASCII Banner
        app.setBannerMode(Banner.Mode.OFF);
        
        app.run(args);
    }
}
3. Bản vá cấu hình Logback (src/main/resources/logback-spring.xml)
   Chuyển hướng toàn bộ appender ghi log từ System.out sang System.err bằng thuộc tính <target>System.err</target>:

XML
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <!-- Appender ghi toàn bộ log ra luồng Standard Error (System.err) -->
    <appender name="STDERR" class="ch.qos.logback.core.ConsoleAppender">
        <target>System.err</target>
        <encoder>
            <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
            <charset>UTF-8</charset>
        </encoder>
    </appender>

    <!-- Áp dụng Appender STDERR cho Root Logger -->
    <root level="INFO">
        <appender-ref ref="STDERR" />
    </root>

    <!-- Cho phép chỉnh định mức chi tiết riêng cho package nội bộ nếu cần -->
    <logger name="com.rikkei.mcp" level="DEBUG" additivity="false">
        <appender-ref ref="STDERR" />
    </logger>
</configuration>
4. Giải thích cơ chế: Tại sao chuyển sang System.err xử lý triệt để bài toán?
Tách biệt hai File Descriptor trong Unix/Windows:

File descriptor 1 (stdout): Dành riêng cho dữ liệu đầu ra chuẩn của chương trình. MCP Client gắn listener vào đây để parse dữ liệu giao thức JSON-RPC.

File descriptor 2 (stderr): Dành riêng cho các thông báo lỗi, chẩn đoán, cảnh báo và log vận hành của tiến trình.

Cơ chế của MCP Host / Claude Desktop:

Claude Desktop chỉ đọc và parse dữ liệu từ luồng stdout.

Luồng stderr được Host Process ghi nhận độc lập và chuyển tiếp trực tiếp vào tệp log của MCP Client (ví dụ: mcp.log hoặc mcp-server-*.log trong thư mục %APPDATA%/Claude/logs trên Windows hoặc ~/Library/Logs/Claude trên macOS).

Kết quả: Luồng stdout giữ được độ tinh khiết 100% chỉ chứa các payload JSON-RPC hợp lệ, trong khi lập trình viên vẫn kiểm tra được đầy đủ log debug/error của ứng dụng Spring Boot thông qua file log của Host hoặc IDE terminal.