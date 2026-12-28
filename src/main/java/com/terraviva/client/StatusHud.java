package com.terraviva.client;

import com.terraviva.config.ClientConfig;
import com.terraviva.config.ServerConfig;
import com.terraviva.disaster.DisasterState;
import com.terraviva.disaster.Disasters;
import com.terraviva.food.Nutrition;
import com.terraviva.food.NutritionGroup;
import com.terraviva.health.VitalsPayload;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.SeasonState;
import com.terraviva.season.Seasons;
import com.terraviva.thermal.ThermalStage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** Textos no canto da tela escolhido na config: estação, desastres, temperatura, corpo, abrigo e nutrição. */
final class StatusHud {
    /** Opacidade mínima que a fonte do jogo ainda desenha como transparente. */
    private static final int MIN_ALPHA = 4;
    /** Umidade, em porcentagem, a partir da qual vale avisar. */
    private static final int WET = 10;
    private static final int SMOKE_WARNING = 40;

    private StatusHud() {
    }

    static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        var config = ClientConfig.INSTANCE.hud;
        int alpha = (int) Math.round(config.opacity.getAsDouble() * 255);
        if (!config.isEnabled() || alpha < MIN_ALPHA || minecraft.gui.hud.isHidden() || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        if (config.showSeason.getAsBoolean()) {
            addSeason(lines, minecraft.level == null ? SeasonState.INACTIVE : Seasons.get(minecraft.level));
        }
        if (config.showDisasterWarnings.getAsBoolean() && minecraft.level != null) {
            addDisaster(lines, Disasters.get(minecraft.level));
        }
        @Nullable VitalsPayload vitals = ClientVitals.get();
        if (vitals != null) {
            addVitals(lines, vitals);
        }
        if (!lines.isEmpty()) {
            draw(graphics, minecraft.font, lines, alpha);
        }
    }

    private static void addSeason(List<Component> lines, SeasonState state) {
        if (state.active()) {
            SeasonDate date = state.date();
            lines.add(date.phase().getTranslatedName());
            lines.add(Component.translatable("terraviva.hud.date", date.dayOfYear(), date.daysPerYear(), date.year()));
        }
    }

    private static void addDisaster(List<Component> lines, DisasterState state) {
        state.active().ifPresent(active -> lines.add(
                Component.translatable("terraviva.hud.disaster.active", active.type().getTranslatedName()).withStyle(ChatFormatting.RED)));
        state.warning().ifPresent(type -> lines.add(
                Component.translatable("terraviva.hud.disaster.warning", type.getTranslatedName()).withStyle(ChatFormatting.GOLD)));
    }

    private static void addVitals(List<Component> lines, VitalsPayload vitals) {
        var config = ClientConfig.INSTANCE.hud;
        boolean showsBody = config.showBodyStatus.getAsBoolean();
        if (config.showAmbientTemperature.getAsBoolean()) {
            MutableComponent line = Component.translatable("terraviva.hud.ambient", vitals.ambient());
            if (showsBody && vitals.enclosed()) {
                line.append(" · ").append(Component.translatable(vitals.ventilated() ? "terraviva.hud.shelter.ventilated" : "terraviva.hud.shelter.sealed"));
            }
            lines.add(line);
        }
        if (showsBody && ServerConfig.INSTANCE.thermal.isEnabled()) {
            ThermalStage stage = ThermalStage.of(vitals.bodyCelsius());
            MutableComponent line = Component.translatable("terraviva.hud.body", String.format(Locale.ROOT, "%.1f", vitals.bodyCelsius()));
            var effect = stage.effect();
            if (effect != null) {
                line.append(" · ").append(Component.translatable(effect.value().getDescriptionId()));
            }
            lines.add(line.withColor(color(stage)));
            if (vitals.wetness() >= WET) {
                lines.add(Component.translatable("terraviva.hud.wetness", vitals.wetness()).withStyle(ChatFormatting.AQUA));
            }
        }
        if (showsBody && vitals.smoke() > 0) {
            lines.add(Component.translatable("terraviva.hud.smoke", vitals.smoke())
                    .withStyle(vitals.smoke() < SMOKE_WARNING ? ChatFormatting.GRAY : ChatFormatting.RED));
        }
        var food = ServerConfig.INSTANCE.food;
        if (config.showNutrition.getAsBoolean() && food.isEnabled() && food.dietVarietyEnabled.getAsBoolean()) {
            lines.add(nutritionPair(vitals.nutrition(), NutritionGroup.PROTEIN, NutritionGroup.VEGETABLE));
            lines.add(nutritionPair(vitals.nutrition(), NutritionGroup.GRAIN, NutritionGroup.FRUIT));
        }
    }

    private static Component nutritionPair(Nutrition nutrition, NutritionGroup first, NutritionGroup second) {
        return Component.empty().append(nutritionEntry(nutrition, first)).append(" · ").append(nutritionEntry(nutrition, second));
    }

    /** Verde quando o grupo já conta para o bônus. */
    private static Component nutritionEntry(Nutrition nutrition, NutritionGroup group) {
        float value = nutrition.get(group);
        return Component.translatable("terraviva.hud.nutrition", group.getTranslatedName(), (int) value)
                .withStyle(value >= Nutrition.BALANCED ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    /** Cores claras o bastante para ler sobre um fundo escuro. */
    private static int color(ThermalStage stage) {
        return switch (stage.severity()) {
            case 0 -> 0xFFFFFF;
            case 1 -> stage.isCold() ? 0x9BE4FF : 0xFFE97A;
            case 2 -> stage.isCold() ? 0x6FA8FF : 0xFFAA33;
            default -> 0xFF5555;
        };
    }

    private static void draw(GuiGraphicsExtractor graphics, Font font, List<Component> lines, int alpha) {
        var config = ClientConfig.INSTANCE.hud;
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
