package com.sovereign.profile;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.HashSet;

public class UserProfilePrefs {
    private static final String PREF_NAME = "sovereign_user_profile";
    private static final String KEY_ARCHETYPE = "archetype_title";
    private static final String KEY_RATIONALE = "user_rationale";
    private static final String KEY_BLIND_SPOT = "blind_spot";
    private static final String KEY_BRUTALITY = "brutality_level";
    private static final String KEY_NEMESIS = "nemesis_agent";
    private static final String KEY_IS_INITIALIZED = "is_initialized";

    /**
     * שומר את נתוני הפרופיל המאופיין מקומית במכשיר.
     */
    public static void saveProfile(Context context, UserPersonaModel model) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();

        editor.putString(KEY_ARCHETYPE, model.getArchetypeTitle());
        editor.putString(KEY_RATIONALE, model.getUserRationale());
        editor.putString(KEY_BLIND_SPOT, model.getBlindSpotVector());
        editor.putInt(KEY_BRUTALITY, model.getBrutalityLevel());
        editor.putString(KEY_NEMESIS, model.getNemesisAgent());
        editor.putBoolean(KEY_IS_INITIALIZED, true);

        editor.apply();
    }

    /**
     * טוען את הפרופיל השמור מהמכשיר. אם טרם הוגדר, מחזיר ברירת מחדל.
     */
    public static UserPersonaModel loadProfile(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);

        if (!prefs.getBoolean(KEY_IS_INITIALIZED, false)) {
            return new UserPersonaModel(); // החזרת פרופיל ברירת מחדל אם טרם עבר איפיון
        }

        String archetype = prefs.getString(KEY_ARCHETYPE, "טרם אופיין");
        String rationale = prefs.getString(KEY_RATIONALE, "");
        String blindSpot = prefs.getString(KEY_BLIND_SPOT, "לא הוגדר");
        int brutality = prefs.getInt(KEY_BRUTALITY, 3);
        String nemesis = prefs.getString(KEY_NEMESIS, "02_stoic");

        return new UserPersonaModel(
                archetype,
                new java.util.ArrayList<>(),
                rationale,
                blindSpot,
                brutality,
                nemesis
        );
    }
}