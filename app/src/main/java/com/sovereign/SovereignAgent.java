package com.sovereign;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

public class SovereignAgent {

    private static final String API_KEY_ENV = "Sovereign_Board_Gemini_API_Key";

    public static void main(String[] args) {
        String apiKey = System.getenv(API_KEY_ENV);
        if (apiKey == null || apiKey.isEmpty()) {
            System.out.println("⚠️ שגיאה: לא זוהה מפתח API במשתני הסביבה (" + API_KEY_ENV + ").");
            return;
        }

        try {
            // טעינת התרחיש מתוך קובץ ברירת המחדל
            Path scenarioPath = Paths.get("src/main/resources/scenarios/active_scenario.txt");
            if (!Files.exists(scenarioPath)) {
                System.out.println("⚠️ שגיאה: קובץ התרחיש לא נמצא בכתובת: " + scenarioPath);
                return;
            }
            byte[] scenarioBytes = Files.readAllBytes(scenarioPath);
            String scenario = new String(scenarioBytes, StandardCharsets.UTF_8);

            // רשימת סוכנים מלאה להרצה ממוסדת דרך ה-CLI
            List<String> defaultAgents = Arrays.asList(
                    "01_machiavellian", "02_stoic", "03_shadow",
                    "04_suntzu", "05_caesar", "06_hannibal",
                    "07_subutai", "08_belisarius", "09_scipio",
                    "10_devil_advocate", "11_chairman"
            );

            System.out.println("🎯 מפעיל את מועצת הריבון מ-CLI...");
            String result = SovereignEngine.runBoard(scenario, defaultAgents, apiKey);

            System.out.println("\n✨ הדיון הסתיים בהצלחה!\n");
            System.out.println(result);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}