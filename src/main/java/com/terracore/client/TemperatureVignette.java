package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import com.terracore.health.VitalsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Gelo nas bordas da tela na hipotermia e um calor que pulsa na hipertermia. */
final class TemperatureVignette {
    private static final Identifier FROST = TerraCore.id("textures/misc/frost_vignette.png");
    private static final Identifier HEAT = TerraCore.id("textures/misc/heat_vignette.png");
    private static final double CHANGE_PER_TICK = 0.04;

    private static double frost;
    private static double lastFrost;
    private static double heat;
    private static double lastHeat;
    private static int ticks;

    private TemperatureVignette() {
    }

    static void tick() {
        @Nullable VitalsPayload vitals = ClientVitals.get();
        boolean feels = vitals != null && ServerConfig.INSTANCE.thermal.isEnabled();
        lastFrost = frost;
        lastHeat = heat;
        frost += ((feels ? VignetteMath.frost(vitals.bodyCelsius()) : 0) - frost) * CHANGE_PER_TICK;
        heat += ((feels ? VignetteMath.heat(vitals.bodyCelsius()) : 0) - heat) * CHANGE_PER_TICK;
        ticks++;
    }

    static void clear() {
        frost = 0;
        lastFrost = 0;
        heat = 0;
        lastHeat = 0;
    }

    static void render(GuiGraphicsExtractor graphics) {
        var config = ClientConfig.INSTANCE.visual;
        if (!config.isEnabled() || Minecraft.getInstance().gui.hud.isHidden()) {
            return;
        }
        float partialTick = graphics.partialTicks();
        double multiplier = config.temperatureVignetteMultiplier.getAsDouble();
        draw(graphics, FROST, Mth.lerp(partialTick, lastFrost, frost) * multiplier);
        draw(graphics, HEAT, Mth.lerp(partialTick, lastHeat, heat) * multiplier * VignetteMath.pulse(ticks + partialTick));
    }

    private static void draw(GuiGraphicsExtractor graphics, Identifier texture, double strength) {
        float alpha = (float) Math.min(strength, 1);
        if (alpha > 0.01F) {
            int width = graphics.guiWidth();
            int height = graphics.guiHeight();
            graphics.blit(GuiPipeline.TEXTURED, texture, 0, 0, 0, 0, width, height, width, height, ARGB.white(alpha));
        }
    }
}
