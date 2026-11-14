package com.sovereign;

public class SovereignAgent {

    private static final String API_KEY_ENV = "Sovereign_Board_Gemini_API_Key";

    public static void main(String[] args) {
        String apiKey = System.getenv(API_KEY_ENV);
        if (apiKey == null || apiKey.isEmpty()) {
            System.out.println("⚠️ שגיאה: לא זוהה מפתח API במשתני הסביבה (" + API_KEY_ENV + ").");
            return;
        }

        // הפעלת מנוע המועצה המרכזי
        SovereignEngine.runBoard(apiKey);
    }
}