package com.terraviva.client;

import com.terraviva.TerraViva;
import com.terraviva.client.HudPanel.Entry;
import com.terraviva.config.ClientConfig;
import com.terraviva.config.ServerConfig;
import com.terraviva.config.section.HudConfig;
import com.terraviva.core.ModEffects;
import com.terraviva.disaster.DisasterState;
import com.terraviva.disaster.DisasterType;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.jspecify.annotations.Nullable;

/** Painel no canto da tela escolhido na config: estação, termômetro, hidratação, abrigo, ferimentos e desastres. */
final class StatusHud {
    /** Opacidade mínima que a fonte do jogo ainda desenha como transparente. */
    private static final int MIN_ALPHA = 4;
    /** Umidade, em porcentagem, a partir da qual vale avisar. */
    private static final int WET = 10;
    private static final int SMOKE_WARNING = 40;
    private static final int THIRSTY_PERCENT = 30;
    /** Altura de cada fileira dos ícones de efeito que o jogo desenha no canto superior direito. */
    private static final int EFFECT_ROW_HEIGHT = 26;

    private static final List<Holder<MobEffect>> INJURIES = List.of(ModEffects.FRACTURE, ModEffects.BLEEDING, ModEffects.COMMON_COLD);

    private StatusHud() {
    }

    static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        HudConfig config = ClientConfig.INSTANCE.hud;
        double opacity = config.opacity.getAsDouble();
        @Nullable LocalPlayer player = minecraft.player;
        if (!config.isEnabled() || opacity * 255 < MIN_ALPHA || player == null || minecraft.level == null
                || minecraft.gui.hud.isHidden() || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        HudPanel panel = new HudPanel(minecraft.font);
        if (config.showSeason.getAsBoolean()) {
            addSeason(panel, Seasons.get(minecraft.level));
        }
        @Nullable VitalsPayload vitals = ClientVitals.get();
        if (vitals != null) {
            addTemperature(panel, config, vitals);
            addHydration(panel, config, vitals);
            addNutrition(panel, config, vitals.nutrition());
        }
        panel.addRow(conditions(config, player, vitals));
        if (config.showDisasterWarnings.getAsBoolean()) {
            addDisaster(panel, Disasters.get(minecraft.level));
        }
        if (!panel.isEmpty()) {
            HudAnchor anchor = config.anchor.get();
            int offsetY = config.offsetY.getAsInt() + (anchor == HudAnchor.TOP_RIGHT ? effectIconsHeight(player) : 0);
            panel.draw(graphics, anchor, config.offsetX.getAsInt(), offsetY, (float) config.scale.getAsDouble(), opacity,
                    config.showBackground.getAsBoolean(), Math.max(minecraft.gui.hud.leftHeight, minecraft.gui.hud.rightHeight));
        }
    }

    private static Identifier icon(String name) {
        return TerraViva.id("hud/" + name);
    }

    private static void addSeason(HudPanel panel, SeasonState state) {
        if (state.active()) {
            SeasonDate date = state.date();
            panel.addRow(Entry.of(icon("season_" + date.phase().season().name().toLowerCase(Locale.ROOT)),
                    date.phase().getTranslatedName(),
                    Component.translatable("terraviva.hud.date", date.dayOfYear(), date.year()).withStyle(ChatFormatting.GRAY)));
        }
    }

    private static void addTemperature(HudPanel panel, HudConfig config, VitalsPayload vitals) {
        List<Component> lines = new ArrayList<>();
        if (config.showAmbientTemperature.getAsBoolean()) {
            lines.add(Component.translatable("terraviva.hud.ambient", vitals.ambient()));
        }
        if (config.showBodyStatus.getAsBoolean() && ServerConfig.INSTANCE.thermal.isEnabled()) {
            lines.add(Component.translatable("terraviva.hud.body", String.format(Locale.ROOT, "%.1f", vitals.bodyCelsius()))
                    .withColor(color(ThermalStage.of(vitals.bodyCelsius()))));
        }
        if (!lines.isEmpty()) {
            panel.addRow(new Entry(icon("thermometer_" + HudMath.thermometer(vitals.ambient())), null, lines, false));
        }
    }

    private static void addHydration(HudPanel panel, HudConfig config, VitalsPayload vitals) {
        if (config.showBodyStatus.getAsBoolean() && config.hydrationStyle.get() == HydrationStyle.PANEL && HydrationBar.hasThirst()) {
            int percent = HudMath.hydrationPercent(vitals.hydration());
            boolean thirsty = percent <= THIRSTY_PERCENT;
            panel.addRow(new Entry(icon("water_empty"), new HudPanel.Fill(icon("water_full"), HudMath.dropletFill(vitals.hydration())),
                    List.of(percent(percent).withStyle(thirsty ? ChatFormatting.RED : ChatFormatting.WHITE)), thirsty));
        }
    }

    private static void addNutrition(HudPanel panel, HudConfig config, Nutrition nutrition) {
        var food = ServerConfig.INSTANCE.food;
        if (config.showNutrition.getAsBoolean() && food.isEnabled() && food.dietVarietyEnabled.getAsBoolean()) {
            panel.addRow(Entry.of(icon("nutrition"), nutritionPair(nutrition, NutritionGroup.PROTEIN, NutritionGroup.VEGETABLE),
                    nutritionPair(nutrition, NutritionGroup.GRAIN, NutritionGroup.FRUIT)));
        }
    }

    /** Abrigo, umidade, fumaça e ferimentos, lado a lado. */
    private static List<Entry> conditions(HudConfig config, LocalPlayer player, @Nullable VitalsPayload vitals) {
        List<Entry> entries = new ArrayList<>();
        if (vitals != null && config.showBodyStatus.getAsBoolean()) {
            if (vitals.greenhouse()) {
                entries.add(Entry.of(icon("greenhouse")));
            } else if (vitals.enclosed()) {
                entries.add(Entry.of(icon(vitals.ventilated() ? "shelter_vented" : "shelter_sealed")));
            }
            if (vitals.wetness() >= WET && ServerConfig.INSTANCE.thermal.isEnabled()) {
                entries.add(Entry.of(icon("wet"), percent(vitals.wetness()).withStyle(ChatFormatting.AQUA)));
            }
            if (vitals.smoke() > 0) {
                boolean dangerous = vitals.smoke() >= SMOKE_WARNING;
                entries.add(new Entry(icon("smoke"), null,
                        List.of(percent(vitals.smoke()).withStyle(dangerous ? ChatFormatting.RED : ChatFormatting.GRAY)), dangerous));
            }
        }
        if (config.showInjuries.getAsBoolean()) {
            for (Holder<MobEffect> injury : INJURIES) {
                if (player.hasEffect(injury)) {
                    entries.add(new Entry(injury.unwrapKey().orElseThrow().identifier().withPrefix("hud/"), null, List.of(), true));
                }
            }
        }
        return entries;
    }

    private static void addDisaster(HudPanel panel, DisasterState state) {
        state.active().ifPresent(active -> panel.addRow(Entry.of(icon(active.type().getSerializedName()), active.type().getTranslatedName(),
                Component.translatable("terraviva.hud.disaster.active").withStyle(ChatFormatting.RED))));
        state.warning().ifPresent(type -> panel.addRow(warning(type)));
    }

    private static Entry warning(DisasterType type) {
        return new Entry(icon(type.getSerializedName()), null, List.of(type.getTranslatedName(),
                Component.translatable("terraviva.hud.disaster.warning").withStyle(ChatFormatting.GOLD)), true);
    }

    private static MutableComponent percent(int value) {
        return Component.translatable("terraviva.hud.percent", value);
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

    /** Espaço que o jogo ocupa com os ícones de efeito: os benéficos na primeira fileira, os demais na segunda. */
    private static int effectIconsHeight(LocalPlayer player) {
        int height = 0;
        for (MobEffectInstance effect : player.getActiveEffects()) {
            if (effect.showIcon()) {
                height = Math.max(height, effect.getEffect().value().isBeneficial() ? EFFECT_ROW_HEIGHT : 2 * EFFECT_ROW_HEIGHT);
            }
        }
        return height;
    }
}
