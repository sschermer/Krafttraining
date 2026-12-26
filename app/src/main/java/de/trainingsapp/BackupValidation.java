package de.trainingsapp;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.regex.Pattern;

/** Validates an entire backup before any live database rows are replaced. */
public final class BackupValidation {
    public static final int MAX_BACKUP_BYTES = 32 * 1024 * 1024;
    public static final int MAX_TARGET_SETS = 100;
    public static final int MAX_TOTAL_ROWS = 250_000;
    private static final long MAX_ID = 1_000_000_000_000L;
    private static final long MIN_TIMESTAMP = -2_208_988_800_000L; // 1900-01-01
    private static final long MAX_TIMESTAMP = 253_402_300_799_999L; // 9999-12-31
    private static final String[] TABLES = {"training_phases", "exercises", "hantelstangen", "plans",
        "sessions", "training_sets", "exercise_swaps", "body_weights", "plan_identities", "session_plan_exercises"};
    private static final Pattern JSON_NUMBER = Pattern.compile("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?");

    private BackupValidation() {}

    public static void checkInterrupted() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Wiederherstellung abgebrochen. Vorhandene Daten bleiben erhalten.");
        }
    }

    /** Returns a complete version-6 structure; legacy plan IDs are migrated within each phase. */
    public static JSONObject validateAndNormalize(String text) throws JSONException {
        checkInterrupted();
        checkDocumentBounds(text);
        JSONTokener tokener = new JSONTokener(text.startsWith("\uFEFF") ? text.substring(1) : text);
        Object value = tokener.nextValue();
        require(value instanceof JSONObject && tokener.nextClean() == 0,
            "Keine gültige JSON-Sicherung.");
        JSONObject root = (JSONObject) value;
        require("TrainingsappBackup".equals(root.opt("format")), "Keine gültige Trainingsapp-Sicherung.");
        int version = (int) integer(root, "version", 1, 6, null, "Sicherung");
        if (version == 1 && !root.has("training_phases")) {
            root.put("training_phases", new JSONArray().put(new JSONObject()
                .put("id", 1).put("name", "Trainingsphase 1")
                .put("started_at", System.currentTimeMillis()).put("ended_at", JSONObject.NULL)));
        }
        if (version < 3 && !root.has("exercise_swaps")) root.put("exercise_swaps", new JSONArray());

        if (version < 4) {
            require(!root.has("plan_identities") && !root.has("session_plan_exercises"),
                "Neuere Datenfelder in älterer Sicherung.");
            JSONArray phases = root.optJSONArray("training_phases");
            require(phases != null && phases.length() <= MAX_TOTAL_ROWS / 2, "Ungültige Trainingsphasen.");
            JSONArray identities = new JSONArray();
            long nextId = 1;
            for (int i = 0; i < phases.length(); i++) {
                checkInterrupted();
                JSONObject phase = phases.optJSONObject(i);
                require(phase != null, "Ungültige Trainingsphase.");
                long phaseId = integer(phase, "id", 1, MAX_ID, null, "training_phases");
                for (String key : new String[]{"A", "B"}) {
                    identities.put(new JSONObject().put("id", nextId++).put("phase_id", phaseId)
                        .put("plan_key", key).put("name", "Training " + key)
                        .put("position", key.equals("A") ? 0 : 1));
                }
            }
            root.put("plan_identities", identities);
            root.put("session_plan_exercises", new JSONArray());
        }

        if (version < 5) {
            require(!root.has("hantelstangen"), "Neuere Datenfelder in älterer Sicherung.");
            root.put("hantelstangen", new JSONArray());
        }
        Map<String, Set<Long>> ids = new HashMap<>();
        int total = 0;
        for (String table : TABLES) {
            checkInterrupted();
            Object raw = root.opt(table);
            require(raw instanceof JSONArray, "Tabelle fehlt oder ist ungültig: " + table);
            JSONArray rows = (JSONArray) raw;
            total += rows.length();
            require(total <= MAX_TOTAL_ROWS, "Die Sicherung enthält zu viele Datensätze.");
            Set<Long> tableIds = new HashSet<>();
            ids.put(table, tableIds);
            for (int i = 0; i < rows.length(); i++) {
                checkInterrupted();
                require(rows.opt(i) instanceof JSONObject, "Ungültiger Datensatz in " + table + ".");
                JSONObject row = rows.getJSONObject(i);
                long id = integer(row, "id", 1, MAX_ID, null, table);
                require(tableIds.add(id), "Doppelte Datensatz-ID in " + table + ".");
                validateRow(table, row, version);
            }
        }

        Set<String> planKeys = new HashSet<>();
        JSONArray identities = root.getJSONArray("plan_identities");
        for (int i = 0; i < identities.length(); i++) {
            checkInterrupted();
            JSONObject row = identities.getJSONObject(i);
            reference(row, "phase_id", ids.get("training_phases"), "plan_identities");
            require(planKeys.add(row.getLong("phase_id") + ":" + row.getString("plan_key")),
                "Doppelte Trainingsplan-ID.");
        }
        Map<String, Integer> planSizes = new HashMap<>();
        JSONArray plans = root.getJSONArray("plans");
        for (int i = 0; i < plans.length(); i++) {
            checkInterrupted();
            JSONObject row = plans.getJSONObject(i);
            reference(row, "exercise_id", ids.get("exercises"), "plans");
            reference(row, "phase_id", ids.get("training_phases"), "plans");
            String key = row.getLong("phase_id") + ":" + row.getString("plan");
            require(planKeys.contains(key), "Fehlender Trainingsplan.");
            int size = planSizes.getOrDefault(key, 0) + row.getInt("target_sets");
            require(size <= 1_000, "Ein Trainingsplan enthält zu viele vorgesehene Sätze.");
            planSizes.put(key, size);
        }
        JSONArray sessions = root.getJSONArray("sessions");
        for (int i = 0; i < sessions.length(); i++) {
            checkInterrupted();
            JSONObject row = sessions.getJSONObject(i);
            reference(row, "phase_id", ids.get("training_phases"), "sessions");
            require(PlanKeys.SPONTANEOUS.equals(row.getString("plan")) || planKeys.contains(row.getLong("phase_id") + ":" + row.getString("plan")),
                "Fehlender Trainingsplan einer Trainingseinheit.");
        }
        JSONArray sets = root.getJSONArray("training_sets");
        Map<Long, Integer> sessionSizes = new HashMap<>();
        for (int i = 0; i < sets.length(); i++) {
            checkInterrupted();
            JSONObject row = sets.getJSONObject(i);
            reference(row, "session_id", ids.get("sessions"), "training_sets");
            reference(row, "exercise_id", ids.get("exercises"), "training_sets");
            if (!row.isNull("bar_id")) reference(row, "bar_id", ids.get("hantelstangen"), "training_sets");
            long sessionId = row.getLong("session_id");
            int size = sessionSizes.getOrDefault(sessionId, 0) + 1;
            require(size <= 5_000, "Eine Trainingseinheit enthält zu viele Sätze.");
            sessionSizes.put(sessionId, size);
        }
        JSONArray swaps = root.getJSONArray("exercise_swaps");
        for (int i = 0; i < swaps.length(); i++) {
            checkInterrupted();
            JSONObject row = swaps.getJSONObject(i);
            reference(row, "session_id", ids.get("sessions"), "exercise_swaps");
            reference(row, "original_exercise_id", ids.get("exercises"), "exercise_swaps");
            reference(row, "replacement_exercise_id", ids.get("exercises"), "exercise_swaps");
        }
        JSONArray snapshots = root.getJSONArray("session_plan_exercises");
        Set<String> snapshotKeys = new HashSet<>();
        Map<Long, Integer> snapshotSizes = new HashMap<>();
        for (int i = 0; i < snapshots.length(); i++) {
            checkInterrupted();
            JSONObject row = snapshots.getJSONObject(i);
            reference(row, "session_id", ids.get("sessions"), "session_plan_exercises");
            reference(row, "exercise_id", ids.get("exercises"), "session_plan_exercises");
            long sessionId = row.getLong("session_id");
            require(snapshotKeys.add(sessionId + ":" + row.getLong("exercise_id")), "Doppelte historische Planübung.");
            int size = snapshotSizes.getOrDefault(sessionId, 0) + row.getInt("target_sets");
            require(size <= 1_000, "Historischer Trainingsplan ist zu groß.");
            snapshotSizes.put(sessionId, size);
        }
        if (version < 6) migrateLegacyPlanKeys(root);
        root.put("version", 6);
        checkInterrupted();
        return root;
    }

    private static void validateRow(String table, JSONObject row, int version) throws JSONException {
        switch (table) {
            case "training_phases":
                string(row, "name", 1_024, null, table);
                timestamp(row, "started_at", false, table);
                timestamp(row, "ended_at", true, table);
                break;
            case "exercises":
                string(row, "name", 1_024, null, table);
                string(row, "category", 1_024, null, table);
                String kind = string(row, "kind", 16, null, table);
                require("reps".equals(kind) || "time".equals(kind), "Ungültige Übungsart.");
                string(row, "equipment", 2_048, "", table);
                bool(row, "per_side", 1, table);
                bool(row, "archived", 0, table);
                break;
            case "hantelstangen":
                require(!string(row, "name", 128, null, table).trim().isEmpty(), "Leerer Stangenname.");
                real(row, "kg", Double.MIN_VALUE, 1000, table);
                bool(row, "archived", 0, table);
                break;
            case "plans":
                plan(row, table, version);
                integer(row, "exercise_id", 1, MAX_ID, null, table);
                integer(row, "phase_id", 1, MAX_ID, version == 1 ? 1L : null, table);
                integer(row, "position", 0, MAX_TOTAL_ROWS, null, table);
                integer(row, "target_sets", 1, MAX_TARGET_SETS, 2L, table);
                break;
            case "sessions":
                timestamp(row, "timestamp", false, table);
                plan(row, table, version);
                integer(row, "phase_id", 1, MAX_ID, version == 1 ? 1L : null, table);
                bool(row, "cardio", 0, table);
                string(row, "cardio_type", 2_048, "", table);
                integer(row, "cardio_minutes", 0, 1_000_000, 0L, table);
                break;
            case "training_sets":
                integer(row, "session_id", 1, MAX_ID, null, table);
                integer(row, "exercise_id", 1, MAX_ID, null, table);
                integer(row, "set_number", 1, 100_000, null, table);
                optionalReal(row, "weight", 0, 100_000, table);
                optionalInteger(row, "reps", 0, 1_000_000, table);
                optionalInteger(row, "seconds", 0, 31_536_000, table);
                optionalReal(row, "rir", 0, 10_000, table);
                string(row, "note", 16_384, "", table);
                if(version < 5) {
                    require(!row.has("weight_per_side") && !row.has("bar_id") && !row.has("bar_name") && !row.has("bar_kg"), "Neuere Gewichtsfelder in älterer Sicherung.");
                }
                optionalInteger(row, "weight_per_side", 0, 1, table);
                optionalInteger(row, "bar_id", 1, MAX_ID, table);
                optionalReal(row, "bar_kg", Double.MIN_VALUE, 1000, table);
                if (!row.isNull("weight_per_side") && row.getInt("weight_per_side")==1) {
                    require(!row.isNull("bar_id") && !row.isNull("bar_kg"), "Hantelstange fehlt.");
                    require(!string(row, "bar_name", 128, null, table).trim().isEmpty(), "Stangenname fehlt.");
                } else {
                    require(row.isNull("bar_id") && row.isNull("bar_name") && row.isNull("bar_kg"), "Widersprüchlicher Gewichtsbezug.");
                    row.put("bar_name", JSONObject.NULL);
                }
                break;
            case "exercise_swaps":
                integer(row, "session_id", 1, MAX_ID, null, table);
                integer(row, "original_exercise_id", 1, MAX_ID, null, table);
                integer(row, "replacement_exercise_id", 1, MAX_ID, null, table);
                string(row, "reason", 16_384, "", table);
                integer(row, "position", 0, MAX_TOTAL_ROWS, null, table);
                break;
            case "plan_identities":
                integer(row, "phase_id", 1, MAX_ID, null, table);
                require(validPlanKey(string(row, "plan_key", 36, null, table), version), "Ungültige Trainingsplan-ID.");
                require(!string(row, "name", 128, null, table).trim().isEmpty(), "Leerer Trainingsplanname.");
                integer(row, "position", 0, MAX_TOTAL_ROWS, null, table);
                break;
            case "session_plan_exercises":
                integer(row, "session_id", 1, MAX_ID, null, table);
                integer(row, "exercise_id", 1, MAX_ID, null, table);
                integer(row, "target_sets", 1, MAX_TARGET_SETS, null, table);
                String snapshotKind = string(row, "kind", 16, null, table);
                require("reps".equals(snapshotKind) || "time".equals(snapshotKind), "Ungültige historische Übungsart.");
                bool(row, "per_side", 1, table);
                break;
            case "body_weights":
                timestamp(row, "timestamp", false, table);
                real(row, "kg", Double.MIN_VALUE, 500, table);
                break;
            default: throw new IllegalArgumentException("Unbekannte Tabelle.");
        }
    }

    private static boolean validPlanKey(String key, int version) {
        return version >= 6 ? PlanKeys.isLetter(key) :
            ("A".equals(key) || "B".equals(key) || (version >= 4 && PlanKeys.isUuid(key)));
    }

    /** References were already validated against the original identities. */
    private static void migrateLegacyPlanKeys(JSONObject root) throws JSONException {
        Map<Long, List<JSONObject>> byPhase = new HashMap<>();
        JSONArray identities = root.getJSONArray("plan_identities");
        for (int i=0; i<identities.length(); i++) {
            checkInterrupted();
            JSONObject row=identities.getJSONObject(i);
            byPhase.computeIfAbsent(row.getLong("phase_id"), ignored -> new ArrayList<>()).add(row);
        }
        Map<String,String> aliases = new HashMap<>();
        for (Map.Entry<Long,List<JSONObject>> entry:byPhase.entrySet()) {
            checkInterrupted();
            List<JSONObject> rows=entry.getValue();
            // Fields have already been validated and normalized to numeric values.
            rows.sort(Comparator.comparingLong((JSONObject row)->row.optLong("position")).thenComparingLong(row->row.optLong("id")));
            List<String> existing = new ArrayList<>();
            for (JSONObject row:rows) existing.add(row.getString("plan_key"));
            String next=PlanKeys.next(existing);
            for (JSONObject row:rows) {
                checkInterrupted();
                String old=row.getString("plan_key");
                if (!PlanKeys.isUuid(old)) continue;
                aliases.put(entry.getKey()+":"+old,next);
                row.put("plan_key",next);
                next=PlanKeys.successor(next);
            }
        }
        for (String table:new String[]{"plans","sessions"}) {
            JSONArray rows=root.getJSONArray(table);
            for (int i=0;i<rows.length();i++) {
                checkInterrupted();
                JSONObject row=rows.getJSONObject(i);
                String replacement=aliases.get(row.getLong("phase_id")+":"+row.getString("plan"));
                if (replacement!=null) row.put("plan",replacement);
            }
        }
    }

    private static void plan(JSONObject row, String table, int version) throws JSONException {
        String plan = string(row, "plan", version < 4 ? 1 : 36, null, table);
        require(("sessions".equals(table) && PlanKeys.SPONTANEOUS.equals(plan)) || validPlanKey(plan, version), "Ungültiger Trainingsplan.");
    }

    private static void timestamp(JSONObject row, String field, boolean nullable, String table) throws JSONException {
        if (nullable && row.isNull(field)) { row.put(field, JSONObject.NULL); return; }
        integer(row, field, MIN_TIMESTAMP, MAX_TIMESTAMP, null, table);
    }

    private static String string(JSONObject row, String field, int maxLength, String defaultValue,
                                 String table) throws JSONException {
        Object value = row.opt(field);
        if (value == null || value == JSONObject.NULL) {
            require(defaultValue != null, "Textfeld fehlt: " + table + "." + field);
            value = defaultValue;
        }
        require(value instanceof String, "Ungültiges Textfeld: " + table + "." + field);
        String result = (String) value;
        require(result.length() <= maxLength, "Textfeld ist zu lang: " + table + "." + field);
        require(result.indexOf('\0') < 0, "Textfeld enthält ein ungültiges Zeichen: " + table + "." + field);
        row.put(field, result);
        return result;
    }

    private static long integer(JSONObject row, String field, long minimum, long maximum,
                                Long defaultValue, String table) throws JSONException {
        Object value = row.opt(field);
        if (value == null || value == JSONObject.NULL) {
            require(defaultValue != null, "Zahlenfeld fehlt: " + table + "." + field);
            value = defaultValue;
        }
        require(value instanceof Number, "Ungültige Ganzzahl: " + table + "." + field);
        double d = ((Number) value).doubleValue();
        long result = ((Number) value).longValue();
        require(Double.isFinite(d) && d == (double) result && d >= minimum && d <= maximum,
            "Zahlenwert außerhalb des zulässigen Bereichs: " + table + "." + field);
        row.put(field, result);
        return result;
    }

    private static void bool(JSONObject row, String field, int defaultValue, String table) throws JSONException {
        Object value = row.opt(field);
        if (value instanceof Boolean) row.put(field, (Boolean) value ? 1 : 0);
        integer(row, field, 0, 1, (long) defaultValue, table);
    }

    private static void optionalInteger(JSONObject row, String field, long min, long max, String table) throws JSONException {
        if (row.isNull(field)) row.put(field, JSONObject.NULL);
        else integer(row, field, min, max, null, table);
    }

    private static void optionalReal(JSONObject row, String field, double min, double max, String table) throws JSONException {
        if (row.isNull(field)) row.put(field, JSONObject.NULL);
        else real(row, field, min, max, table);
    }

    private static void real(JSONObject row, String field, double min, double max, String table) throws JSONException {
        Object value = row.opt(field);
        require(value instanceof Number, "Ungültige Zahl: " + table + "." + field);
        double number = ((Number) value).doubleValue();
        require(Double.isFinite(number) && number >= min && number <= max,
            "Zahlenwert außerhalb des zulässigen Bereichs: " + table + "." + field);
        row.put(field, number);
    }

    private static void reference(JSONObject row, String field, Set<Long> ids, String table) throws JSONException {
        require(ids.contains(row.getLong(field)), "Fehlender verknüpfter Datensatz: " + table + "." + field);
    }

    /** Bound bytes and nesting before JSONTokener can allocate recursively. */
    static void checkDocumentBounds(String text) {
        require(text != null && !text.isEmpty(), "Die Sicherung ist leer.");
        require(text.length() <= MAX_BACKUP_BYTES, "Die Sicherung ist größer als 32 MiB.");
        long bytes = 0;
        for (int i = 0; i < text.length(); i++) {
            if ((i & 4095) == 0) checkInterrupted();
            char c = text.charAt(i);
            if (c <= 0x7f) bytes++;
            else if (c <= 0x7ff) bytes += 2;
            else if (Character.isHighSurrogate(c) && i + 1 < text.length()
                     && Character.isLowSurrogate(text.charAt(i + 1))) {
                bytes += 4; i++;
            } else bytes += 3;
            require(bytes <= MAX_BACKUP_BYTES, "Die Sicherung ist größer als 32 MiB.");
        }
        int depth = 0;
        int objects = 0;
        int arraySeparators = 0;
        char[] containers = new char[16];
        int[] properties = new int[16];
        boolean quoted = false;
        boolean escaped = false;
        int literalStart = -1;
        for (int i = text.startsWith("\uFEFF") ? 1 : 0; i < text.length(); i++) {
            if ((i & 4095) == 0) checkInterrupted();
            char c = text.charAt(i);
            if (quoted) {
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == '"') quoted = false;
            } else if (c == '"') {
                require(literalStart == -1, "Ungültige JSON-Sicherung.");
                quoted = true;
            } else if (c == '{' || c == '[' || c == '}' || c == ']' || c == ',' || c == ':'
                       || c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                if (literalStart != -1) {
                    checkLiteral(text, literalStart, i);
                    literalStart = -1;
                }
                if (c == '{' || c == '[') {
                    require(depth < containers.length, "Die Sicherung enthält zu tief verschachtelte Daten.");
                    containers[depth] = c;
                    properties[depth] = 0;
                    depth++;
                    if (c == '{') require(++objects <= MAX_TOTAL_ROWS + 1,
                        "Die Sicherung enthält zu viele Datensätze.");
                } else if (c == '}' || c == ']') {
                    require(depth > 0 && containers[depth - 1] == (c == '}' ? '{' : '['),
                        "Ungültige JSON-Struktur.");
                    depth--;
                } else if (c == ',' && depth > 0 && containers[depth - 1] == '[') {
                    require(++arraySeparators <= MAX_TOTAL_ROWS,
                        "Die Sicherung enthält zu viele Datensätze.");
                } else if (c == ':' && depth > 0 && containers[depth - 1] == '{') {
                    require(++properties[depth - 1] <= 32,
                        "Ein Datensatz enthält zu viele Felder.");
                }
            } else if (literalStart == -1) {
                literalStart = i;
            }
        }
        if (literalStart != -1) checkLiteral(text, literalStart, text.length());
        require(depth == 0 && !quoted, "Unvollständige JSON-Sicherung.");
    }

    private static void checkLiteral(String text, int start, int end) {
        // Backups produced by the app are standard JSON. Reject JSONTokener's
        // comments/unquoted strings so they cannot hide nesting from this guard.
        require(end - start <= 64, "Ungültiger JSON-Zahlenwert.");
        String token = text.substring(start, end);
        require("true".equals(token) || "false".equals(token) || "null".equals(token)
            || JSON_NUMBER.matcher(token).matches(),
            "Ungültige JSON-Sicherung.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
