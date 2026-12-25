package com.rudra.rudylib;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;

public final class RudyAssistantBridge {
    private static Runnable startSessionAction;
    private static Consumer<Screen> endSessionAction;
    private static BooleanSupplier sessionActiveSupplier;
    private static Consumer<Screen> openSummaryAction;
    private static BooleanSupplier hasDataSupplier;

    private RudyAssistantBridge() {}

    public static void register(
            Runnable onStart,
            Consumer<Screen> onEnd,
            BooleanSupplier isActive,
            Consumer<Screen> onOpenSummary,
            BooleanSupplier hasData
    ) {
        startSessionAction = onStart;
        endSessionAction = onEnd;
        sessionActiveSupplier = isActive;
        openSummaryAction = onOpenSummary;
        hasDataSupplier = hasData;
    }

    public static boolean isAvailable() {
        return startSessionAction != null && endSessionAction != null && openSummaryAction != null;
    }

    public static boolean isSessionActive() {
        return sessionActiveSupplier != null && sessionActiveSupplier.getAsBoolean();
    }

    public static boolean hasData() {
        return hasDataSupplier != null && hasDataSupplier.getAsBoolean();
    }

    public static void startSession() {
        if (startSessionAction != null) {
            startSessionAction.run();
        }
    }

    public static void endSession(Screen parent) {
        if (endSessionAction != null) {
            endSessionAction.accept(parent);
        }
    }

    public static void openSummary(Screen parent) {
        if (openSummaryAction != null) {
            openSummaryAction.accept(parent);
        }
    }
}
