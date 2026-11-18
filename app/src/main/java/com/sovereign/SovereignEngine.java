package com.sovereign;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class SovereignEngine {

    // שמירת וקטור המצב המבצעי האחרון (תמצית החלטת היו"ר) לטובת סיבובים עוקבים
    private static String lastOperationalState = null;

    // תאימות לאחור לקריאה ישירה ללא קולבק
    public static String runBoard(String scenario, List<String> selectedKeys, String apiKey) {
        return runBoard(scenario, selectedKeys, apiKey, status -> {});
    }

    /**
     * מריץ את מועצת הריבון בצורה אדברסרית מואצת (אופציה 3):
     * 1. ריצה מקבילית מהירה של הסוכנים הנבחרים.
     * 2. שילוב פרקליט השטן (אם נבחר).
     * 3. סינתזה אדברסרית אכזרית של יו"ר המועצה עם שמירת וקטור מצב מבצעי אוטומטי.
     */
    public static String runBoard(String scenario, List<String> selectedKeys, String apiKey, Consumer<String> statusCallback) {
        try {
            if (scenario == null || scenario.isBlank()) {
                return "⚠️ שגיאה: התרחיש חייב להיות מלא.";
            }
            if (selectedKeys == null || selectedKeys.isEmpty()) {
                return "⚠️ שגיאה: לא נבחרו סוכנים לדיון. אנא סמן סוכנים או בחר קומבינציה מהירה.";
            }

            Map<String, String> personas = PersonaLoader.loadPersonas();
            if (personas == null || personas.isEmpty()) {
                return "⚠️ שגיאה: לא ניתן לטעון את פרופילי הסוכנים (PersonaLoader).";
            }

            StringBuilder fullSessionLog = new StringBuilder();
            fullSessionLog.append("=== פרוטוקול מועצת הריבון (Sovereign Board) ===\n\n");

            // אם יש וקטור מצב מבצעי מסיבוב קודם, נזריק אותו כבסיס מוצא נקי לפרוטוקול
            if (lastOperationalState != null && !lastOperationalState.isBlank()) {
                fullSessionLog.append("【📌 וקטור מצב מבצעי קודם (Baseline)】\n").append(lastOperationalState).append("\n\n----------------------------------------\n\n");
            }

            fullSessionLog.append("【התרחיש המרכזי הנוכחי】\n").append(scenario).append("\n\n----------------------------------------\n\n");

            // הפרדה בין סוכני הדיון הרגילים לבין פרקליט השטן ויו"ר המועצה
            List<String> debateAgentKeys = new ArrayList<>();
            boolean hasDevil = false;

            for (String key : selectedKeys) {
                if (key.equals("10_devil_advocate")) {
                    hasDevil = true;
                } else if (key.equals("11_chairman")) {
                    // מטופל בשלב הסינתזה הסופי
                } else {
                    debateAgentKeys.add(key);
                }
            }

            // יצירת Thread Pool ייעודי לריצה מקבילית מהירה של הסוכנים הנבחרים
            int threadCount = Math.max(1, debateAgentKeys.size());
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            Map<String, CompletableFuture<String>> futures = new LinkedHashMap<>();

            String startMsg = "⏳ שולח את " + debateAgentKeys.size() + " הסוכנים הנבחרים לניתוח מקבילי...";
            System.out.println(startMsg);
            statusCallback.accept(startMsg);

            long startTime = System.currentTimeMillis();

            for (String agentKey : debateAgentKeys) {
                String personaPrompt = personas.get(agentKey);
                if (personaPrompt == null) continue;

                CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
                    String prompt = personaPrompt + "\n\nהתרחיש/המצב הנוכחי להתמודדות:\n" + scenario +
                            "\n\nהנחיה מחייבת: אל תציע עצות בטוחות או פשרות רכות. הצג תזה אגרסיבית, חדה ונטולת פשרות מתוך הפריזמה הקיצונית שלך.";
                    return GeminiClient.callGemini(prompt, apiKey);
                }, executor);

                futures.put(agentKey, future);
            }

            // המתנה לסיום כל הסוכנים במקביל
            CompletableFuture.allOf(futures.values().toArray(new CompletableFuture[0])).join();
            long endTime = System.currentTimeMillis();
            double durationSec = (endTime - startTime) / 1000.0;

            String doneMsg = "✨ הסוכנים סיימו במקביל תוך " + durationSec + " שניות.";
            System.out.println(doneMsg);
            statusCallback.accept(doneMsg);

            Map<String, String> individualAnalyses = new LinkedHashMap<>();
            for (Map.Entry<String, CompletableFuture<String>> entry : futures.entrySet()) {
                String agentKey = entry.getKey();
                String response = entry.getValue().join();
                individualAnalyses.put(agentKey, response);
                fullSessionLog.append("【ניתוח סוכן: ").append(agentKey).append("】\n").append(response).append("\n\n----------------------------------------\n\n");
            }

            executor.shutdown();

            // אם פרקליט השטן נבחר - מפעילים אותו לניתוח סיכונים ועיוורון מערכתי
            if (hasDevil) {
                String devilMsg = "⏳ מפעיל את פרקליט השטן (Black Swan Analysis)...";
                System.out.println(devilMsg);
                statusCallback.accept(devilMsg);

                String devilPrompt = personas.get("10_devil_advocate") +
                        "\n\nהתרחיש:\n" + scenario +
                        "\n\nלהלן ניתוחי חברי המועצה עד כה:\n" + individualAnalyses.toString() +
                        "\n\nהנחיה מחייבת: קרע לגזרים את הנחות היסוד, חשוף את העיוורון המערכתי, ותקוף באכזריות את נקודות התורפה הסמויות.";

                String devilResponse = GeminiClient.callGemini(devilPrompt, apiKey);
                fullSessionLog.append("【ניתוח סיכונים ו-Black Swan (פרקליט השטן)】\n").append(devilResponse).append("\n\n----------------------------------------\n\n");
            }

            // סינתזה אדברסרית אבסולוטית של יו"ר המועצה
            String chairMsg = "⏳ מגבש החלטה סופית באמצעות יו\"ר המועצה (Adversarial Chairman Synthesis)...";
            System.out.println(chairMsg);
            statusCallback.accept(chairMsg);

            String chairmanPromptContent = personas.get("11_chairman");
            if (chairmanPromptContent == null) {
                chairmanPromptContent = "אתה יו\"ר המועצה. תפקידך לבצע סינתזה אכזרית ונטולת פשרות.";
            }

            // הנחיה אדברסרית מעוצבת ומובנית לקריאה נוחה בנייד
            String chairmanPrompt = chairmanPromptContent +
                    "\n\nהתרחיש המרכזי ונתוני הבסיס:\n" + fullSessionLog.toString() +
                    "\n\nהנחיה אדברסרית עליונה ליו\"ר:\n" +
                    "1. התעלם לחלוטין מכל קונצנזוס רך, פשרות דיפלומטיות או עצות זהירות ובנאליות.\n" +
                    "2. חשוף את הסתירות וההתנגשויות החריפות ביותר בין קולות הסוכנים בחדר.\n" +
                    "3. תן בוקס למרכז המסה: גיבוש קו אופרטיבי אסימטרי אחד ויחיד שמשנה את כללי המשחק.\n" +
                    "4. ספק את הפלט במבנה נקי, מרווח ונוח לקריאה בסלולרי תחת הפורמט הבא, בלי להשתמש ברצף כוכביות אלא בסימנים הבאים:\n" +
                    "📌 **סיכום מצב אסטרטגי:** [פסקת סיכום קצרה]\n\n" +
                    "⚡ **האבחנה המרכזית:** [החולשה או ההזדמנות האמיתית]\n\n" +
                    "🛑 **מה אסור לעשות בשום אופן:**\n• [נקודה 1]\n• [נקודה 2]\n\n" +
                    "✅ **פקודות אופרטיביות מיידיות (עשה):**\n• [פעולה 1]\n• [פעולה 2]";

            String chairmanResponse = GeminiClient.callGemini(chairmanPrompt, apiKey);
            fullSessionLog.append("【החלטה אופרטיבית - יו\"ר המועצה】\n").append(chairmanResponse).append("\n");

            // שמירת וקטור המצב המבצעי האוטומטי לסיבוב הבא
            lastOperationalState = chairmanResponse;

            // שמירת הפרוטוקול המלא
            try {
                String logFileName = SessionLogger.saveSession(fullSessionLog.toString());
                if (logFileName != null) {
                    System.out.println("✅ פרוטוקול המועצה נשמר בקובץ: " + logFileName);
                }
            } catch (Exception loggerEx) {
                System.out.println("ℹ️ שמירת קובץ מקומית מנוטרלת באנדרואיד.");
            }

            statusCallback.accept("הדיון הסתיים והוורדיקט הופק בהצלחה!");
            return fullSessionLog.toString();

        } catch (Exception e) {
            e.printStackTrace();
            return "שגיאה קריטית בריצת המועצה: " + e.getMessage();
        }
    }
}