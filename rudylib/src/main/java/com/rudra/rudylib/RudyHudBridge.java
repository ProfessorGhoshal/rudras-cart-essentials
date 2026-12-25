package com.rudra.rudylib;

public final class RudyHudBridge {
    private static volatile int hudX = 6;
    private static volatile int hudY = 6;
    private static volatile int hudW = 0;
    private static volatile int hudH = 0;
    private static volatile boolean hudVisible = false;
    private static Runnable statsResetAction = null;

    private RudyHudBridge() {}

    public static void setHudBounds(int x, int y, int width, int height, boolean visible) {
        hudX = x;
        hudY = y;
        hudW = width;
        hudH = height;
        hudVisible = visible;
    }

    public static int getHudX() { return hudX; }
    public static int getHudY() { return hudY; }
    public static int getHudW() { return hudW; }
    public static int getHudH() { return hudH; }
    public static boolean isHudVisible() { return hudVisible; }

    public static void setStatsResetAction(Runnable action) {
        statsResetAction = action;
    }

    public static void triggerStatsReset() {
        if (statsResetAction != null) {
            statsResetAction.run();
        }
    }
}
