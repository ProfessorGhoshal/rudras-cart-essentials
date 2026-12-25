package com.rudra.rudylib;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class RudyEvents {
    private static final List<Runnable> CART_PLACED = new ArrayList<>();
    private static final List<Consumer<String>> TYPED_CART_PLACED = new ArrayList<>();
    private static final List<Runnable> SHOT_FIRED = new ArrayList<>();
    private static final List<Runnable> TOTEM_RELOADED = new ArrayList<>();
    private static final List<IntConsumer> TOTEM_REFILL_TIME = new ArrayList<>();
    private static final List<Runnable> BLAST_BLOCKED = new ArrayList<>();

    private RudyEvents() {}

    public static void onCartPlaced(Runnable listener) {
        CART_PLACED.add(listener);
    }

    public static void onTypedCartPlaced(Consumer<String> listener) {
        TYPED_CART_PLACED.add(listener);
    }

    public static void fireCartPlaced() {
        fireCartPlaced("xbow");
    }

    public static void fireCartPlaced(String mode) {
        for (Runnable r : CART_PLACED) {
            r.run();
        }
        for (Consumer<String> c : TYPED_CART_PLACED) {
            c.accept(mode);
        }
    }

    public static void onShotFired(Runnable listener) {
        SHOT_FIRED.add(listener);
    }

    public static void fireShotFired() {
        for (Runnable r : SHOT_FIRED) {
            r.run();
        }
    }

    public static void onTotemReloaded(Runnable listener) {
        TOTEM_RELOADED.add(listener);
    }

    public static void fireTotemReloaded() {
        for (Runnable r : TOTEM_RELOADED) {
            r.run();
        }
    }

    public static void onTotemRefillTime(IntConsumer listener) {
        TOTEM_REFILL_TIME.add(listener);
    }

    public static void fireTotemRefillTime(int ticks) {
        for (IntConsumer c : TOTEM_REFILL_TIME) {
            c.accept(ticks);
        }
    }

    public static void onBlastBlocked(Runnable listener) {
        BLAST_BLOCKED.add(listener);
    }

    public static void fireBlastBlocked() {
        for (Runnable r : BLAST_BLOCKED) {
            r.run();
        }
    }
}
