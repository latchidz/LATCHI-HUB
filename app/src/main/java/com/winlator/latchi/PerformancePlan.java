package com.winlator.latchi;

/** Deterministic profiles, not an FPS prediction or a thermal/security bypass. */
public final class PerformancePlan {
    public static final String[] MODES = {"performance", "balanced", "compatibility"};
    public static final String[] SIZES = {"960x540", "1280x720", "1600x900", "1920x1080", "auto720"};
    public static final String DEFAULT_DRIVER="turnip,gladio";
    public static final String[] DRIVERS={DEFAULT_DRIVER,"turnip,zink","vortek,gladio","vortek,zink"};
    public final String mode, screenSize, box64Preset, graphicsDriver, dxWrapper;
    public final boolean sharpen;

    public PerformancePlan(String mode, String size, String api, boolean sharpen) {
        this(mode,size,api,sharpen,DEFAULT_DRIVER);
    }
    public PerformancePlan(String mode, String size, String api, boolean sharpen,String driver) {
        this.mode = contains(MODES, mode) ? mode : "performance";
        this.screenSize = contains(SIZES, size) ? size : defaultSize(this.mode);
        this.box64Preset = this.mode.equals("compatibility") ? "STABILITY" : this.mode.equals("balanced") ? "INTERMEDIATE" : "PERFORMANCE";
        this.graphicsDriver = contains(DRIVERS,driver)?driver:DEFAULT_DRIVER;
        this.dxWrapper = "wined3d".equals(api) ? "wined3d" : "dxvk";
        this.sharpen = sharpen;
    }
    public static String defaultSize(String mode) { return "performance".equals(mode) ? "960x540" : "1280x720"; }
    public static boolean contains(String[] values, String value) {
        if (value == null) return false;
        for (String item : values) if (item.equals(value)) return true;
        return false;
    }
    public String resolvedSize(int width,int height) { if(!"auto720".equals(screenSize))return screenSize; int[] n=DisplayGeometry.auto720(width,height);return n[0]+"x"+n[1]; }
    public String environment() {
        // No unverified all-games hacks, fabricated frame generation, or disabled protection.
        return "MESA_SHADER_CACHE_DISABLE=false MESA_SHADER_CACHE_MAX_SIZE=512MB WINEESYNC=1 mesa_glthread=true";
    }
    public static String safeFileName(String input) {
        String s = input == null ? "Game" : input.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (s.equals(".") || s.equals("..") || s.isEmpty()) s = "Game";
        return s.length() > 100 ? s.substring(0, 100) : s;
    }
    public static String sanitizeTitle(String input) {
        String s = input == null ? "Game" : input.replaceAll("[\\p{Cntrl}]", " ").trim();
        return s.isEmpty() ? "Game" : s.substring(0, Math.min(120, s.length()));
    }
    public static boolean validExecutablePath(String path) {
        return validAbsolutePath(path) && path.toLowerCase(java.util.Locale.ROOT).endsWith(".exe");
    }
    public static boolean validAbsolutePath(String path) {
        if (path == null || !path.startsWith("/") || path.length() > 4096 || path.indexOf('"') >= 0 || path.indexOf(':') >= 0) return false;
        for (int i = 0; i < path.length(); i++) if (Character.isISOControl(path.charAt(i))) return false;
        for (String part : path.split("/")) if (part.equals(".") || part.equals("..")) return false;
        return true;
    }
    public static boolean validGameRoot(String root, String executable) {
        return validAbsolutePath(root) && validExecutablePath(executable) && root.length() > 1
            && !root.endsWith("/") && executable.startsWith(root + "/");
    }
}
