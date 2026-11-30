package space.muchogdps.sdk;

/** Pure formatting and evidence checks; a returned loader call alone is not proof. */
final class LegacyReportFormat {
    static String status(String report) {
        if (report == null || !report.startsWith("Status: ")) return "NO_REPORT";
        int end = report.indexOf('\n');
        return end < 0 ? "NO_REPORT" : report.substring(8,end);
    }
    static boolean hasSmokeProof(String tail,String modulePath) {
        if (tail == null || modulePath == null || modulePath.isEmpty()) return false;
        String marker = "JNI_OnLoad: " + modulePath + "=0x00010006";
        for (String line : tail.split("\\r?\\n")) {
            int at = line.indexOf(marker);
            if (at >= 0 && line.substring(at + marker.length()).trim().isEmpty()) return true;
        }
        return false;
    }
    static String singleLine(String value) {
        if (value == null) return "";
        String s=value.replace('\r',' ').replace('\n',' ');
        return s.length()>600?s.substring(0,600):s;
    }
}
