package com.rudra.rudylib;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class RudyEvents {

    private static final List<Runnable> CART_PLACED_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<Runnable> SHOT_FIRED_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<Runnable> TOTEM_RELOADED_LISTENERS = new CopyOnWriteArrayList<>();

    private RudyEvents() {
    }

    public static void onCartPlaced(Runnable listener) {
        CART_PLACED_LISTENERS.add(listener);
    }

    public static void onShotFired(Runnable listener) {
        SHOT_FIRED_LISTENERS.add(listener);
    }

    public static void onTotemReloaded(Runnable listener) {
        TOTEM_RELOADED_LISTENERS.add(listener);
    }

    public static void fireCartPlaced() {
        for (Runnable r : CART_PLACED_LISTENERS) r.run();
    }

    public static void fireShotFired() {
        for (Runnable r : SHOT_FIRED_LISTENERS) r.run();
    }

    public static void fireTotemReloaded() {
        for (Runnable r : TOTEM_RELOADED_LISTENERS) r.run();
    }
}
