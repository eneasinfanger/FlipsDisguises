package ch.eneas.flipsdisguises.compat;

import org.bukkit.Bukkit;

/**
 * The running Minecraft server version, for the few places where behaviour differs between versions. Versions are
 * compared numerically part by part, so both {@code 1.21.5} and the newer {@code 26.1} style compare correctly.
 */
public final class ServerVersions {

    /** Oldest server version the plugin supports. */
    public static final String MINIMUM = "1.20.5";

    private static volatile String current;

    private ServerVersions() {
    }

    /** The server's Minecraft version, e.g. {@code 1.21.10}. */
    public static String current() {
        String v = current;
        if (v == null) {
            v = Bukkit.getMinecraftVersion();
            current = v;
        }
        return v;
    }

    /** Overrides the detected version (tests only). Pass {@code null} to detect again. */
    public static void overrideForTesting(String version) {
        current = version;
    }

    public static boolean atLeast(String version) {
        return compare(current(), version) >= 0;
    }

    public static boolean isSupported() {
        return atLeast(MINIMUM);
    }

    /**
     * Numeric, part-by-part comparison. Anything after the first non-numeric character of a part is ignored
     * ({@code 1.21-rc1} reads as {@code 1.21}); missing parts count as 0.
     */
    public static int compare(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int x = i < pa.length ? leadingNumber(pa[i]) : 0;
            int y = i < pb.length ? leadingNumber(pb[i]) : 0;
            if (x != y) {
                return Integer.compare(x, y);
            }
        }
        return 0;
    }

    private static int leadingNumber(String part) {
        int end = 0;
        while (end < part.length() && Character.isDigit(part.charAt(end))) {
            end++;
        }
        return end == 0 ? 0 : Integer.parseInt(part.substring(0, end));
    }
}
