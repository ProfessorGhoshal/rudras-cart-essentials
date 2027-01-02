package com.rudra.rudycartconfig;

import com.rudra.rudylib.RudyAssistantBridge;
import com.rudra.rudylib.RudyConfig;
import com.rudra.rudylib.RudyHudBridge;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public class RudyCartConfigScreen extends Screen {
    private enum Tab {
        TOTEM("Totem"),
        CARTS("Carts"),
        SIGHT("Sight"),
        QUICK("Quick"),
        HUD("HUD"),
        TECH("Tech"),
        EXTRA("Extra"),
        ASSIST("Assist"),
        GUIDE("Guide");

        final String label;
        Tab(String label) { this.label = label; }
    }

    private final Screen parent;
    private Tab currentTab = Tab.TOTEM;
    private int guidePage = 0;

    public RudyCartConfigScreen(Screen parent) {
        super(Component.translatable("screen.rudycartconfig.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();

        RudyConfig cfg = RudyConfig.INSTANCE;
        int cx = this.width / 2;

        Tab[] tabs = Tab.values();
        int totalTabW = Math.min(this.width - 12, 490);
        int tabGap = 2;
        int tabW = (totalTabW - tabGap * (tabs.length - 1)) / tabs.length;
        int tabX = cx - totalTabW / 2;
        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            Button b = Button.builder(
                    Component.literal(tab.label),
                    btn -> {
                        currentTab = tab;
                        this.rebuildWidgets();
                    }
            ).bounds(tabX + i * (tabW + tabGap), 21, tabW, 20).build();
            b.active = tab != currentTab;
            this.addRenderableWidget(b);
        }

        int colW = Math.min(200, (this.width - 36) / 2);
        int leftX = cx - colW - 4;
        int rightX = cx + 4;
        int y0 = 45;
        int rowStep = (this.height < 268) ? 20 : 22;

        switch (currentTab) {
            case TOTEM -> {
                addToggle(leftX, y0, colW, "Auto-Totem", () -> cfg.autoTotemEnabled, v -> cfg.autoTotemEnabled = v);
                addStepper(rightX, y0, colW, "Delay: " + cfg.autoTotemDelayTicks + "t",
                        () -> cfg.autoTotemDelayTicks--, () -> cfg.autoTotemDelayTicks++);
                addToggle(leftX, y0 + rowStep, colW, "Low-HP Mode", () -> cfg.autoTotemLowHpEnabled, v -> cfg.autoTotemLowHpEnabled = v);
                addStepper(rightX, y0 + rowStep, colW, "At: " + cfg.autoTotemLowHpHearts + " hearts",
                        () -> cfg.autoTotemLowHpHearts--, () -> cfg.autoTotemLowHpHearts++);
                addToggle(leftX, y0 + rowStep * 2, colW, "Toggle Msg", () -> cfg.autoTotemNotify, v -> cfg.autoTotemNotify = v);
            }
            case CARTS -> {
                addToggle(leftX, y0, colW, "X-Bow Cart", () -> cfg.xbowCartEnabled, v -> cfg.xbowCartEnabled = v);
                addToggle(rightX, y0, colW, "Step Fallback", () -> cfg.xbowStepFallback, v -> cfg.xbowStepFallback = v);
                addToggle(leftX, y0 + rowStep, colW, "Auto-Reload", () -> cfg.autoReloadEnabled, v -> cfg.autoReloadEnabled = v);
                addStepper(rightX, y0 + rowStep, colW, "Reload: " + cfg.autoReloadDelayTicks + "t",
                        () -> cfg.autoReloadDelayTicks--, () -> cfg.autoReloadDelayTicks++);
                addToggle(leftX, y0 + rowStep * 2, colW, "Blast Guard", () -> cfg.blastGuardEnabled, v -> cfg.blastGuardEnabled = v);
                addStepper(rightX, y0 + rowStep * 2, colW,
                        String.format(Locale.ROOT, "Guard: %.1fm", cfg.blastGuardMinDistance),
                        () -> cfg.blastGuardMinDistance -= 0.1, () -> cfg.blastGuardMinDistance += 0.1);
                addToggle(leftX, y0 + rowStep * 3, colW, "Require Totem", () -> cfg.requireTotemForBlast, v -> cfg.requireTotemForBlast = v);
                addToggle(rightX, y0 + rowStep * 3, colW, "Reload Msg", () -> cfg.xbowReloadNotify, v -> cfg.xbowReloadNotify = v);
                addToggle(leftX, y0 + rowStep * 4, colW, "Insta-Cart", () -> cfg.instaCartEnabled, v -> cfg.instaCartEnabled = v);
                addStepper(rightX, y0 + rowStep * 4, colW, "Bow: " + cfg.instaCartPowerTicks + "t",
                        () -> cfg.instaCartPowerTicks--, () -> cfg.instaCartPowerTicks++);
                addToggle(leftX, y0 + rowStep * 5, colW, "Guard Block", () -> cfg.guardBlockEnabled, v -> cfg.guardBlockEnabled = v);
                addToggle(rightX, y0 + rowStep * 5, colW, "Slope Guard", () -> cfg.guardBlockSlopeEnabled, v -> cfg.guardBlockSlopeEnabled = v);
                addCycle(leftX, y0 + rowStep * 6, colW,
                        "Pick: " + RudyConfig.guardPriorityName(cfg.guardBlockPriority),
                        () -> cfg.guardBlockPriority++);
                addStepper(rightX, y0 + rowStep * 6, colW,
                        "Stack: " + cfg.cartStackCount + "x",
                        () -> cfg.cartStackCount = Math.max(1, cfg.cartStackCount - 1),
                        () -> cfg.cartStackCount = Math.min(4, cfg.cartStackCount + 1));
            }
            case SIGHT -> {
                addToggle(leftX, y0, colW, "Cart Sight", () -> cfg.cartSightEnabled, v -> cfg.cartSightEnabled = v);
                addToggle(rightX, y0, colW, "Hold-to-Show", () -> cfg.cartSightHoldOnly, v -> cfg.cartSightHoldOnly = v);
                addToggle(leftX, y0 + rowStep, colW, "Rail Box", () -> cfg.cartSightShowRail, v -> cfg.cartSightShowRail = v);
                addToggle(rightX, y0 + rowStep, colW, "Fire Box", () -> cfg.cartSightShowFire, v -> cfg.cartSightShowFire = v);
                addToggle(leftX, y0 + rowStep * 2, colW, "Bow Arc", () -> cfg.cartSightShowArc, v -> cfg.cartSightShowArc = v);
                addToggle(rightX, y0 + rowStep * 2, colW, "Safe Ring", () -> cfg.cartSightShowSafeRing, v -> cfg.cartSightShowSafeRing = v);
                addToggle(leftX, y0 + rowStep * 3, colW, "Box Fill", () -> cfg.cartSightShowFill, v -> cfg.cartSightShowFill = v);
                addToggle(rightX, y0 + rowStep * 3, colW, "Through Walls", () -> cfg.cartSightAlwaysOnTop, v -> cfg.cartSightAlwaysOnTop = v);
                addStepper(leftX, y0 + rowStep * 4, colW,
                        String.format(Locale.ROOT, "Line: %.1fpx", cfg.cartSightLineWidth),
                        () -> cfg.cartSightLineWidth -= 0.5f, () -> cfg.cartSightLineWidth += 0.5f);
                addStepper(rightX, y0 + rowStep * 4, colW,
                        String.format(Locale.ROOT, "Fill: %.0f%%", cfg.cartSightFillOpacity * 100f),
                        () -> cfg.cartSightFillOpacity -= 0.05f, () -> cfg.cartSightFillOpacity += 0.05f);
                addCycle(leftX, y0 + rowStep * 5, colW,
                        "Rail: " + RudyConfig.railColorName(cfg.cartSightRailColor),
                        () -> cfg.cartSightRailColor++);
                addCycle(rightX, y0 + rowStep * 5, colW,
                        "Blk/Fire: " + RudyConfig.blockedColorName(cfg.cartSightBlockedColor)
                                + "/" + RudyConfig.fireColorName(cfg.cartSightFireColor),
                        () -> {
                            cfg.cartSightBlockedColor++;
                            cfg.cartSightFireColor++;
                        });
                addToggle(leftX, y0 + rowStep * 6, colW, "Guard Box", () -> cfg.cartSightShowGuard, v -> cfg.cartSightShowGuard = v);
                addToggle(rightX, y0 + rowStep * 6, colW, "Impact Dot", () -> cfg.cartSightImpactDot, v -> cfg.cartSightImpactDot = v);
            }
            case QUICK -> {
                addToggle(leftX, y0, colW, "X-Loader", () -> cfg.xLoaderEnabled, v -> cfg.xLoaderEnabled = v);
                addToggle(rightX, y0, colW, "Ready Chime", () -> cfg.xLoaderSoundCue, v -> cfg.xLoaderSoundCue = v);
                addStepper(leftX, y0 + rowStep, colW,
                        String.format(Locale.ROOT, "Vol: %.0f%%", cfg.xLoaderChimeVolume * 100f),
                        () -> cfg.xLoaderChimeVolume -= 0.05f, () -> cfg.xLoaderChimeVolume += 0.05f);
                addStepper(rightX, y0 + rowStep, colW,
                        String.format(Locale.ROOT, "Pitch: %.2f", cfg.xLoaderChimePitch),
                        () -> cfg.xLoaderChimePitch -= 0.05f, () -> cfg.xLoaderChimePitch += 0.05f);
                this.addRenderableWidget(Button.builder(Component.literal("Test Chime"), btn -> {
                    if (this.minecraft != null) {
                        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                                SoundEvents.EXPERIENCE_ORB_PICKUP,
                                cfg.xLoaderChimePitch,
                                cfg.xLoaderChimeVolume
                        ));
                    }
                }).bounds(leftX, y0 + rowStep * 2, colW, 20).build());
                addCycle(rightX, y0 + rowStep * 2, colW, "Active Kit: " + cfg.kitActiveSlot,
                        () -> cfg.kitActiveSlot = (cfg.kitActiveSlot % 3) + 1);
                addToggle(leftX, y0 + rowStep * 3, colW, "Kit Toast", () -> cfg.kitNotify, v -> cfg.kitNotify = v);
            }
            case HUD -> {
                addToggle(leftX, y0, colW, "Cart HUD", () -> cfg.hudEnabled, v -> cfg.hudEnabled = v);
                addCycle(rightX, y0, colW,
                        "Layout: " + (cfg.hudHorizontal ? "Horizontal" : "Vertical"),
                        () -> cfg.hudHorizontal = !cfg.hudHorizontal);
                addCycle(leftX, y0 + rowStep, colW, "Corner: " + RudyConfig.anchorName(cfg.hudAnchor),
                        () -> cfg.hudAnchor++);
                addToggle(rightX, y0 + rowStep, colW, "Hide Creative", () -> cfg.hudHideInCreative, v -> cfg.hudHideInCreative = v);
                addToggle(leftX, y0 + rowStep * 2, colW, "Show Totems", () -> cfg.hudShowTotems, v -> cfg.hudShowTotems = v);
                addToggle(rightX, y0 + rowStep * 2, colW, "Show F&S", () -> cfg.hudShowFlintDurability, v -> cfg.hudShowFlintDurability = v);
                addToggle(leftX, y0 + rowStep * 3, colW, "Show X-Bow", () -> cfg.hudShowCrossbowState, v -> cfg.hudShowCrossbowState = v);
                addStepper(rightX, y0 + rowStep * 3, colW, "Low Warn: " + cfg.hudLowStockThreshold,
                        () -> cfg.hudLowStockThreshold--, () -> cfg.hudLowStockThreshold++);
                addToggle(leftX, y0 + rowStep * 4, colW, "Cart Counter", () -> cfg.statsEnabled, v -> cfg.statsEnabled = v);
                addToggle(rightX, y0 + rowStep * 4, colW, "Show Pace", () -> cfg.statsShowPace, v -> cfg.statsShowPace = v);
                addStepper(leftX, y0 + rowStep * 5, colW, "Edge X: " + cfg.hudOffsetX + "px",
                        () -> cfg.hudOffsetX -= 2, () -> cfg.hudOffsetX += 2);
                this.addRenderableWidget(Button.builder(Component.literal("Reset Counter"),
                        btn -> RudyHudBridge.triggerStatsReset())
                        .bounds(rightX, y0 + rowStep * 5, colW, 20).build());
            }
            case TECH -> {
                addToggle(leftX, y0, colW, "Stack Buffer", () -> cfg.stackBlastBuffer, v -> cfg.stackBlastBuffer = v);
                addToggle(rightX, y0, colW, "Auto Tanky", () -> cfg.stackAutoTanky, v -> cfg.stackAutoTanky = v);
                addToggle(leftX, y0 + rowStep, colW, "Wet Rail Alert", () -> cfg.wetCartAlertEnabled, v -> cfg.wetCartAlertEnabled = v);
                addToggle(rightX, y0 + rowStep, colW, "Blast Calc", () -> cfg.blastCalcEnabled, v -> cfg.blastCalcEnabled = v);
                addToggle(leftX, y0 + rowStep * 2, colW, "Cart Snipe", () -> cfg.cartSnipeEnabled, v -> cfg.cartSnipeEnabled = v);
                addToggle(rightX, y0 + rowStep * 2, colW, "Pop Counter", () -> cfg.popCounterEnabled, v -> cfg.popCounterEnabled = v);
                addToggle(leftX, y0 + rowStep * 3, colW, "Reverse-Cart", () -> cfg.reverseCartEnabled, v -> cfg.reverseCartEnabled = v);
                addToggle(rightX, y0 + rowStep * 3, colW, "Web-Cart", () -> cfg.webCartEnabled, v -> cfg.webCartEnabled = v);
                addToggle(leftX, y0 + rowStep * 4, colW, "Pearl Radar", () -> cfg.pearlCartEnabled, v -> cfg.pearlCartEnabled = v);
                addToggle(rightX, y0 + rowStep * 4, colW, "Pearl-Flank", () -> cfg.pearlFlankEnabled, v -> cfg.pearlFlankEnabled = v);
                addToggle(leftX, y0 + rowStep * 5, colW, "Clean-Pop", () -> cfg.cleanPopEnabled, v -> cfg.cleanPopEnabled = v);
                addToggle(rightX, y0 + rowStep * 5, colW, "Low-Smoke", () -> cfg.lowSmokeEnabled, v -> cfg.lowSmokeEnabled = v);
            }
            case EXTRA -> {
                addCycle(leftX, y0, colW, "Theme: " + RudyConfig.themeName(cfg.suiteTheme),
                        () -> cfg.suiteTheme++);
                addToggle(rightX, y0, colW, "Reticle Dots", () -> cfg.reticleEnabled, v -> cfg.reticleEnabled = v);
                addToggle(leftX, y0 + rowStep, colW, "Bow Bar", () -> cfg.reticleBowBar, v -> cfg.reticleBowBar = v);
                addToggle(rightX, y0 + rowStep, colW, "Angle Tag", () -> cfg.reticleAngleTag, v -> cfg.reticleAngleTag = v);
                addToggle(leftX, y0 + rowStep * 2, colW, "Slot Lock (Q)", () -> cfg.slotLockEnabled, v -> cfg.slotLockEnabled = v);
                addToggle(rightX, y0 + rowStep * 2, colW, "Combo Strip", () -> cfg.seqStripEnabled, v -> cfg.seqStripEnabled = v);
                addToggle(leftX, y0 + rowStep * 3, colW, "Low Alerts", () -> cfg.alertsEnabled, v -> cfg.alertsEnabled = v);
                addStepper(rightX, y0 + rowStep * 3, colW, "Cooldown: " + cfg.alertCooldownSec + "s",
                        () -> cfg.alertCooldownSec--, () -> cfg.alertCooldownSec++);
                addToggle(leftX, y0 + rowStep * 4, colW, "Feel Tick", () -> cfg.feelTickEnabled, v -> cfg.feelTickEnabled = v);
                addToggle(rightX, y0 + rowStep * 4, colW, "Feel Flash", () -> cfg.feelFlashEnabled, v -> cfg.feelFlashEnabled = v);
                addToggle(leftX, y0 + rowStep * 5, colW, "Blast Calm", () -> cfg.feelCalmEnabled, v -> cfg.feelCalmEnabled = v);
                addToggle(rightX, y0 + rowStep * 5, colW, "Join Reset", () -> cfg.statsAutoResetOnJoin, v -> cfg.statsAutoResetOnJoin = v);
                addToggle(leftX, y0 + rowStep * 6, colW, "Clear Dot", () -> cfg.reticleClearIndicator, v -> cfg.reticleClearIndicator = v);
            }
            case ASSIST -> {
                addToggle(leftX, y0, colW, "Assistant", () -> cfg.assistantEnabled, v -> cfg.assistantEnabled = v);
                addToggle(rightX, y0, colW, "Auto Summary", () -> cfg.assistantAutoOpenSummary, v -> cfg.assistantAutoOpenSummary = v);

                int pGap = 6;
                int pW = (colW * 2 + 8 - pGap * 2) / 3;
                int py = y0 + rowStep * 2;
                this.addRenderableWidget(Button.builder(Component.literal("Practice"), btn -> {
                    cfg.applyPresetPractice();
                    this.rebuildWidgets();
                }).bounds(leftX, py, pW, 20).build());
                this.addRenderableWidget(Button.builder(Component.literal("Duel"), btn -> {
                    cfg.applyPresetDuel();
                    this.rebuildWidgets();
                }).bounds(leftX + pW + pGap, py, pW, 20).build());
                this.addRenderableWidget(Button.builder(Component.literal("Minimal"), btn -> {
                    cfg.applyPresetMinimal();
                    this.rebuildWidgets();
                }).bounds(leftX + (pW + pGap) * 2, py, pW, 20).build());
            }
            case GUIDE -> {
                List<KeyMapping> keys = getSuiteKeyMappings();
                int perPage = Math.max(6, Math.min(12, ((this.height - 132) / 12) * 2));
                int totalPages = Math.max(1, (keys.size() + perPage - 1) / perPage);
                guidePage = Math.max(0, Math.min(totalPages - 1, guidePage));

                int btnY = this.height - 72;
                int navW = 48;
                int openW = 128;
                int gap = 6;
                int startNavX = cx - (navW * 2 + openW + gap * 2) / 2;

                Button prev = Button.builder(Component.literal("< Prev"), btn -> {
                    guidePage = Math.max(0, guidePage - 1);
                    this.rebuildWidgets();
                }).bounds(startNavX, btnY, navW, 20).build();
                prev.active = guidePage > 0;
                this.addRenderableWidget(prev);

                this.addRenderableWidget(Button.builder(Component.literal("Open Key Binds"), btn -> {
                    if (this.minecraft != null) {
                        this.minecraft.gui.setScreen(new KeyBindsScreen(this, this.minecraft.options));
                    }
                }).bounds(startNavX + navW + gap, btnY, openW, 20).build());

                Button next = Button.builder(Component.literal("Next >"), btn -> {
                    guidePage = Math.min(totalPages - 1, guidePage + 1);
                    this.rebuildWidgets();
                }).bounds(startNavX + navW + gap + openW + gap, btnY, navW, 20).build();
                next.active = guidePage < totalPages - 1;
                this.addRenderableWidget(next);
            }
        }

        if (RudyAssistantBridge.isAvailable()) {
            int row1Y = this.height - 46;
            boolean active = RudyAssistantBridge.isSessionActive();
            int wSession = 132, wSummary = 112, gap = 6;
            int startX = cx - (wSession + wSummary + gap) / 2;

            this.addRenderableWidget(Button.builder(
                    Component.literal(active ? "End Session" : "Start Session"),
                    btn -> {
                        if (RudyAssistantBridge.isSessionActive()) RudyAssistantBridge.endSession(this);
                        else {
                            RudyAssistantBridge.startSession();
                            this.rebuildWidgets();
                        }
                    }
            ).bounds(startX, row1Y, wSession, 20).build());

            this.addRenderableWidget(Button.builder(
                    Component.literal("View Summary"),
                    btn -> RudyAssistantBridge.openSummary(this)
            ).bounds(startX + wSession + gap, row1Y, wSummary, 20).build());
        }

        int row2Y = this.height - 23;
        int wReset = 104, wDone = 116, gap = 6;
        int bx = cx - (wReset + wDone + gap) / 2;

        this.addRenderableWidget(Button.builder(Component.literal("Reset Tab"), btn -> {
            resetCurrentTab(cfg);
            RudyConfig.save();
            this.rebuildWidgets();
        }).bounds(bx, row2Y, wReset, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Done"), btn -> {
            RudyConfig.save();
            if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
        }).bounds(bx + wReset + gap, row2Y, wDone, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        String title = "Rudy's Cart Config  (v1.2.0)";
        graphics.text(this.font, title, (this.width - this.font.width(title)) / 2, 8, 0xFFFFFFFF, true);

        if (currentTab == Tab.ASSIST) {
            String hint = "One-Click Suite Presets";
            graphics.text(this.font, hint, (this.width - this.font.width(hint)) / 2, 76, 0xFFAAAAAA, true);
        } else if (currentTab == Tab.GUIDE) {
            renderGuideTab(graphics);
        }
    }

    private void renderGuideTab(GuiGraphicsExtractor graphics) {
        List<KeyMapping> keys = getSuiteKeyMappings();
        int boundCount = 0;
        for (KeyMapping km : keys) {
            if (!km.isUnbound()) boundCount++;
        }

        int cx = this.width / 2;
        String header = "Keybinds: " + boundCount + "/" + keys.size() + " bound  ·  All 24 modules active";
        graphics.text(this.font, header, cx - this.font.width(header) / 2, 48, 0xFF00E5FF, true);

        int colW = Math.min(206, (this.width - 32) / 2);
        int leftX = cx - colW - 6;
        int rightX = cx + 6;
        int listY = 64;
        int rowH = 12;
        int rowsPerCol = Math.max(3, Math.min(6, (this.height - 140) / rowH));
        int perPage = rowsPerCol * 2;
        int totalPages = Math.max(1, (keys.size() + perPage - 1) / perPage);
        int page = Math.max(0, Math.min(totalPages - 1, guidePage));
        int start = page * perPage;
        int end = Math.min(keys.size(), start + perPage);

        for (int i = start; i < end; i++) {
            KeyMapping km = keys.get(i);
            int local = i - start;
            int col = local / rowsPerCol;
            int row = local % rowsPerCol;
            int x = (col == 0) ? leftX : rightX;
            int y = listY + row * rowH;

            String name = prettyKeyName(km);
            boolean unbound = km.isUnbound();
            String keyText = unbound ? "Unbound" : km.getTranslatedKeyMessage().getString();
            int keyColor = unbound ? 0xFF888888 : 0xFF55FF55;

            int maxNameW = Math.max(60, colW - this.font.width(keyText) - 8);
            while (this.font.width(name) > maxNameW && name.length() > 4) {
                name = name.substring(0, name.length() - 2) + "…";
            }

            graphics.text(this.font, name, x, y, 0xFFE0E0E0, true);
            graphics.text(this.font, keyText, x + colW - this.font.width(keyText), y, keyColor, true);
        }

        String footer = "Page " + (page + 1) + "/" + totalPages
                + "  ·  Lime=Strong Guard, Amber=Fragile, Cyan=Blind-Spot";
        graphics.text(this.font, footer, cx - this.font.width(footer) / 2, this.height - 86, 0xFFAAAAAA, true);
    }

    private List<KeyMapping> getSuiteKeyMappings() {
        List<KeyMapping> out = new ArrayList<>();
        if (this.minecraft == null || this.minecraft.options == null) {
            return out;
        }
        for (KeyMapping km : this.minecraft.options.keyMappings) {
            String id = km.getName();
            if (id.startsWith("key.rudy") || id.startsWith("key.xbowcart") || id.startsWith("key.instacart")) {
                out.add(km);
            }
        }
        out.sort(Comparator.comparing(RudyCartConfigScreen::prettyKeyName));
        return out;
    }

    private static String prettyKeyName(KeyMapping km) {
        String translated = Component.translatable(km.getName()).getString();
        if (!translated.equals(km.getName())) {
            return translated;
        }
        String raw = km.getName().replace("key.", "").replace('.', ' ').replace('_', ' ');
        return raw.substring(0, 1).toUpperCase(Locale.ROOT) + raw.substring(1);
    }

    @Override
    public void onClose() {
        RudyConfig.save();
        if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
    }

    private void addToggle(int x, int y, int width, String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        boolean val = getter.getAsBoolean();
        this.addRenderableWidget(Button.builder(
                Component.literal(label + ": " + (val ? "ON" : "OFF")),
                btn -> {
                    setter.accept(!getter.getAsBoolean());
                    RudyConfig.save();
                    this.rebuildWidgets();
                }
        ).bounds(x, y, width, 20).build());
    }

    private void addCycle(int x, int y, int width, String text, Runnable action) {
        this.addRenderableWidget(Button.builder(Component.literal(text), btn -> {
            action.run();
            RudyConfig.save();
            this.rebuildWidgets();
        }).bounds(x, y, width, 20).build());
    }

    private void addStepper(int x, int y, int width, String label, Runnable dec, Runnable inc) {
        int stepW = 22, gap = 2, midW = width - stepW * 2 - gap * 2;
        this.addRenderableWidget(Button.builder(Component.literal("-"), btn -> {
            dec.run();
            RudyConfig.save();
            this.rebuildWidgets();
        }).bounds(x, y, stepW, 20).build());

        Button mid = Button.builder(Component.literal(label), btn -> {})
                .bounds(x + stepW + gap, y, midW, 20).build();
        mid.active = false;
        this.addRenderableWidget(mid);

        this.addRenderableWidget(Button.builder(Component.literal("+"), btn -> {
            inc.run();
            RudyConfig.save();
            this.rebuildWidgets();
        }).bounds(x + stepW + gap + midW + gap, y, stepW, 20).build());
    }

    private void resetCurrentTab(RudyConfig cfg) {
        switch (currentTab) {
            case TOTEM -> {
                cfg.autoTotemEnabled = true;
                cfg.autoTotemDelayTicks = 15;
                cfg.autoTotemNotify = true;
                cfg.autoTotemLowHpEnabled = false;
                cfg.autoTotemLowHpHearts = 6;
            }
            case CARTS -> {
                cfg.xbowCartEnabled = true;
                cfg.xbowStepFallback = true;
                cfg.autoReloadEnabled = true;
                cfg.autoReloadDelayTicks = 2;
                cfg.blastGuardEnabled = false;
                cfg.blastGuardMinDistance = 2.0;
                cfg.requireTotemForBlast = false;
                cfg.xbowReloadNotify = true;
                cfg.instaCartEnabled = true;
                cfg.instaCartPowerTicks = 3;
                cfg.guardBlockEnabled = true;
                cfg.guardBlockSlopeEnabled = true;
                cfg.guardBlockPriority = 0;
                cfg.cartStackCount = 1;
            }
            case SIGHT -> {
                cfg.cartSightEnabled = true;
                cfg.cartSightHoldOnly = true;
                cfg.cartSightShowRail = true;
                cfg.cartSightShowFire = true;
                cfg.cartSightShowFill = true;
                cfg.cartSightShowArc = true;
                cfg.cartSightShowSafeRing = false;
                cfg.cartSightAlwaysOnTop = false;
                cfg.cartSightLineWidth = 2.0f;
                cfg.cartSightFillOpacity = 0.18f;
                cfg.cartSightRailColor = 0;
                cfg.cartSightBlockedColor = 0;
                cfg.cartSightFireColor = 0;
                cfg.cartSightShowGuard = true;
                cfg.cartSightImpactDot = true;
            }
            case QUICK -> {
                cfg.xLoaderEnabled = true;
                cfg.xLoaderSoundCue = true;
                cfg.xLoaderChimeVolume = 0.45f;
                cfg.xLoaderChimePitch = 1.35f;
                cfg.kitNotify = true;
                cfg.kitActiveSlot = 1;
            }
            case HUD -> {
                cfg.hudEnabled = true;
                cfg.hudHorizontal = true;
                cfg.hudAnchor = 0;
                cfg.hudShowBackground = true;
                cfg.hudHideInCreative = false;
                cfg.hudShowTotems = true;
                cfg.hudShowFlintDurability = true;
                cfg.hudShowCrossbowState = true;
                cfg.hudLowStockThreshold = 5;
                cfg.hudOffsetX = 4;
                cfg.hudOffsetY = 4;
                cfg.statsEnabled = true;
                cfg.statsShowPace = true;
            }
            case TECH -> {
                cfg.stackBlastBuffer = true;
                cfg.stackAutoTanky = true;
                cfg.wetCartAlertEnabled = true;
                cfg.blastCalcEnabled = true;
                cfg.cartSnipeEnabled = true;
                cfg.popCounterEnabled = true;
                cfg.reverseCartEnabled = true;
                cfg.webCartEnabled = true;
                cfg.pearlCartEnabled = true;
                cfg.pearlFlankEnabled = true;
                cfg.cleanPopEnabled = true;
                cfg.lowSmokeEnabled = true;
            }
            case EXTRA -> {
                cfg.suiteTheme = 0;
                cfg.reticleEnabled = true;
                cfg.reticleBowBar = true;
                cfg.reticleAngleTag = false;
                cfg.reticleClearIndicator = true;
                cfg.slotLockEnabled = true;
                cfg.seqStripEnabled = false;
                cfg.alertsEnabled = false;
                cfg.alertCooldownSec = 8;
                cfg.feelTickEnabled = false;
                cfg.feelFlashEnabled = false;
                cfg.feelCalmEnabled = false;
                cfg.statsAutoResetOnJoin = false;
            }
            case ASSIST, GUIDE -> {
                cfg.assistantEnabled = true;
                cfg.assistantAutoOpenSummary = true;
            }
        }
    }
}
