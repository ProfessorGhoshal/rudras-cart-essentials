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
                        "Rudy's Cart Assistant | %s | Carts: %d (X:%d I:%d) | Pace: %.1f/min | Shots: %d | Totems: %d | Blocked: %d | Streak: %d | Best: %.1f/min",
                        AssistantStore.formatDuration(s.elapsedSeconds),
                        s.totalCarts(), s.xbowCarts, s.instaCarts,
                        s.cartsPerMinute(), s.shotsFired, s.totemReloads,
                        s.blastBlocked, s.bestStreak, all.bestCartsPerMin)
                : "Rudy's Cart Assistant | No sessions recorded yet.";
        this.minecraft.keyboardHandler.setClipboard(card);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        int cx = this.width / 2;
        String title = "Rudy's Cart Assistant — Summary";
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
        int boxH = 90;

        graphics.fill(leftX, boxTop, leftX + colW, boxTop + boxH, 0x70000000);
        graphics.fill(rightX, boxTop, rightX + colW, boxTop + boxH, 0x70000000);

        graphics.text(this.font, "Session Stats", leftX + 6, boxTop + 5, 0xFF00E5FF, true);
        if (focus != null) {
            String paceDelta = "";
            int paceColor = 0xFFFFFFFF;
            if (prev != null && prev.totalCarts() > 0) {
                double diff = focus.cartsPerMinute() - prev.cartsPerMinute();
                if (diff > 0.05) {
                    paceDelta = String.format(Locale.ROOT, " ↑%.1f", diff);
                    paceColor = 0xFF55FF55;
                } else if (diff < -0.05) {
                    paceDelta = String.format(Locale.ROOT, " ↓%.1f", -diff);
                    paceColor = 0xFFFF6666;
                }
            }
            graphics.text(this.font, "Time: " + AssistantStore.formatDuration(focus.elapsedSeconds), leftX + 6, boxTop + 18, 0xFFFFFFFF, true);
            graphics.text(this.font, "Carts: " + focus.totalCarts() + " (X:" + focus.xbowCarts + " I:" + focus.instaCarts + ")", leftX + 6, boxTop + 29, 0xFFFFFFFF, true);
            graphics.text(this.font, String.format(Locale.ROOT, "Pace: %.1f/m", focus.cartsPerMinute()) + paceDelta, leftX + 6, boxTop + 40, paceColor, true);
            graphics.text(this.font, "Shots: " + focus.shotsFired + "  Totems: " + focus.totemReloads, leftX + 6, boxTop + 51, 0xFFFFFFFF, true);
            graphics.text(this.font, "Blocked: " + focus.blastBlocked + "  Streak: " + focus.bestStreak, leftX + 6, boxTop + 62, 0xFFFFAA00, true);
            if (focus.totemRefillSamples > 0) {
                graphics.text(this.font, String.format(Locale.ROOT, "Avg Totem: %.0ft", focus.avgTotemTicks()), leftX + 6, boxTop + 73, 0xFFCCCCCC, true);
            }
        } else {
            graphics.text(this.font, "No data yet.", leftX + 6, boxTop + 24, 0xFFAAAAAA, true);
            graphics.text(this.font, "Click Start Session.", leftX + 6, boxTop + 36, 0xFFAAAAAA, true);
        }

        graphics.text(this.font, "All-Time (" + all.history.size() + " runs)", rightX + 6, boxTop + 5, 0xFFFF8800, true);
        graphics.text(this.font, "Time: " + AssistantStore.formatDuration(all.allTimeSeconds), rightX + 6, boxTop + 18, 0xFFFFFFFF, true);
        graphics.text(this.font, "Carts: " + all.allTimeCarts + " (X:" + all.allTimeXbow + " I:" + all.allTimeInsta + ")", rightX + 6, boxTop + 29, 0xFFFFFFFF, true);
        graphics.text(this.font, String.format(Locale.ROOT, "Best Pace: %.1f/m", all.bestCartsPerMin), rightX + 6, boxTop + 40, 0xFF55FF55, true);
        graphics.text(this.font, "Shots: " + all.allTimeShots + "  Totems: " + all.allTimeTotems, rightX + 6, boxTop + 51, 0xFFFFFFFF, true);
        graphics.text(this.font, "Blocked: " + all.allTimeBlastBlocked, rightX + 6, boxTop + 62, 0xFFFF6666, true);
        graphics.text(this.font, "Best Streak: " + all.bestStreak, rightX + 6, boxTop + 73, 0xFF00E5FF, true);

        int tipsTop = boxTop + boxH + 6;
        int tipsW = colW * 2 + 12;
        int tipsH = Math.max(54, this.height - 32 - tipsTop);
        graphics.fill(leftX, tipsTop, leftX + tipsW, tipsTop + tipsH, 0x70000000);
        graphics.text(this.font, "Tips for Next Session", leftX + 6, tipsTop + 5, 0xFF55FF55, true);

        List<String> tips = AssistantStore.generateTips(focus, prev);
        int tipY = tipsTop + 18;
        int maxTipW = tipsW - 14;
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
            tipY += 12;
        }
    }
}
