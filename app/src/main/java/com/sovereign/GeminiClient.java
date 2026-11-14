package com.sovereign;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class GeminiClient {
    private static final String MODEL_NAME = "gemini-2.5-flash";

    public static String callGemini(String prompt, String apiKey) {
        try {
            String urlString = "https://generativelanguage.googleapis.com/v1/models/" + MODEL_NAME + ":generateContent?key=" + apiKey;
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setDoOutput(true);

            String escapedPrompt = prompt.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "");

            String jsonBody = "{\"contents\":[{\"parts\":[{\"text\":\"" + escapedPrompt + "\"}]}]}";

            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = jsonBody.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            int responseCode = conn.getResponseCode();
            StringBuilder response = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
            }

            return extractTextFromJson(response.toString());

        } catch (Exception e) {
            return "שגיאה בתקשורת מול המודל: " + e.getMessage();
        }
    }

    private static String extractTextFromJson(String json) {
        try {
            String searchKey = "\"text\":\"";
            int idx = json.indexOf(searchKey);
            if (idx == -1) {
                searchKey = "\"text\": \"";
                idx = json.indexOf(searchKey);
            }
            if (idx == -1) return json;

            int startIndex = idx + searchKey.length();
            StringBuilder decoded = new StringBuilder();
            boolean escaped = false;

            for (int i = startIndex; i < json.length(); i++) {
                char c = json.charAt(i);
                if (escaped) {
                    if (c == 'n') decoded.append('\n');
                    else if (c == 't') decoded.append('\t');
                    else if (c == 'r') decoded.append('\r');
                    else if (c == '\"') decoded.append('\"');
                    else if (c == '\\') decoded.append('\\');
                    else {
                        decoded.append('\\');
                        decoded.append(c);
                    }
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    // הגעה לסוף מחרוזת ה-text ב-JSON מבלי לגלוש למטא-דאטה
                    break;
                } else {
                    decoded.append(c);
                }
            }
            return decoded.toString().isEmpty() ? json : decoded.toString();
        } catch (Exception e) {
            return json;
        }
    }
}