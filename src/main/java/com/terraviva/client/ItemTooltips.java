package com.terraviva.client;

import com.terraviva.config.ServerConfig;
import com.terraviva.food.Diet;
import com.terraviva.food.FoodStacks;
import com.terraviva.food.Freshness;
import com.terraviva.food.NutritionGroup;
import com.terraviva.food.Preservation;
import com.terraviva.food.SpoilageClock;
import com.terraviva.health.CanteenItem;
import com.terraviva.health.HealthContent;
import com.terraviva.health.WaterContent;
import com.terraviva.thermal.Clothing;
import com.terraviva.thermal.Insulation;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;

/** Dicas dos itens: validade, conservação, nutrição, água e isolamento. */
final class ItemTooltips {
    private static final double TICKS_PER_DAY = 24000;
    private static final double AGING = 0.5;
    private static final double EXPIRING = 0.2;

    private ItemTooltips() {
    }

    static void onTooltip(ItemTooltipEvent event) {
        // A busca do criativo pede dicas antes de haver um mundo, quando a config e os data maps ainda não existem.
        if (Minecraft.getInstance().level == null || !ServerConfig.SPEC.isLoaded()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (ServerConfig.INSTANCE.food.isEnabled()) {
            addFood(lines, stack, SpoilageClock.now(Minecraft.getInstance().level));
        }
        if (ServerConfig.INSTANCE.health.isEnabled()) {
            addWater(lines, stack);
        }
        if (ServerConfig.INSTANCE.thermal.isEnabled()) {
            addInsulation(lines, Clothing.of(stack));
        }
    }

    private static void addFood(List<Component> lines, ItemStack stack, long now) {
        long shelfLife = FoodStacks.shelfLife(stack);
        if (shelfLife > 0) {
            @Nullable Freshness freshness = stack.get(FoodStacks.FRESHNESS.get());
            double remaining = FoodStacks.remaining(stack, now);
            if (freshness != null) {
                lines.add(condition(remaining));
            }
            int rate = freshness == null ? Freshness.NORMAL_RATE : freshness.rate();
            if (rate == 0) {
                lines.add(Component.translatable("terraviva.tooltip.freshness.frozen").withStyle(ChatFormatting.AQUA));
            } else if (remaining > 0) {
                double days = remaining * shelfLife * Freshness.NORMAL_RATE / rate / TICKS_PER_DAY;
                lines.add(Component.translatable("terraviva.tooltip.shelf_life", decimal(days)).withStyle(ChatFormatting.GRAY));
            }
        }
        Preservation preservation = FoodStacks.preservation(stack);
        if (preservation.salted()) {
            lines.add(Component.translatable("terraviva.tooltip.salted").withStyle(ChatFormatting.BLUE));
        }
        if (preservation.smoked()) {
            lines.add(Component.translatable("terraviva.tooltip.smoked").withStyle(ChatFormatting.BLUE));
        }
        List<NutritionGroup> groups = Diet.groupsOf(stack);
        if (!groups.isEmpty() && ServerConfig.INSTANCE.food.dietVarietyEnabled.getAsBoolean()) {
            lines.add(Component.translatable("terraviva.tooltip.nutrition",
                    ComponentUtils.formatList(groups, Component.literal(", "), NutritionGroup::getTranslatedName)).withStyle(ChatFormatting.DARK_GREEN));
        }
    }

    private static Component condition(double remaining) {
        int percent = (int) Math.round(remaining * 100);
        if (remaining <= 0) {
            return Component.translatable("terraviva.tooltip.freshness.spoiled").withStyle(ChatFormatting.RED);
        }
        if (remaining < EXPIRING) {
            return Component.translatable("terraviva.tooltip.freshness.expiring", percent).withStyle(ChatFormatting.GOLD);
        }
        return remaining < AGING
                ? Component.translatable("terraviva.tooltip.freshness.aging", percent).withStyle(ChatFormatting.YELLOW)
                : Component.translatable("terraviva.tooltip.freshness.fresh", percent).withStyle(ChatFormatting.GREEN);
    }

    private static void addWater(List<Component> lines, ItemStack stack) {
        WaterContent water = WaterContent.of(stack);
        if (stack.is(HealthContent.LEATHER_CANTEEN)) {
            lines.add(water.sips() == 0
                    ? Component.translatable("terraviva.tooltip.water.empty").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("terraviva.tooltip.water.sips", water.sips(), CanteenItem.CAPACITY).withStyle(ChatFormatting.GRAY));
        }
        if (water.sips() > 0) {
            lines.add(water.purified()
                    ? Component.translatable("terraviva.tooltip.water.purified").withStyle(ChatFormatting.AQUA)
                    : Component.translatable("terraviva.tooltip.water.raw").withStyle(ChatFormatting.YELLOW));
        }
        @Nullable Float hydration = stack.typeHolder().getData(HealthContent.HYDRATION);
        if (hydration != null) {
            lines.add(Component.translatable("terraviva.tooltip.hydration", decimal(hydration)).withStyle(ChatFormatting.BLUE));
        }
    }

    private static void addInsulation(List<Component> lines, Insulation insulation) {
        if (insulation.equals(Insulation.NONE)) {
            return;
        }
        lines.add(CommonComponents.EMPTY);
        addDegrees(lines, "terraviva.tooltip.insulation.cold", insulation.cold());
        addDegrees(lines, "terraviva.tooltip.insulation.heat", insulation.heat());
    }

    private static void addDegrees(List<Component> lines, String key, float degrees) {
        if (degrees != 0) {
            lines.add(Component.translatable(key, (degrees > 0 ? "+" : "") + decimal(degrees))
                    .withStyle(degrees > 0 ? ChatFormatting.BLUE : ChatFormatting.RED));
        }
    }

    /** Uma casa decimal, sem o zero final. */
    private static String decimal(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
