package com.sovereign;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SovereignEngine {

    public static void runBoard(String apiKey) {
        try {
            Path scenarioPath = Paths.get("src/main/resources/scenarios/active_scenario.txt");
            if (!Files.exists(scenarioPath)) {
                System.out.println("⚠️ שגיאה: קובץ התרחיש לא נמצא בכתובת: " + scenarioPath);
                return;
            }
            byte[] scenarioBytes = Files.readAllBytes(scenarioPath);
            String scenario = new String(scenarioBytes, StandardCharsets.UTF_8);
            System.out.println("🎯 התרחיש הוטען בהצלחה. מפעיל את מועצת הריבון בהרצה מקבילית (Parallel Execution)...\n");

            Map<String, String> personas = PersonaLoader.loadPersonas();

            StringBuilder fullSessionLog = new StringBuilder();
            fullSessionLog.append("=== פרוטוקול מועצת הריבון (Sovereign Board) ===\n\n");
            fullSessionLog.append("【התרחיש המרכזי】\n").append(scenario).append("\n\n----------------------------------------\n\n");

            String[] coreAgents = {
                    "01_machiavellian", "02_stoic", "03_shadow",
                    "04_suntzu", "05_caesar", "06_hannibal",
                    "07_subutai", "08_belisarius", "09_scipio"
            };

            // יצירת Thread Pool ייעודי לריצה מקבילית מהירה של הסוכנים
            ExecutorService executor = Executors.newFixedThreadPool(coreAgents.length);
            Map<String, CompletableFuture<String>> futures = new LinkedHashMap<>();

            System.out.println("⏳ שולח את כל הסוכנים לניתוח מקבילי בו-זמנית...");
            long startTime = System.currentTimeMillis();

            for (String agentKey : coreAgents) {
                String personaPrompt = personas.get(agentKey);
                if (personaPrompt == null) continue;

                CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
                    System.out.println("  -> [רץ] סוכן: " + agentKey);
                    String prompt = personaPrompt + "\n\nהסיטואציה להתמודדות היא:\n" + scenario;
                    String res = GeminiClient.callGemini(prompt, apiKey);
                    System.out.println("  <- [הסתיים] סוכן: " + agentKey);
                    return res;
                }, executor);

                futures.put(agentKey, future);
            }

            // המתנה שכל הסוכנים יסיימו את הריצה המקבילית
            CompletableFuture.allOf(futures.values().toArray(new CompletableFuture[0])).join();
            long endTime = System.currentTimeMillis();
            System.out.println("\n✨ כל הסוכנים סיימו במקביל תוך " + (endTime - startTime) / 1000.0 + " שניות!\n");

            Map<String, String> individualAnalyses = new LinkedHashMap<>();
            for (Map.Entry<String, CompletableFuture<String>> entry : futures.entrySet()) {
                String agentKey = entry.getKey();
                String response = entry.getValue().join();
                individualAnalyses.put(agentKey, response);
                fullSessionLog.append("【ניתוח סוכן: ").append(agentKey).append("】\n").append(response).append("\n\n----------------------------------------\n\n");
            }

            executor.shutdown();

            // שלב ב': בחינת סיכוני קיצון (Black Swan / פרקליט השטן)
            System.out.println("⏳ מפעיל את פרקליט השטן (Black Swan Analysis)...");
            String devilPrompt = personas.get("10_devil_advocate") +
                    "\n\nלהלן ניתוחי חברי המועצה עד כה:\n" + individualAnalyses.toString() +
                    "\n\nנתח באגרסיביות את נקודות העיוורון והסיכונים האסימטריים בתרחיש זה.";

            String devilResponse = GeminiClient.callGemini(devilPrompt, apiKey);
            fullSessionLog.append("【ניתוח סיכונים ו-Black Swan (פרקליט השטן)】\n").append(devilResponse).append("\n\n----------------------------------------\n\n");

            // שלב ג': סינתזה והחלטה אופרטיבית של יו"ר המועצה
            System.out.println("⏳ מגבש החלטה סופית באמצעות יו\"ר המועצה (Chairman Synthesis)...");
            String chairmanPrompt = personas.get("11_chairman") +
                    "\n\nלהלן הניתוחים המלאים של חברי המועצה ודוח סיכוני הקיצון:\n" + fullSessionLog.toString() +
                    "\n\nגבש כעת שורה תחתונה אחת חדה, החלטית ואופרטיבית הכוללת צעדים מעשיים (עשה ואל תעשה) וחיזוק מנטלי למשתמש.";

            String chairmanResponse = GeminiClient.callGemini(chairmanPrompt, apiKey);
            fullSessionLog.append("【החלטה אופרטיבית - יו\"ר המועצה】\n").append(chairmanResponse).append("\n");

            // שמירת הפרוטוקול באמצעות SessionLogger
            String logFileName = SessionLogger.saveSession(fullSessionLog.toString());
            if (logFileName != null) {
                System.out.println("\n✅ הדיון הסתיים בהצלחה! פרוטוקול המועצה המלא נשמר בקובץ:\n   -> " + logFileName);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}