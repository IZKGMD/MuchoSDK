package space.muchogdps.sdk;

public class GameDetectionTest {
    public static void main(String[] args) {
        check(GameDetection.matches("com.robtopx.geometryjump"));
        check(GameDetection.matches("org.custom.GeometryDash.mod"));
        check(GameDetection.matches("Geometry Dash — modded"));
        check(GameDetection.matches("my.gdps.client"));
        check(!GameDetection.matches("org.example.notes"));
        check(!GameDetection.matches(null));
        check(GameDetection.classify("org.example","My client",true,false).startsWith("Possible"));
        check(GameDetection.classify("org.example","My client",false,true).startsWith("Known"));
        check(GameDetection.classify("org.example","My client",false,false).startsWith("Unknown"));
        System.out.println("9/9 detector checks passed");
    }
    private static void check(boolean value) {
        if(!value)throw new AssertionError("Detection check failed");
    }
}
