package com.terraviva.client;

import com.terraviva.config.ClientConfig;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.SeasonState;
import com.terraviva.season.Seasons;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Mostra a estação e a data no canto da tela escolhido na config. */
final class SeasonHud {
    /** Opacidade mínima que a fonte do jogo ainda desenha como transparente. */
    private static final int MIN_ALPHA = 4;

    private SeasonHud() {
    }

    static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        var config = ClientConfig.INSTANCE.hud;
        SeasonState state = minecraft.level == null ? SeasonState.INACTIVE : Seasons.get(minecraft.level);
        int alpha = (int) Math.round(config.opacity.getAsDouble() * 255);
        if (!state.active() || !config.isEnabled() || !config.showSeason.getAsBoolean() || alpha < MIN_ALPHA
                || minecraft.gui.hud.isHidden() || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        SeasonDate date = state.date();
        List<Component> lines = List.of(date.phase().getTranslatedName(),
                Component.translatable("terraviva.hud.date", date.dayOfYear(), date.daysPerYear(), date.year()));

        Font font = minecraft.font;
        float scale = (float) config.scale.getAsDouble();
        int width = (int) (graphics.guiWidth() / scale);
        int height = (int) (graphics.guiHeight() / scale);
        int offsetX = (int) (config.offsetX.getAsInt() / scale);
        int offsetY = (int) (config.offsetY.getAsInt() / scale);
        HudAnchor anchor = config.anchor.get();
        boolean right = anchor == HudAnchor.TOP_RIGHT || anchor == HudAnchor.BOTTOM_RIGHT;
        boolean bottom = anchor == HudAnchor.BOTTOM_LEFT || anchor == HudAnchor.BOTTOM_RIGHT;

        graphics.pose().pushMatrix();
        graphics.pose().scale(scale);
        int y = bottom ? height - offsetY - lines.size() * font.lineHeight : offsetY;
        for (Component line : lines) {
            int x = right ? width - offsetX - font.width(line) : offsetX;
            graphics.text(font, line, x, y, alpha << 24 | 0xFFFFFF);
            y += font.lineHeight;
        }
        graphics.pose().popMatrix();
    }
}
