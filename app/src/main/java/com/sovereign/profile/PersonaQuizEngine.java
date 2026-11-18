package com.sovereign.profile;

import java.util.List;

public class PersonaQuizEngine {

    /**
     * מפענח את בחירות המשתמש מתוך מבחן הלחץ ומחזיר מודל אישיות מאופיין ומלא.
     */
    public static UserPersonaModel evaluateQuiz(List<String> selectedVectors, String userRationale, int brutalityLevel) {
        String archetypeTitle;
        String blindSpotVector;
        String nemesisAgent;

        // לוגיקת פענוח ראשונית המבוססת על תפוצת הבחירות או הווקטור הדומיננטי
        long aggressiveCount = selectedVectors.stream().filter(v -> v.contains("aggressive") || v.contains("caesar") || v.contains("suntzu")).count();
        long stoicCount = selectedVectors.stream().filter(v -> v.contains("stoic") || v.contains("silent") || v.contains("belisarius")).count();

        if (aggressiveCount >= stoicCount) {
            archetypeTitle = "הלוחם הפרונטלי (The Vanguard)";
            blindSpotVector = "עיוורון לוגיסטי, חוסר סובלנות למצבי ביניים, ונטייה להסתערות יתר תחת לחץ.";
            nemesisAgent = "02_stoic"; // הסטואיקן יבלום אותך
        } else {
            archetypeTitle = "הסטואיקן האפל (The Cold Citadel)";
            blindSpotVector = "התכנסות יתר פנימה, הימנעות מעימות יזום בזמן אמת, וסיכון לאבדנות מומנטום.";
            nemesisAgent = "05_caesar"; // קיסר ידחוף אותך לחצות את הרוביקון בכוח
        }

        return new UserPersonaModel(
                archetypeTitle,
                selectedVectors,
                userRationale,
                blindSpotVector,
                brutalityLevel,
                nemesisAgent
        );
    }
}