package com.rudra.rudycartconfig;

import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

public class RudyCartConfigClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof PauseScreen)) {
                return;
            }

            List<AbstractWidget> widgets = Screens.getWidgets(screen);
            AbstractWidget quitButton = findQuitButton(widgets);
            if (quitButton == null) {
                return;
            }

            int btnWidth = quitButton.getWidth();
            int btnHeight = quitButton.getHeight();
            int btnX = quitButton.getX();
            int insertY = quitButton.getY();
            int shift = btnHeight + 4;

            boolean canShiftDown = quitButton.getY() + btnHeight + shift <= scaledHeight - 4;
            int configY;

            if (canShiftDown) {
                for (AbstractWidget w : widgets) {
                    if (w.getY() >= insertY && overlapsHorizontally(w, btnX, btnWidth)) {
                        w.setY(w.getY() + shift);
                    }
                }
                configY = insertY;
            } else {
                for (AbstractWidget w : widgets) {
                    if (w.getY() < insertY && overlapsHorizontally(w, btnX, btnWidth)) {
                        w.setY(w.getY() - shift);
                    }
                }
                configY = insertY - shift;
            }

            Button configButton = Button.builder(
                    Component.translatable("button.rudycartconfig.open"),
                    btn -> client.gui.setScreen(new RudyCartConfigScreen(screen))
            ).bounds(btnX, configY, btnWidth, btnHeight).build();

            widgets.add(configButton);
        });
    }

    private static AbstractWidget findQuitButton(List<AbstractWidget> widgets) {
        for (AbstractWidget w : widgets) {
            if (w.getMessage().getContents() instanceof TranslatableContents tc) {
                String key = tc.getKey();
                if ("menu.returnToMenu".equals(key) || "menu.disconnect".equals(key)) {
                    return w;
                }
            }
        }

        // Fallback: bottom-most full-width button
        AbstractWidget lowestWide = null;
        for (AbstractWidget w : widgets) {
            if (w.getWidth() >= 180) {
                if (lowestWide == null || w.getY() > lowestWide.getY()) {
                    lowestWide = w;
                }
            }
        }
        return lowestWide;
    }

    private static boolean overlapsHorizontally(AbstractWidget w, int x, int width) {
        return w.getX() < x + width && w.getX() + w.getWidth() > x;
    }
}
