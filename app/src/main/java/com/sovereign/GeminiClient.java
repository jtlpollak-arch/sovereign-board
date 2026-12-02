package com.sovereign;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

public class GeminiClient {
    private static final String MODEL_NAME = "gemini-2.5-flash";
    private static final int MAX_IMAGE_DIMENSION = 1280;
    private static final int JPEG_QUALITY = 80;

    public static class ImageAttachment {
        public final byte[] bytes;
        public final String mimeType;

        public ImageAttachment(byte[] bytes, String mimeType) {
            this.bytes = bytes;
            this.mimeType = mimeType;
        }
    }

    public static String callGemini(String prompt, String apiKey) {
        return callGeminiWithImages(prompt, Collections.emptyList(), apiKey);
    }

    public static String callGeminiWithImage(String prompt, byte[] imageBytes, String mimeType, String apiKey) {
        if (imageBytes == null || imageBytes.length == 0) {
            return callGeminiWithImages(prompt, Collections.emptyList(), apiKey);
        }
        return callGeminiWithImages(
                prompt,
                Collections.singletonList(new ImageAttachment(imageBytes, mimeType)),
                apiKey
        );
    }

    public static String callGeminiWithImages(String prompt, List<ImageAttachment> images, String apiKey) {
        try {
            String urlString = "https://generativelanguage.googleapis.com/v1/models/" + MODEL_NAME + ":generateContent?key=" + apiKey;
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setDoOutput(true);

            String escapedPrompt = escapeJson(prompt);

            StringBuilder partsJson = new StringBuilder();
            partsJson.append("{\"text\":\"").append(escapedPrompt).append("\"}");

            if (images != null && !images.isEmpty()) {
                for (ImageAttachment img : images) {
                    if (img == null || img.bytes == null || img.bytes.length == 0) continue;

                    CompressedPayload compressed = compressImageBytes(img.bytes, img.mimeType);
                    String base64Image = Base64.getEncoder().encodeToString(compressed.bytes);

                    partsJson.append(",{\"inlineData\":{\"mimeType\":\"")
                            .append(escapeJson(compressed.mimeType))
                            .append("\",\"data\":\"")
                            .append(escapeJson(base64Image))
                            .append("\"}}");
                }
            }

            String jsonBody = "{\"contents\":[{\"parts\":[" + partsJson + "]}],\"generationConfig\":{\"maxOutputTokens\":8192}}";

            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = jsonBody.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            int responseCode = conn.getResponseCode();
            InputStream stream = (responseCode >= 200 && responseCode < 300)
                    ? conn.getInputStream()
                    : conn.getErrorStream();

            StringBuilder response = new StringBuilder();
            if (stream != null) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                }
            }

            if (responseCode < 200 || responseCode >= 300) {
                return "שגיאה בתקשורת מול המודל (" + responseCode + "): " + response.toString();
            }

            return extractTextFromJson(response.toString());

        } catch (Exception e) {
            return "שגיאה בתקשורת מול המודל: " + e.getMessage();
        }
    }

    private static class CompressedPayload {
        final byte[] bytes;
        final String mimeType;

        CompressedPayload(byte[] bytes, String mimeType) {
            this.bytes = bytes;
            this.mimeType = mimeType;
        }
    }

    private static CompressedPayload compressImageBytes(byte[] rawBytes, String originalMime) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.length, bounds);

            int width = bounds.outWidth;
            int height = bounds.outHeight;
            int inSampleSize = 1;

            if (width > 0 && height > 0) {
                while ((width / inSampleSize) > MAX_IMAGE_DIMENSION * 2
                        || (height / inSampleSize) > MAX_IMAGE_DIMENSION * 2) {
                    inSampleSize *= 2;
                }
            }

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = inSampleSize;
            Bitmap decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.length, decodeOpts);
            if (decoded == null) {
                String fallbackMime = (originalMime == null || originalMime.isBlank()) ? "image/jpeg" : originalMime;
                return new CompressedPayload(rawBytes, fallbackMime);
            }

            Bitmap workingBitmap = decoded;
            int w = workingBitmap.getWidth();
            int h = workingBitmap.getHeight();
            int maxSide = Math.max(w, h);

            if (maxSide > MAX_IMAGE_DIMENSION) {
                float scale = (float) MAX_IMAGE_DIMENSION / (float) maxSide;
                int targetW = Math.max(1, Math.round(w * scale));
                int targetH = Math.max(1, Math.round(h * scale));
                Bitmap scaled = Bitmap.createScaledBitmap(workingBitmap, targetW, targetH, true);
                if (scaled != workingBitmap) {
                    workingBitmap.recycle();
                    workingBitmap = scaled;
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workingBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
            workingBitmap.recycle();

            byte[] compressedBytes = out.toByteArray();
            if (compressedBytes.length == 0 || compressedBytes.length >= rawBytes.length) {
                String fallbackMime = (originalMime == null || originalMime.isBlank()) ? "image/jpeg" : originalMime;
                return new CompressedPayload(rawBytes, fallbackMime);
            }

            return new CompressedPayload(compressedBytes, "image/jpeg");
        } catch (Exception ignored) {
            String fallbackMime = (originalMime == null || originalMime.isBlank()) ? "image/jpeg" : originalMime;
            return new CompressedPayload(rawBytes, fallbackMime);
        }
    }

    private static String escapeJson(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
    }

    private static String extractTextFromJson(String json) {
        if (json == null || json.isBlank()) {
            return "";
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                return json;
            }

            JSONObject firstCandidate = candidates.optJSONObject(0);
            if (firstCandidate == null) {
                return json;
            }

            JSONObject content = firstCandidate.optJSONObject("content");
            if (content == null) {
                return json;
            }

            JSONArray parts = content.optJSONArray("parts");
            if (parts == null || parts.length() == 0) {
                return json;
            }

            StringBuilder combinedText = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject part = parts.optJSONObject(i);
                if (part != null && part.has("text")) {
                    String partText = part.optString("text", "");
                    if (!partText.isEmpty()) {
                        if (combinedText.length() > 0) {
                            combinedText.append("\n");
                        }
                        combinedText.append(partText);
                    }
                }
            }

            String result = combinedText.toString();
            return result.isEmpty() ? json : result;
        } catch (Exception e) {
            return json;
        }
    }
}