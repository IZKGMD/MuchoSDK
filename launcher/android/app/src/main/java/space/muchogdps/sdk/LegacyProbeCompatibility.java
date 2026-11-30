package space.muchogdps.sdk;

/** Fingerprints inspected for the GD 1.81 ARMv7 smoke probe, not a general ABI guarantee. */
final class LegacyProbeCompatibility {
    private static final String ORIGINAL="cfb51b140a65bedba0cb95de1b8255561aa9c7cdca9101f93ac253aa64b74540";
    private static final String BUILD20="1be5bda845ee019844cc9c2994204f103d89d5106c04532faef38157e2033739";
    static boolean supportsUi(String hash) { return BUILD20.equals(hash); }
    static boolean supports(String version,int code,String abi,String hash) {
        return "1.81".equals(version) && code==20 && "armeabi-v7a".equals(abi) &&
            (ORIGINAL.equals(hash)||BUILD20.equals(hash));
    }
}
