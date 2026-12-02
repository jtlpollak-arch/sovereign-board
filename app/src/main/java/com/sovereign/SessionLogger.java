package com.sovereign;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class SessionLogger {

    private static final String LOGS_DIR_NAME = "session_logs";
    private static final String MISSIONS_FILE_NAME = "missions_history.json";

    public static class MissionRecord {
        public final String id;
        public final String title;
        public final String updatedAt;
        public final int turnNumber;
        public final String scenario;
        public final String stateVector;
        public final String lastProtocol;

        public MissionRecord(
                String id,
                String title,
                String updatedAt,
                int turnNumber,
                String scenario,
                String stateVector,
                String lastProtocol
        ) {
            this.id = id;
            this.title = title;
            this.updatedAt = updatedAt;
            this.turnNumber = turnNumber;
            this.scenario = scenario;
            this.stateVector = stateVector;
            this.lastProtocol = lastProtocol;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("title", title);
            obj.put("updatedAt", updatedAt);
            obj.put("turnNumber", turnNumber);
            obj.put("scenario", scenario);
            obj.put("stateVector", stateVector);
            obj.put("lastProtocol", lastProtocol);
            return obj;
        }

        public static MissionRecord fromJson(JSONObject obj) throws JSONException {
            return new MissionRecord(
                    obj.optString("id", ""),
                    obj.optString("title", "מבצע ללא שם"),
                    obj.optString("updatedAt", ""),
                    obj.optInt("turnNumber", 1),
                    obj.optString("scenario", ""),
                    obj.optString("stateVector", ""),
                    obj.optString("lastProtocol", "")
            );
        }
    }

    // תאימות לאחור לקריאה הקיימת ללא Context
    public static String saveSession(String content) {
        return saveSession(null, content);
    }

    public static String saveSession(Context context, String content) {
        try {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            if (context != null) {
                File dir = new File(context.getFilesDir(), LOGS_DIR_NAME);
                if (!dir.exists() && !dir.mkdirs()) {
                    return null;
                }
                File outFile = new File(dir, "session_" + timestamp + ".txt");
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(content.getBytes(StandardCharsets.UTF_8));
                }
                return outFile.getAbsolutePath();
            } else {
                Files.createDirectories(Paths.get("outputs/session_logs"));
                String logFileName = "outputs/session_logs/session_" + timestamp + ".txt";
                Files.write(Paths.get(logFileName), content.getBytes(StandardCharsets.UTF_8));
                return logFileName;
            }
        } catch (Exception e) {
            System.out.println("⚠️ שגיאה בשמירת קובץ הפרוטוקול: " + e.getMessage());
            return null;
        }
    }

    public static String extractChairmanVerdict(String fullProtocol) {
        if (fullProtocol == null || fullProtocol.isBlank()) {
            return "";
        }
        String marker = "【החלטה אופרטיבית - יו\"ר המועצה】";
        int idx = fullProtocol.lastIndexOf(marker);
        if (idx != -1) {
            return fullProtocol.substring(idx + marker.length()).trim();
        }
        return fullProtocol.trim();
    }

    public static String buildMissionTitle(String scenario) {
        if (scenario == null || scenario.isBlank()) {
            return "מבצע חדש";
        }
        String clean = scenario.replaceAll("\\s+", " ").trim();
        if (clean.length() <= 42) {
            return clean;
        }
        return clean.substring(0, 42).trim() + "...";
    }

    public static MissionRecord saveOrUpdateMission(
            Context context,
            String existingMissionId,
            String scenario,
            int turnNumber,
            String fullProtocol
    ) {
        if (context == null) return null;

        List<MissionRecord> missions = loadMissions(context);
        String nowStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        String verdict = extractChairmanVerdict(fullProtocol);
        String stateVector = verdict.isBlank() ? fullProtocol : verdict;

        MissionRecord existing = null;
        if (existingMissionId != null && !existingMissionId.isBlank()) {
            for (MissionRecord m : missions) {
                if (m.id.equals(existingMissionId)) {
                    existing = m;
                    break;
                }
            }
        }

        String missionId = (existing != null)
                ? existing.id
                : "mission_" + System.currentTimeMillis();

        String title = (existing != null && existing.title != null && !existing.title.isBlank())
                ? existing.title
                : buildMissionTitle(scenario);

        String rootScenario = (existing != null && existing.scenario != null && !existing.scenario.isBlank())
                ? existing.scenario
                : scenario;

        MissionRecord updatedRecord = new MissionRecord(
                missionId,
                title,
                nowStr,
                turnNumber,
                rootScenario,
                stateVector,
                fullProtocol
        );

        List<MissionRecord> nextList = new ArrayList<>();
        nextList.add(updatedRecord);
        for (MissionRecord m : missions) {
            if (!m.id.equals(missionId)) {
                nextList.add(m);
            }
        }

        writeMissions(context, nextList);
        return updatedRecord;
    }

    public static List<MissionRecord> loadMissions(Context context) {
        List<MissionRecord> result = new ArrayList<>();
        if (context == null) return result;

        File file = new File(context.getFilesDir(), MISSIONS_FILE_NAME);
        if (!file.exists()) return result;

        StringBuilder sb = new StringBuilder();
        try (FileInputStream fis = new FileInputStream(file);
             InputStreamReader isr = new InputStreamReader(fis, StandardCharsets.UTF_8);
             BufferedReader br = new BufferedReader(isr)) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    result.add(MissionRecord.fromJson(obj));
                }
            }
        } catch (Exception e) {
            System.out.println("⚠️ שגיאה בטעינת יומן המבצעים: " + e.getMessage());
        }
        return result;
    }

    public static boolean deleteMission(Context context, String missionId) {
        if (context == null || missionId == null) return false;
        List<MissionRecord> current = loadMissions(context);
        List<MissionRecord> filtered = new ArrayList<>();
        boolean removed = false;
        for (MissionRecord m : current) {
            if (m.id.equals(missionId)) {
                removed = true;
            } else {
                filtered.add(m);
            }
        }
        if (removed) {
            writeMissions(context, filtered);
        }
        return removed;
    }

    private static void writeMissions(Context context, List<MissionRecord> missions) {
        try {
            JSONArray arr = new JSONArray();
            for (MissionRecord m : missions) {
                arr.put(m.toJson());
            }
            File file = new File(context.getFilesDir(), MISSIONS_FILE_NAME);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            System.out.println("⚠️ שגיאה בשמירת יומן המבצעים: " + e.getMessage());
        }
    }
}