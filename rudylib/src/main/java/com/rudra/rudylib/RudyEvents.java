package com.rudra.rudylib;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class RudyEvents {
    private static final List<Runnable> CART_PLACED = new ArrayList<>();
    private static final List<Consumer<String>> TYPED_CART_PLACED = new ArrayList<>();
    private static final List<Runnable> SHOT_FIRED = new ArrayList<>();
    private static final List<Runnable> TOTEM_RELOADED = new ArrayList<>();
    private static final List<IntConsumer> TOTEM_REFILL_TIME = new ArrayList<>();
    private static final List<Runnable> BLAST_BLOCKED = new ArrayList<>();
    private static final List<Runnable> GUARD_BLOCK_PLACED = new ArrayList<>();
    private static final List<IntConsumer> STACKED_COMBO = new ArrayList<>();
    private static final List<Consumer<UUID>> ENEMY_TOTEM_POP = new ArrayList<>();
    private static final List<Runnable> SHIELD_BYPASS = new ArrayList<>();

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

    public static void onGuardBlockPlaced(Runnable listener) {
        GUARD_BLOCK_PLACED.add(listener);
    }

    public static void fireGuardBlockPlaced() {
        for (Runnable r : GUARD_BLOCK_PLACED) {
            r.run();
        }
    }

    public static void onStackedCombo(IntConsumer listener) {
        STACKED_COMBO.add(listener);
    }

    public static void fireStackedCombo(int stackCount) {
        for (IntConsumer c : STACKED_COMBO) {
            c.accept(stackCount);
        }
    }

    public static void onEnemyTotemPop(Consumer<UUID> listener) {
        ENEMY_TOTEM_POP.add(listener);
    }

    public static void fireEnemyTotemPop(UUID foeId) {
        for (Consumer<UUID> c : ENEMY_TOTEM_POP) {
            c.accept(foeId);
        }
    }

    public static void onShieldBypass(Runnable listener) {
        SHIELD_BYPASS.add(listener);
    }

    public static void fireShieldBypass() {
        for (Runnable r : SHIELD_BYPASS) {
            r.run();
        }
    }
}
