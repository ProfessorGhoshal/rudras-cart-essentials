package com.rudra.rudyblastcalc;

import com.rudra.rudylib.BlastMathUtils;
import com.rudra.rudylib.GuardBlockUtils;
import com.rudra.rudylib.InventoryUtils;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.TargetingUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BlastCalcClient implements ClientModInitializer {

    private record FoeRing(Vec3 pos, int colorRgb) {}

    private static boolean hasPrediction = false;
    private static float cachedSelfDmg = 0.0f;
    private static float cachedFoeDmg = 0.0f;
    private static boolean cachedHasFoe = false;
    private static boolean cachedFoeShielded = false;
    private static Vec3 cachedBlastPos = null;
    private static final List<FoeRing> cachedRings = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            if (!cfg.blastCalcEnabled || mc.player == null || mc.level == null) {
                clear();
                return;
            }

            ItemStack main = mc.player.getMainHandItem();
            boolean holdingWeapon = main.getItem() instanceof CrossbowItem
                    || (main.getItem() instanceof BowItem && hasFlame(main))
                    || main.is(Items.TNT_MINECART);
            if (!holdingWeapon || InventoryUtils.findHotbarSlot(
                    mc.player.getInventory(), s -> s.is(Items.TNT_MINECART)) == -1) {
                clear();
                return;
            }

            TargetingUtils.CartPlan basePlan = TargetingUtils.findCartPlan(mc.player, mc.level);
            if (basePlan == null) {
                clear();
                return;
            }

            BlockPos railPos;
            BlockPos guardPos;
            if (main.getItem() instanceof BowItem && hasFlame(main)) {
                railPos = basePlan.railPos();
                guardPos = (cfg.guardBlockEnabled && GuardBlockUtils.findGuardBlockSlot(mc.player.getInventory()) != -1)
                        ? GuardBlockUtils.findInstaGuardBlockPos(mc.player, mc.level, railPos)
                        : null;
            } else {
                GuardBlockUtils.XbowPlanResult resolved = GuardBlockUtils.resolveXbowPlan(
                        mc.player, mc.level, basePlan, cfg.guardBlockEnabled);
                if (resolved == null) {
                    clear();
                    return;
                }
                railPos = resolved.railPos();
                guardPos = resolved.guardPos();
            }

            Vec3 blastPos = Vec3.atBottomCenterOf(railPos).add(0.0, 0.35, 0.0);
            int stacks = Math.max(1, cfg.cartStackCount);

            cachedBlastPos = blastPos;
            cachedSelfDmg = BlastMathUtils.estimateCartDamage(
                    mc.level, blastPos, mc.player, guardPos, stacks, false);
            cachedRings.clear();
            cachedHasFoe = false;
            cachedFoeShielded = false;
            cachedFoeDmg = 0.0f;

            double bestDistSq = 12.0 * 12.0;
            for (Player foe : mc.level.players()) {
                if (foe == mc.player || !foe.isAlive()) continue;
                double dSq = foe.distanceToSqr(blastPos);
                if (dSq > 144.0) continue;

                boolean shielded = BlastMathUtils.isShieldBlockingExplosion(foe, blastPos);
                float dmg = BlastMathUtils.estimateCartDamage(
                        mc.level, blastPos, foe, null, stacks, true);
                int ringRgb = shielded ? 0x00E5FF
                        : (dmg >= 20.0f ? 0xFF3333 : (dmg >= 8.0f ? 0xFFAA00 : 0x55FF88));
                cachedRings.add(new FoeRing(foe.position(), ringRgb));

                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    cachedHasFoe = true;
                    cachedFoeDmg = dmg;
                    cachedFoeShielded = shielded;
                }
            }
            hasPrediction = true;
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("rudyblastcalc", "predictor"),
                BlastCalcClient::renderHud
        );

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            RudyConfig cfg = RudyConfig.INSTANCE;
            Minecraft mc = Minecraft.getInstance();
            if (!cfg.blastCalcEnabled || !hasPrediction || mc.player == null) return;

            // Enemy Foot-Ring Pop Radar
            for (FoeRing ring : cachedRings) {
                GizmoStyle style = GizmoStyle.strokeAndFill(
                        RudyConfig.argb(ring.colorRgb(), 0.90f), 1.8f, RudyConfig.argb(ring.colorRgb(), 0.25f));
                double py = ring.pos().y + 0.05;
                int segs = 12;
                double r = 0.75;
                for (int i = 0; i < segs; i++) {
                    double ang = (Math.PI * 2.0 * i) / segs;
                    double dx = ring.pos().x + Math.cos(ang) * r;
                    double dz = ring.pos().z + Math.sin(ang) * r;
                    Gizmos.cuboid(new AABB(dx - 0.05, py - 0.015, dz - 0.05,
                            dx + 0.05, py + 0.015, dz + 0.05), style);
                }
            }

            // Self Cart-Boost Escape Vector
            Vec3 blast = cachedBlastPos;
            if (blast != null) {
                Vec3 away = mc.player.position().subtract(blast);
                double horiz = Math.hypot(away.x, away.z);
                if (horiz > 0.2 && horiz < 6.0) {
                    double nx = away.x / horiz;
                    double nz = away.z / horiz;
                    double strength = Math.max(0.4, (6.0 - horiz) / 4.0);
                    GizmoStyle arrowStyle = GizmoStyle.strokeAndFill(
                            RudyConfig.argb(0xE8F4FF, 0.75f), 1.4f, RudyConfig.argb(0x00E5FF, 0.35f));
                    Vec3 start = mc.player.position().add(0.0, 0.25, 0.0);
                    for (int i = 1; i <= 4; i++) {
                        double t = i * 0.45 * strength;
                        double yArc = Math.sin(i * 0.55) * 0.35 * strength;
                        double px = start.x + nx * t;
                        double py = start.y + yArc;
                        double pz = start.z + nz * t;
                        Gizmos.cuboid(new AABB(px - 0.04, py - 0.04, pz - 0.04,
                                px + 0.04, py + 0.04, pz + 0.04), arrowStyle);
                    }
                }
            }
        });
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!RudyConfig.INSTANCE.blastCalcEnabled || !hasPrediction || mc.player == null) return;

        float selfHearts = cachedSelfDmg / 2.0f;
        String selfTxt = String.format(Locale.ROOT, "YOU -%.1f", selfHearts);
        int selfCol = (selfHearts >= 6.0f) ? 0xFFFF4444 : (selfHearts >= 3.0f ? 0xFFFFAA00 : 0xFF55FF55);

        String foeTxt = "";
        int foeCol = 0xFFAAAAAA;
        if (cachedHasFoe) {
            if (cachedFoeShielded) {
                foeTxt = "  |  FOE SHIELD";
                foeCol = 0xFF00E5FF;
            } else {
                float foeHearts = cachedFoeDmg / 2.0f;
                foeTxt = String.format(Locale.ROOT, "  |  FOE -%.1f", foeHearts);
                foeCol = (cachedFoeDmg >= 20.0f) ? 0xFFFF3333 : (cachedFoeDmg >= 8.0f ? 0xFFFFAA00 : 0xFFE0E0E0);
            }
        }

        int totalW = mc.font.width(selfTxt) + mc.font.width(foeTxt);
        int x = (graphics.guiWidth() - totalW) / 2;
        int y = graphics.guiHeight() / 2 + 26;

        graphics.fill(x - 3, y - 2, x + totalW + 3, y + 10, 0x80000000);
        graphics.text(mc.font, selfTxt, x, y, selfCol, true);
        if (!foeTxt.isEmpty()) {
            graphics.text(mc.font, foeTxt, x + mc.font.width(selfTxt), y, foeCol, true);
        }
    }

    private static void clear() {
        hasPrediction = false;
        cachedBlastPos = null;
        cachedRings.clear();
    }

    private static boolean hasFlame(ItemStack stack) {
        ItemEnchantments ench = stack.get(DataComponents.ENCHANTMENTS);
        if (ench == null) return false;
        for (var holder : ench.keySet()) {
            if (holder.is(Enchantments.FLAME) && ench.getLevel(holder) > 0) return true;
        }
        return false;
    }
}
