package de.trainingsapp;

import java.util.Collection;
import java.util.regex.Pattern;

/** Stable phase-local spreadsheet-style keys, independent of display names. */
public final class PlanKeys {
    private static final Pattern LETTER = Pattern.compile("[A-Z]{1,36}");
    private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    // Reserved for sessions only. Generated plan IDs use uppercase letters.
    public static final String SPONTANEOUS = "spontan";
    private PlanKeys() {}
    public static boolean isLetter(String key) { return key != null && LETTER.matcher(key).matches(); }
    public static boolean isUuid(String key) { return key != null && UUID.matcher(key).matches(); }
    public static String successor(String key) {
        if (!isLetter(key)) throw new IllegalArgumentException("Ungültige Plan-ID.");
        char[] letters = key.toCharArray();
        for (int i = letters.length - 1; i >= 0; i--) {
            if (letters[i] != 'Z') { letters[i]++; return new String(letters); }
            letters[i] = 'A';
        }
        if (letters.length >= 36) throw new IllegalArgumentException("Keine weitere Plan-ID verfügbar.");
        return "A" + new String(letters);
    }
    public static String next(Collection<String> keys) {
        String max = null;
        for (String key : keys) {
            if (isLetter(key) && (max == null || key.length() > max.length()
                || (key.length() == max.length() && key.compareTo(max) > 0))) max = key;
        }
        return max == null ? "A" : successor(max);
    }
}
