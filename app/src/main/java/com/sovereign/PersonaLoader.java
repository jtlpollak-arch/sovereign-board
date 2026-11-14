package com.sovereign;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

public class PersonaLoader {
    public static Map<String, String> loadPersonas() {
        Map<String, String> personas = new LinkedHashMap<>();
        String[] agentKeys = {
                "01_machiavellian", "02_stoic", "03_shadow",
                "04_suntzu", "05_caesar", "06_hannibal",
                "07_subutai", "08_belisarius", "09_scipio",
                "10_devil_advocate", "11_chairman"
        };

        for (String key : agentKeys) {
            try {
                Path path = Paths.get("src/main/resources/personas/" + key + ".txt");
                if (Files.exists(path)) {
                    byte[] bytes = Files.readAllBytes(path);
                    String content = new String(bytes, StandardCharsets.UTF_8);
                    personas.put(key, content);
                } else {
                    System.out.println("⚠️ אזהרה: קובץ הפרסונה לא נמצא: " + path);
                }
            } catch (Exception e) {
                System.out.println("⚠️ שגיאה בטעינת פרסונה " + key + ": " + e.getMessage());
            }
        }
        return personas;
    }
}