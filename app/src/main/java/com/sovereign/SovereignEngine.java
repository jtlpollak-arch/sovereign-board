package com.sovereign;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class SovereignEngine {

    private static String lastOperationalState = null;

    public static String runBoard(String scenario, List<String> selectedKeys, String apiKey) {
        return runBoard(scenario, selectedKeys, apiKey, Collections.emptyList(), status -> {});
    }

    public static String runBoard(String scenario, List<String> selectedKeys, String apiKey, Consumer<String> statusCallback) {
        return runBoard(scenario, selectedKeys, apiKey, Collections.emptyList(), statusCallback);
    }

    public static String runBoard(
            String scenario,
            List<String> selectedKeys,
            String apiKey,
            byte[] imageBytes,
            String imageMimeType
    ) {
        List<GeminiClient.ImageAttachment> single = toSingleImageList(imageBytes, imageMimeType);
        return runBoard(scenario, selectedKeys, apiKey, single, status -> {});
    }

    public static String runBoard(
            String scenario,
            List<String> selectedKeys,
            String apiKey,
            byte[] imageBytes,
            String imageMimeType,
            Consumer<String> statusCallback
    ) {
        List<GeminiClient.ImageAttachment> single = toSingleImageList(imageBytes, imageMimeType);
        return runBoard(scenario, selectedKeys, apiKey, single, statusCallback);
    }

    public static String runBoardWithImages(
            String scenario,
            List<String> selectedKeys,
            String apiKey,
            List<GeminiClient.ImageAttachment> images,
            Consumer<String> statusCallback
    ) {
        return runBoard(scenario, selectedKeys, apiKey, images, statusCallback);
    }

    private static List<GeminiClient.ImageAttachment> toSingleImageList(byte[] imageBytes, String imageMimeType) {
        if (imageBytes == null || imageBytes.length == 0) {
            return Collections.emptyList();
        }
        String resolvedMime = (imageMimeType == null || imageMimeType.isBlank()) ? "image/jpeg" : imageMimeType;
        return Collections.singletonList(new GeminiClient.ImageAttachment(imageBytes, resolvedMime));
    }

    private static String callGeminiWithOptionalImages(
            String prompt,
            String apiKey,
            List<GeminiClient.ImageAttachment> images
    ) {
        if (images != null && !images.isEmpty()) {
            return GeminiClient.callGeminiWithImages(prompt, images, apiKey);
        }
        return GeminiClient.callGemini(prompt, apiKey);
    }

    public static String runBoard(
            String scenario,
            List<String> selectedKeys,
            String apiKey,
            List<GeminiClient.ImageAttachment> images,
            Consumer<String> statusCallback
    ) {
        try {
            List<GeminiClient.ImageAttachment> validImages = new ArrayList<>();
            if (images != null) {
                for (GeminiClient.ImageAttachment img : images) {
                    if (img != null && img.bytes != null && img.bytes.length > 0) {
                        validImages.add(img);
                    }
                }
            }
            boolean hasImages = !validImages.isEmpty();

            if ((scenario == null || scenario.isBlank()) && !hasImages) {
                return "⚠️ שגיאה: יש להזין תרחיש או לצרף תמונה/צילום מסך.";
            }
            String effectiveScenario = (scenario == null || scenario.isBlank())
                    ? (validImages.size() > 1
                    ? "נתח את התמונות/צילומי המסך המצורפים, השווה ביניהם והפק אסטרטגיית פעולה."
                    : "נתח את התמונה/צילום המסך המצורף והפק אסטרטגיית פעולה.")
                    : scenario;

            if (selectedKeys == null || selectedKeys.isEmpty()) {
                return "⚠️ שגיאה: לא נבחרו סוכנים לדיון. אנא סמן סוכנים או בחר קומבינציה מהירה.";
            }

            Map<String, String> personas = PersonaLoader.loadPersonas();
            if (personas == null || personas.isEmpty()) {
                return "⚠️ שגיאה: לא ניתן לטעון את פרופילי הסוכנים (PersonaLoader).";
            }

            StringBuilder fullSessionLog = new StringBuilder();
            fullSessionLog.append("=== פרוטוקול מועצת הריבון (Sovereign Board) ===\n\n");

            if (lastOperationalState != null && !lastOperationalState.isBlank()) {
                fullSessionLog.append("【📌 וקטור מצב מבצעי קודם (Baseline)】\n")
                        .append(lastOperationalState)
                        .append("\n\n----------------------------------------\n\n");
            }

            fullSessionLog.append("【התרחיש המרכזי הנוכחי】\n").append(effectiveScenario);
            if (hasImages) {
                fullSessionLog.append("\n[צורפו ")
                        .append(validImages.size())
                        .append(" תמונות / צילומי מסך לניתוח חזותי]");
            }
            fullSessionLog.append("\n\n----------------------------------------\n\n");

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

            int threadCount = Math.max(1, debateAgentKeys.size());
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            Map<String, CompletableFuture<String>> futures = new LinkedHashMap<>();

            String startMsg = hasImages
                    ? "⏳ שולח את " + debateAgentKeys.size() + " הסוכנים לניתוח מקבילי כולל " + validImages.size() + " תמונות..."
                    : "⏳ שולח את " + debateAgentKeys.size() + " הסוכנים הנבחרים לניתוח מקבילי...";
            System.out.println(startMsg);
            statusCallback.accept(startMsg);

            long startTime = System.currentTimeMillis();

            for (String agentKey : debateAgentKeys) {
                String personaPrompt = personas.get(agentKey);
                if (personaPrompt == null) continue;

                CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
                    String imageNote = hasImages
                            ? "\nשים לב: צורפו " + validImages.size() + " תמונות/צילומי מסך. נתח כל פרט רלוונטי שמופיע בהן ושלב אותו בניתוח שלך."
                            : "";
                    String prompt = personaPrompt + "\n\nהתרחיש/המצב הנוכחי להתמודדות:\n" + effectiveScenario +
                            imageNote +
                            "\n\nהנחיה מחייבת: אל תציע עצות בטוחות או פשרות רכות. הצג תזה אגרסיבית, חדה, תמציתית (עד 180 מילים) ונטולת פשרות מתוך הפריזמה הקיצונית שלך.";
                    return callGeminiWithOptionalImages(prompt, apiKey, validImages);
                }, executor);

                futures.put(agentKey, future);
            }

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
                fullSessionLog.append("【ניתוח סוכן: ").append(agentKey).append("】\n")
                        .append(response)
                        .append("\n\n----------------------------------------\n\n");
            }

            executor.shutdown();

            if (hasDevil) {
                String devilMsg = "⏳ מפעיל את פרקליט השטן (Black Swan Analysis)...";
                System.out.println(devilMsg);
                statusCallback.accept(devilMsg);

                String devilPrompt = personas.get("10_devil_advocate") +
                        "\n\nהתרחיש:\n" + effectiveScenario +
                        (hasImages ? "\n[" + validImages.size() + " תמונות צורפו לניתוח — בחן גם סיכונים ואותות מוסתרים בתמונות]" : "") +
                        "\n\nלהלן ניתוחי חברי המועצה עד כה:\n" + individualAnalyses.toString() +
                        "\n\nהנחיה מחייבת: קרע לגזרים את הנחות היסוד, חשוף את העיוורון המערכתי, ותקוף באכזריות את נקודות התורפה הסמויות (עד 180 מילים).";

                String devilResponse = callGeminiWithOptionalImages(devilPrompt, apiKey, validImages);
                fullSessionLog.append("【ניתוח סיכונים ו-Black Swan (פרקליט השטן)】\n")
                        .append(devilResponse)
                        .append("\n\n----------------------------------------\n\n");
            }

            String chairMsg = "⏳ מגבש החלטה סופית באמצעות יו\"ר המועצה (Adversarial Chairman Synthesis)...";
            System.out.println(chairMsg);
            statusCallback.accept(chairMsg);

            String chairmanPromptContent = personas.get("11_chairman");
            if (chairmanPromptContent == null) {
                chairmanPromptContent = "אתה יו\"ר המועצה. תפקידך לבצע סינתזה אכזרית ונטולת פשרות.";
            }

            String chairmanPrompt = chairmanPromptContent +
                    "\n\nהתרחיש המרכזי ונתוני הבסיס:\n" + fullSessionLog.toString() +
                    "\n\nהנחיה אדברסרית עליונה ליו\"ר:\n" +
                    "1. התעלם לחלוטין מכל קונצנזוס רך, פשרות דיפלומטיות או עצות זהירות ובנאליות.\n" +
                    "2. חשוף את הסתירות וההתנגשויות החריפות ביותר בין קולות הסוכנים בחדר.\n" +
                    "3. תן בוקס למרכז המסה: גיבוש קו אופרטיבי אסימטרי אחד ויחיד שמשנה את כללי המשחק.\n" +
                    "4. ספק את הפלט במבנה נקי, מרווח ונוח לקריאה בסלולרי תחת הפורמט הבא, בלי להשתמש ברצף כוכביות אלא בסימנים הבאים:\n" +
                    "📌 סיכום מצב אסטרטגי: [פסקת סיכום קצרה]\n\n" +
                    "⚡ האבחנה המרכזית: [החולשה או ההזדמנות האמיתית]\n\n" +
                    "🛑 מה אסור לעשות בשום אופן:\n• [נקודה 1]\n• [נקודה 2]\n\n" +
                    "✅ פקודות אופרטיביות מיידיות (עשה):\n• [פעולה 1]\n• [פעולה 2]";

            String chairmanResponse = callGeminiWithOptionalImages(chairmanPrompt, apiKey, validImages);
            fullSessionLog.append("【החלטה אופרטיבית - יו\"ר המועצה】\n").append(chairmanResponse).append("\n");

            lastOperationalState = chairmanResponse;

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