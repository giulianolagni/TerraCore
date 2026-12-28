package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import com.terracore.health.VitalsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Barra de sede opcional: dez gotas acima da fome, no lugar da gota do painel. */
final class HydrationBar {
    private static final Identifier EMPTY = TerraCore.id("hud/droplet_empty");
    private static final Identifier HALF = TerraCore.id("hud/droplet_half");
    private static final Identifier FULL = TerraCore.id("hud/droplet_full");

    private static final int DROPLETS = 10;
    private static final int SIZE = 9;
    private static final int SPACING = 8;
    private static final int ROW_HEIGHT = 10;
    /** Distância do centro da tela à borda direita da barra de itens. */
    private static final int HOTBAR_HALF_WIDTH = 91;

    private HydrationBar() {
    }

    static void render(GuiGraphicsExtractor graphics) {
        var config = ClientConfig.INSTANCE.hud;
        @Nullable VitalsPayload vitals = ClientVitals.get();
        if (vitals == null || !config.isEnabled() || !config.showBodyStatus.getAsBoolean()
                || config.hydrationStyle.get() != HydrationStyle.BAR || !hasThirst()) {
            return;
        }
        var hud = Minecraft.getInstance().gui.hud;
        if (hud.isHidden()) {
            return;
        }
        float opacity = (float) config.opacity.getAsDouble();
        int right = graphics.guiWidth() / 2 + HOTBAR_HALF_WIDTH;
        int y = graphics.guiHeight() - hud.rightHeight;
        for (int i = 0; i < DROPLETS; i++) {
            int x = right - i * SPACING - SIZE;
            graphics.blitSprite(GuiPipeline.TEXTURED, EMPTY, x, y, SIZE, SIZE, opacity);
            int points = vitals.hydration() - i * 2;
            if (points > 0) {
                graphics.blitSprite(GuiPipeline.TEXTURED, points == 1 ? HALF : FULL, x, y, SIZE, SIZE, opacity);
            }
        }
        // Reserva a linha, para a barra de ar ficar acima desta.
        hud.rightHeight += ROW_HEIGHT;
    }

    static boolean hasThirst() {
        var health = ServerConfig.INSTANCE.health;
        return health.isEnabled() && health.thirstRateMultiplier.getAsDouble() > 0;
    }
}
