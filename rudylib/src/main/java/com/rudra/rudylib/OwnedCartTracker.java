package com.rudra.rudylib;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Tracks recently placed player-owned TNT minecart positions so enemy-cart
 * radar and Snap-Snipe never target our own carts.
 */
public final class OwnedCartTracker {

    private static final long TTL_MS = 8000L;
    private static final double MATCH_DIST_SQ = 1.25 * 1.25;

    private record Entry(Vec3 pos, long timestamp) {}

    private static final List<Entry> OWNED = new ArrayList<>();

    private OwnedCartTracker() {}

    public static void recordOwnCart(BlockPos railPos) {
        if (railPos == null) return;
        prune();
        OWNED.add(new Entry(Vec3.atBottomCenterOf(railPos), System.currentTimeMillis()));
    }

    public static boolean isOwnCart(Vec3 entityPos) {
        if (entityPos == null) return false;
        prune();
        for (Entry e : OWNED) {
            if (e.pos().distanceToSqr(entityPos) <= MATCH_DIST_SQ) {
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        OWNED.clear();
    }

    private static void prune() {
        long now = System.currentTimeMillis();
        Iterator<Entry> it = OWNED.iterator();
        while (it.hasNext()) {
            if (now - it.next().timestamp() > TTL_MS) {
                it.remove();
            }
        }
    }
}
