package com.sovereign.profile;

import java.util.ArrayList;
import java.util.List;

public class UserPersonaModel {
    private String archetypeTitle; // הטיפוס המבצעי (למשל: "הלוחם הפרונטלי")
    private List<String> selectedVectors; // וקטורי הבחירה ממבחן הלחץ
    private String userRationale; // נימוק חופשי ותיאור מצב
    private String blindSpotVector; // וקטור העיוורון המערכתי
    private int brutalityLevel; // מדד החיספוס (1 עד 5)
    private String nemesisAgent; // הסוכן הנגדי שילחם בך הכי קשה
    private long lastUpdated; // חותמת זמן לעדכון אחרון

    public UserPersonaModel() {
        this.archetypeTitle = "טרם אופיין";
        this.selectedVectors = new ArrayList<>();
        this.userRationale = "";
        this.blindSpotVector = "לא הוגדר";
        this.brutalityLevel = 3;
        this.nemesisAgent = "02_stoic";
        this.lastUpdated = System.currentTimeMillis();
    }

    public UserPersonaModel(String archetypeTitle, List<String> selectedVectors, String userRationale,
                            String blindSpotVector, int brutalityLevel, String nemesisAgent) {
        this.archetypeTitle = archetypeTitle;
        this.selectedVectors = selectedVectors != null ? selectedVectors : new ArrayList<>();
        this.userRationale = userRationale;
        this.blindSpotVector = blindSpotVector;
        this.brutalityLevel = brutalityLevel;
        this.nemesisAgent = nemesisAgent;
        this.lastUpdated = System.currentTimeMillis();
    }

    // Getters and Setters
    public String getArchetypeTitle() { return archetypeTitle; }
    public void setArchetypeTitle(String archetypeTitle) { this.archetypeTitle = archetypeTitle; }

    public List<String> getSelectedVectors() { return selectedVectors; }
    public void setSelectedVectors(List<String> selectedVectors) { this.selectedVectors = selectedVectors; }

    public String getUserRationale() { return userRationale; }
    public void setUserRationale(String userRationale) { this.userRationale = userRationale; }

    public String getBlindSpotVector() { return blindSpotVector; }
    public void setBlindSpotVector(String blindSpotVector) { this.blindSpotVector = blindSpotVector; }

    public int getBrutalityLevel() { return brutalityLevel; }
    public void setBrutalityLevel(int brutalityLevel) { this.brutalityLevel = brutalityLevel; }

    public String getNemesisAgent() { return nemesisAgent; }
    public void setNemesisAgent(String nemesisAgent) { this.nemesisAgent = nemesisAgent; }

    public long getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(long lastUpdated) { this.lastUpdated = lastUpdated; }

    // מתודת עזר המייצרת פרופיל מרוכז להזרקת טקסט לפרומפטים של הסוכנים
    public String toPromptContext() {
        return "=== פרופיל המשתמש האישי והאופרטיבי ===\n" +
                "כותרת הטיפוס: " + archetypeTitle + "\n" +
                "וקטור העיוורון המרכזי: " + blindSpotVector + "\n" +
                "מדד חיספוס הדיון (Brutality): " + brutalityLevel + "/5\n" +
                "הסוכן הנגדי (Nemesis): " + nemesisAgent + "\n" +
                "נימוקים אישיים תחת לחץ: " + userRationale;
    }
}