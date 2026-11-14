package com.sovereign;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class SessionLogger {
    public static String saveSession(String content) {
        try {
            Files.createDirectories(Paths.get("outputs/session_logs"));
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            String logFileName = "outputs/session_logs/session_" + timestamp + ".txt";
            Files.write(Paths.get(logFileName), content.getBytes(StandardCharsets.UTF_8));
            return logFileName;
        } catch (Exception e) {
            System.out.println("⚠️ שגיאה בשמירת קובץ הפרוטוקול: " + e.getMessage());
            return null;
        }
    }
}