package com.rudra.rudycartassistant;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class CartSummaryScreen extends Screen {
    private final Screen parent;
    private int viewIndex = -1;
    private long copiedUntilMs = 0;

    public CartSummaryScreen(Screen parent) {
        super(Component.translatable("screen.rudycartassistant.summary"));
        this.parent = parent;
    }

    private AssistantStore.SessionRecord getViewedSession() {
        List<AssistantStore.SessionRecord> hist = AssistantStore.getData().history;
        if (viewIndex >= 0 && viewIndex < hist.size()) return hist.get(viewIndex);
        return AssistantStore.getFocusSession();
    }

    private AssistantStore.SessionRecord getCompareSession() {
        List<AssistantStore.SessionRecord> hist = AssistantStore.getData().history;
        if (viewIndex >= 0 && viewIndex < hist.size()) return viewIndex >= 1 ? hist.get(viewIndex - 1) : null;
        return AssistantStore.getPreviousSession();
    }

    @Override
    protected void init() {
        super.init();

        List<AssistantStore.SessionRecord> hist = AssistantStore.getData().history;
        int btnY = this.height - 26;
        int gap = 4;

        int wPrev = 42, wNext = 42, wCopy = 68, wToggle = 82, wReset = 54, wBack = 46;
        int totalW = wPrev + wNext + wCopy + wToggle + wReset + wBack + gap * 5;
        int x = (this.width - totalW) / 2;

        Button prevBtn = Button.builder(Component.literal("< Prev"), btn -> {
            if (hist.isEmpty()) return;
            if (viewIndex < 0) viewIndex = AssistantStore.isActive() ? hist.size() - 1 : Math.max(0, hist.size() - 2);
            else if (viewIndex > 0) viewIndex--;
            this.rebuildWidgets();
        }).bounds(x, btnY, wPrev, 20).build();
        prevBtn.active = !hist.isEmpty() && (viewIndex < 0 ? (AssistantStore.isActive() || hist.size() > 1) : viewIndex > 0);
        this.addRenderableWidget(prevBtn);
        x += wPrev + gap;

        Button nextBtn = Button.builder(Component.literal("Next >"), btn -> {
            if (viewIndex < 0) return;
            if (viewIndex + 1 < hist.size()) viewIndex++;
            else viewIndex = -1;
            this.rebuildWidgets();
        }).bounds(x, btnY, wNext, 20).build();
        nextBtn.active = viewIndex >= 0;
        this.addRenderableWidget(nextBtn);
        x += wNext + gap;

        boolean justCopied = System.currentTimeMillis() < copiedUntilMs;
        this.addRenderableWidget(Button.builder(
                Component.literal(justCopied ? "Copied!" : "Copy Card"),
                btn -> {
                    copyCardToClipboard();
                    copiedUntilMs = System.currentTimeMillis() + 1800;
                    this.rebuildWidgets();
                }
        ).bounds(x, btnY, wCopy, 20).build());
        x += wCopy + gap;

        boolean active = AssistantStore.isActive();
        this.addRenderableWidget(Button.builder(
                Component.literal(active ? "End Session" : "Start Session"),
                btn -> {
                    if (AssistantStore.isActive()) AssistantStore.endSession();
                    else AssistantStore.startSession();
                    viewIndex = -1;
                    this.rebuildWidgets();
                }
        ).bounds(x, btnY, wToggle, 20).build());
        x += wToggle + gap;

        this.addRenderableWidget(Button.builder(Component.literal("Reset"), btn -> {
            AssistantStore.resetAll();
            viewIndex = -1;
            this.rebuildWidgets();
        }).bounds(x, btnY, wReset, 20).build());
        x += wReset + gap;

        this.addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
        }).bounds(x, btnY, wBack, 20).build());
    }

    private void copyCardToClipboard() {
        if (this.minecraft == null) return;
        AssistantStore.SessionRecord s = getViewedSession();
        AssistantStore.SaveData all = AssistantStore.getData();
        String card = s != null
                ? String.format(Locale.ROOT,
                        "Rudy's Cart Essentials v1.2 | %s | Carts:%d | Pace:%.1f/m | Saves:%d | Stacks:%d | Pops:%d | Bypass:%d | Streak:%d | Best:%.1f/m",
                        AssistantStore.formatDuration(s.elapsedSeconds),
                        s.totalCarts(), s.cartsPerMinute(),
                        s.guardBlockSaves, s.stackedCombos,
                        s.enemyTotemPops, s.shieldBypasses,
                        s.bestStreak, all.bestCartsPerMin)
                : "Rudy's Cart Assistant | No sessions recorded yet.";
        this.minecraft.keyboardHandler.setClipboard(card);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        int cx = this.width / 2;
        String title = "Rudy's Cart Assistant v1.2 — Summary";
        graphics.text(this.font, title, cx - this.font.width(title) / 2, 8, 0xFFFFFFFF, true);

        AssistantStore.SaveData all = AssistantStore.getData();
        AssistantStore.SessionRecord focus = getViewedSession();
        AssistantStore.SessionRecord prev = getCompareSession();

        String status;
        int statusColor;
        if (viewIndex >= 0 && viewIndex < all.history.size()) {
            status = "HISTORY RUN " + (viewIndex + 1) + " / " + all.history.size();
            statusColor = 0xFF00E5FF;
        } else if (AssistantStore.isActive()) {
            status = "ACTIVE SESSION";
            statusColor = 0xFF55FF55;
        } else if (focus != null) {
            status = "LATEST SESSION";
            statusColor = 0xFF00E5FF;
        } else {
            status = "NO SESSIONS YET";
            statusColor = 0xFFAAAAAA;
        }
        graphics.text(this.font, status, cx - this.font.width(status) / 2, 20, statusColor, true);

        int colW = Math.min(200, (this.width - 36) / 2);
        int leftX = cx - colW - 6;
        int rightX = cx + 6;
        int boxTop = 34;
        int boxH = 98;

        graphics.fill(leftX, boxTop, leftX + colW, boxTop + boxH, 0x70000000);
        graphics.fill(rightX, boxTop, rightX + colW, boxTop + boxH, 0x70000000);

        graphics.text(this.font, "Session Stats", leftX + 6, boxTop + 5, 0xFF00E5FF, true);
        if (focus != null) {
            String paceDelta = "";
            int paceColor = 0xFFFFFFFF;
            if (prev != null && prev.totalCarts() > 0) {
                double diff = focus.cartsPerMinute() - prev.cartsPerMinute();
                if (diff > 0.05) {
                    paceDelta = String.format(Locale.ROOT, " +%.1f", diff);
                    paceColor = 0xFF55FF55;
                } else if (diff < -0.05) {
                    paceDelta = String.format(Locale.ROOT, " %.1f", diff);
                    paceColor = 0xFFFF6666;
                }
            }
            graphics.text(this.font, "Time: " + AssistantStore.formatDuration(focus.elapsedSeconds) + "  Best Strk: " + focus.bestStreak, leftX + 6, boxTop + 17, 0xFFFFFFFF, true);
            graphics.text(this.font, "Carts: " + focus.totalCarts() + " (X:" + focus.xbowCarts + " I:" + focus.instaCarts + ")", leftX + 6, boxTop + 28, 0xFFFFFFFF, true);
            graphics.text(this.font, String.format(Locale.ROOT, "Pace: %.1f/m", focus.cartsPerMinute()) + paceDelta, leftX + 6, boxTop + 39, paceColor, true);
            graphics.text(this.font, "Shots: " + focus.shotsFired + "  Totems: " + focus.totemReloads, leftX + 6, boxTop + 50, 0xFFFFFFFF, true);
            graphics.text(this.font, "Saves: " + focus.guardBlockSaves + "  Stacks: " + focus.stackedCombos, leftX + 6, boxTop + 61, 0xFF55FF55, true);
            graphics.text(this.font, "Foe Pops: " + focus.enemyTotemPops + "  Bypass: " + focus.shieldBypasses, leftX + 6, boxTop + 72, 0xFFFF66FF, true);
            graphics.text(this.font, "Rev:" + focus.reverseCarts + " Web:" + focus.webCarts + " Flk:" + focus.pearlFlanks + " Blk:" + focus.blastBlocked, leftX + 6, boxTop + 83, 0xFFFFAA00, true);
        } else {
            graphics.text(this.font, "No data yet.", leftX + 6, boxTop + 24, 0xFFAAAAAA, true);
            graphics.text(this.font, "Click Start Session.", leftX + 6, boxTop + 36, 0xFFAAAAAA, true);
        }

        graphics.text(this.font, "All-Time (" + all.history.size() + " runs)", rightX + 6, boxTop + 5, 0xFFFF8800, true);
        graphics.text(this.font, "Time: " + AssistantStore.formatDuration(all.allTimeSeconds), rightX + 6, boxTop + 17, 0xFFFFFFFF, true);
        graphics.text(this.font, "Carts: " + all.allTimeCarts + " (X:" + all.allTimeXbow + " I:" + all.allTimeInsta + ")", rightX + 6, boxTop + 28, 0xFFFFFFFF, true);
        graphics.text(this.font, String.format(Locale.ROOT, "Best Pace: %.1f/m", all.bestCartsPerMin), rightX + 6, boxTop + 39, 0xFF55FF55, true);
        graphics.text(this.font, "Shots: " + all.allTimeShots + "  Totems: " + all.allTimeTotems, rightX + 6, boxTop + 50, 0xFFFFFFFF, true);
        graphics.text(this.font, "Saves: " + all.allTimeGuardSaves + "  Stacks: " + all.allTimeStackedCombos, rightX + 6, boxTop + 61, 0xFF55FF55, true);
        graphics.text(this.font, "Foe Pops: " + all.allTimeEnemyPops + "  Bypass: " + all.allTimeShieldBypasses, rightX + 6, boxTop + 72, 0xFFFF66FF, true);
        graphics.text(this.font, "Best Streak: " + all.bestStreak + "  Blk: " + all.allTimeBlastBlocked, rightX + 6, boxTop + 83, 0xFF00E5FF, true);

        int tipsTop = boxTop + boxH + 6;
        int tipsW = colW * 2 + 12;
        int tipsH = Math.max(58, this.height - 32 - tipsTop);
        int radarSize = Math.min(54, Math.max(38, tipsH - 14));
        int radarX = leftX + tipsW - radarSize - 6;
        int radarY = tipsTop + Math.max(10, (tipsH - radarSize) / 2);

        graphics.fill(leftX, tipsTop, leftX + tipsW, tipsTop + tipsH, 0x70000000);
        graphics.text(this.font, "Tips for Next Session", leftX + 6, tipsTop + 5, 0xFF55FF55, true);

        List<String> tips = AssistantStore.generateTips(focus, prev);
        int tipY = tipsTop + 18;
        int maxTipW = radarX - leftX - 12;
        for (String tip : tips) {
            if (tipY + 10 > tipsTop + tipsH - 4) break;
            String line = "• " + tip;
            if (this.font.width(line) > maxTipW) {
                while (line.length() > 4 && this.font.width(line + "...") > maxTipW) {
                    line = line.substring(0, line.length() - 1);
                }
                line += "...";
            }
            graphics.text(this.font, line, leftX + 6, tipY, 0xFFEAEAEA, true);
            tipY += 11;
        }

        drawHitRadar(graphics, radarX, radarY, radarSize, focus);
    }

    private void drawHitRadar(
            GuiGraphicsExtractor graphics,
            int rx,
            int ry,
            int size,
            AssistantStore.SessionRecord focus
    ) {
        graphics.fill(rx, ry, rx + size, ry + size, 0x90101820);
        int border = 0x99336677;
        graphics.fill(rx, ry, rx + size, ry + 1, border);
        graphics.fill(rx, ry + size - 1, rx + size, ry + size, border);
        graphics.fill(rx, ry, rx + 1, ry + size, border);
        graphics.fill(rx + size - 1, ry, rx + size, ry + size, border);

        int mcx = rx + size / 2;
        int mcy = ry + size / 2;
        graphics.fill(mcx, ry + 2, mcx + 1, ry + size - 2, 0x33FFFFFF);
        graphics.fill(rx + 2, mcy, rx + size - 2, mcy + 1, 0x33FFFFFF);

        if (focus != null && focus.hitPoints != null) {
            int rad = Math.max(4, size / 2 - 4);
            for (AssistantStore.HitPoint pt : focus.hitPoints) {
                int px = mcx + Math.round(pt.x * rad);
                int py = mcy + Math.round(pt.z * rad);
                int col = switch (pt.kind) {
                    case 1 -> 0xFFFFAA00; // insta
                    case 2 -> 0xFFFF44CC; // reverse
                    case 3, 4 -> 0xFF00F0FF; // web / pearlflank
                    case 5 -> 0xFFFFFF55; // stacked
                    default -> 0xFF55FF55; // xbow
                };
                graphics.fill(px - 1, py - 1, px + 2, py + 2, col);
            }
        }

        graphics.fill(mcx - 1, mcy - 1, mcx + 2, mcy + 2, 0xFFFFFFFF);
    }
}
