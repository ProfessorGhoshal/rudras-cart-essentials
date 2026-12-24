package com.rudra.rudylib;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class RudyConfigScreen extends Screen {

    private final Screen parent;

    public RudyConfigScreen(Screen parent) {
        super(Component.literal("Rudra's Cart Essentials"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        RudyConfig cfg = RudyConfig.INSTANCE;
        int colWidth = 152;
        int gap = 8;
        int rowHeight = 22;
        int leftX = this.width / 2 - colWidth - gap / 2;
        int rightX = this.width / 2 + gap / 2;
        int startY = Math.max(24, this.height / 2 - 96);

        // Row 0: Cart automation
        addToggle(leftX, startY, colWidth, "Auto-Reload", cfg.autoReloadEnabled,
                () -> cfg.autoReloadEnabled = !cfg.autoReloadEnabled);
        addToggle(rightX, startY, colWidth, "Blast Guard", cfg.blastGuardEnabled,
                () -> cfg.blastGuardEnabled = !cfg.blastGuardEnabled);

        // Row 1: Safety + Totem
        addToggle(leftX, startY + rowHeight, colWidth, "Require Totem", cfg.requireTotemForBlast,
                () -> cfg.requireTotemForBlast = !cfg.requireTotemForBlast);
        addToggle(rightX, startY + rowHeight, colWidth, "Auto-Totem", cfg.autoTotemEnabled,
                () -> cfg.autoTotemEnabled = !cfg.autoTotemEnabled);

        // Row 2: Totem delay stepper
        addStepper(leftX, startY + rowHeight * 2, colWidth,
                "Delay: " + cfg.autoTotemDelayTicks + "t",
                () -> cfg.autoTotemDelayTicks = Math.max(1, cfg.autoTotemDelayTicks - 1),
                () -> cfg.autoTotemDelayTicks = Math.min(60, cfg.autoTotemDelayTicks + 1));

        // Row 2 (right): Blast guard distance stepper
        addStepper(rightX, startY + rowHeight * 2, colWidth,
                String.format("Safe: %.1fm", cfg.blastGuardMinDistance),
                () -> cfg.blastGuardMinDistance = Math.max(1.0, Math.round((cfg.blastGuardMinDistance - 0.5) * 10.0) / 10.0),
                () -> cfg.blastGuardMinDistance = Math.min(4.0, Math.round((cfg.blastGuardMinDistance + 0.5) * 10.0) / 10.0));

        // Row 3: HUD toggles
        addToggle(leftX, startY + rowHeight * 3, colWidth, "Cart HUD", cfg.hudEnabled,
                () -> cfg.hudEnabled = !cfg.hudEnabled);
        addToggle(rightX, startY + rowHeight * 3, colWidth, "HUD: Totems", cfg.hudShowTotems,
                () -> cfg.hudShowTotems = !cfg.hudShowTotems);

        // Row 4: HUD details
        addToggle(leftX, startY + rowHeight * 4, colWidth, "HUD: Flint", cfg.hudShowFlintDurability,
                () -> cfg.hudShowFlintDurability = !cfg.hudShowFlintDurability);
        addToggle(rightX, startY + rowHeight * 4, colWidth, "HUD: Crossbow", cfg.hudShowCrossbowState,
                () -> cfg.hudShowCrossbowState = !cfg.hudShowCrossbowState);

        // Row 5: Preview & X-Loader
        addToggle(leftX, startY + rowHeight * 5, colWidth, "Cart Sight", cfg.cartSightEnabled,
                () -> cfg.cartSightEnabled = !cfg.cartSightEnabled);
        addToggle(rightX, startY + rowHeight * 5, colWidth, "X-Loader", cfg.xLoaderEnabled,
                () -> cfg.xLoaderEnabled = !cfg.xLoaderEnabled);

        // Row 6: Chime & Stats
        addToggle(leftX, startY + rowHeight * 6, colWidth, "Load Chime", cfg.xLoaderSoundCue,
                () -> cfg.xLoaderSoundCue = !cfg.xLoaderSoundCue);
        addToggle(rightX, startY + rowHeight * 6, colWidth, "Cart Counter", cfg.statsEnabled,
                () -> cfg.statsEnabled = !cfg.statsEnabled);

        // Save & Close
        this.addRenderableWidget(
                Button.builder(Component.literal("Save & Close"), btn -> onClose())
                        .bounds(this.width / 2 - 80, startY + rowHeight * 7 + 8, 160, 20)
                        .build()
        );
    }

    private void addToggle(int x, int y, int width, String label, boolean state, Runnable toggle) {
        String text = label + ": " + (state ? "ON" : "OFF");
        this.addRenderableWidget(
                Button.builder(Component.literal(text), btn -> {
                    toggle.run();
                    RudyConfig.save();
                    this.rebuildWidgets();
                }).bounds(x, y, width, 20).build()
        );
    }

    private void addStepper(int x, int y, int width, String text, Runnable dec, Runnable inc) {
        int btnW = 24;
        int midW = width - btnW * 2 - 4;

        this.addRenderableWidget(
                Button.builder(Component.literal("-"), btn -> {
                    dec.run();
                    RudyConfig.save();
                    this.rebuildWidgets();
                }).bounds(x, y, btnW, 20).build()
        );

        Button display = Button.builder(Component.literal(text), btn -> {})
                .bounds(x + btnW + 2, y, midW, 20)
                .build();
        display.active = false;
        this.addRenderableWidget(display);

        this.addRenderableWidget(
                Button.builder(Component.literal("+"), btn -> {
                    inc.run();
                    RudyConfig.save();
                    this.rebuildWidgets();
                }).bounds(x + btnW + 2 + midW + 2, y, btnW, 20).build()
        );
    }

    @Override
    public void onClose() {
        RudyConfig.save();
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}
