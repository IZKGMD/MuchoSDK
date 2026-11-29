package space.muchogdps.sdk;

import java.util.Locale;

final class GameDetection {
    private GameDetection() {}
    static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
    static boolean matches(String value) {
        String n=normalize(value);
        return n.contains("geometrydash") || n.contains("geometryjump") || n.contains("gdps");
    }
    static String classify(String pkg, String label, boolean cocos, boolean known) {
        if (known) return "Known fingerprint";
        if ("com.robtopx.geometryjump".equals(pkg)) return "Original package ID (not proof of authenticity)";
        if (matches(pkg) || matches(label)) return "Likely GD / GDPS (name match; unverified)";
        if (cocos) return "Possible custom client (Cocos2d; not unique to GD)";
        return "Unknown application (manual selection available)";
    }
}
