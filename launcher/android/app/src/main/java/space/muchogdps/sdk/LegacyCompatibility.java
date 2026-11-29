package space.muchogdps.sdk;
import java.util.*;
final class LegacyCompatibility {
    static final Set<String> REQUIRED=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "Java_org_cocos2dx_lib_Cocos2dxRenderer_nativeInit",
        "Java_org_cocos2dx_lib_Cocos2dxRenderer_nativeRender",
        "Java_org_cocos2dx_lib_Cocos2dxHelper_nativeSetApkPath",
        "_ZN7cocos2d10CCDirector14sharedDirectorEv")));
    private static final Set<String> KNOWN=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "12e7ad7ee22d8c1b607c331219736b495fedd2ab2c0522229448b109b5425914",
        "8a778937ba7afa049913a9ba9d464eb3a9c07cfe05f585376af424298b71ed9f",
        "1c6d332a877eaafb6cef12eaad41da458b3f98a257f0293f69f7380f0126b95b",
        "594b5bc54024beae0d99ecdeee28b79f95663fbdd325a5e6e9ee9e64b03346fe")));
    static String activityClass(String packageName, String versionName, int versionCode) {
        if (!"1.81".equals(versionName)) return null;
        if (versionCode == 20) return "com.robtopx.geometryjump.GeometryJump";
        if (versionCode == 21 && "com.robtopx.geometryjumplite".equals(packageName)) {
            return "com.robtopx.geometryjumplite.GeometryDashLite";
        }
        return null;
    }
    static boolean isKnown(String hash){return KNOWN.contains(hash);}
    static Set<String> missing(Set<String> found){
        Set<String> missing=new TreeSet<>(REQUIRED);missing.removeAll(found);return missing;
    }
}
