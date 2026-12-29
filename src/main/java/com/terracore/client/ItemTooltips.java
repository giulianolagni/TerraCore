package com.terracore.client;

import com.terracore.agriculture.AgricultureModule;
import com.terracore.agriculture.CropCalendar;
import com.terracore.almanac.AlmanacModule;
import com.terracore.atlas.AtlasModule;
import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import com.terracore.core.CryogenicCore;
import com.terracore.disaster.DisasterContent;
import com.terracore.ecology.FloraContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.Diet;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.Freshness;
import com.terracore.food.KitchenContent;
import com.terracore.food.MealEffect;
import com.terracore.food.NutritionGroup;
import com.terracore.food.Preservation;
import com.terracore.food.SpoilageClock;
import com.terracore.forge.ForgeContent;
import com.terracore.forge.ForgeMath;
import com.terracore.forge.HotMetal;
import com.terracore.forge.MetalHeat;
import com.terracore.forge.Sharpness;
import com.terracore.forge.Tempering;
import com.terracore.forge.ToolCare;
import com.terracore.health.CanteenItem;
import com.terracore.health.HealthContent;
import com.terracore.health.WaterContent;
import com.terracore.instrument.InstrumentContent;
import com.terracore.livestock.LivestockContent;
import com.terracore.season.Season;
import com.terracore.shelter.ShelterContent;
import com.terracore.thermal.ClimateSuit;
import com.terracore.thermal.Clothing;
import com.terracore.thermal.ClothingContent;
import com.terracore.thermal.Insulation;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.Nullable;

/** Dicas dos itens: validade, conservação, nutrição, água, isolamento, época de plantio, fio, têmpera e uso dos equipamentos. */
final class ItemTooltips {
    private static final double TICKS_PER_DAY = 24000;
    private static final double AGING = 0.5;
    private static final double EXPIRING = 0.2;

    /** Itens com uma linha que explica o uso. */
    private static final List<DeferredItem<?>> WEATHER_GEAR = List.of(DisasterContent.BAROMETER, DisasterContent.WEATHER_STATION_ITEM,
            DisasterContent.LIGHTNING_CONDENSER_ITEM, DisasterContent.SNOW_BOOTS, DisasterContent.SKIS);

    private static final List<DeferredItem<?>> CLIMATE_SUIT = List.copyOf(ClothingContent.CLIMATE_SET);

    private static final List<DeferredItem<? extends Item>> REMEDIES = List.of(HealthContent.SPLINT, HealthContent.BANDAGE,
            HealthContent.HERBAL_TEA, HealthContent.BERRY_TEA);

    private static final List<DeferredItem<?>> KITCHENWARE = List.of(FoodContent.ICEBOX_ITEM, FoodContent.THERMAL_BARREL_ITEM, KitchenContent.IRON_POT_ITEM,
            KitchenContent.FERMENTATION_BARREL_ITEM, KitchenContent.PRESERVE_JAR);

    private static final List<DeferredItem<?>> EXPEDITION_GEAR = List.of(ExpeditionContent.SLEEPING_BAG_ITEM, ExpeditionContent.CARGO_SLED_ITEM);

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
            REMEDIES.stream().filter(stack::is).forEach(item -> addUsage(lines, item.getId()));
        }
        if (stack.is(FloraContent.DRIED_HERBS)) {
            addUsage(lines, FloraContent.DRIED_HERBS.getId());
        }
        if (ServerConfig.INSTANCE.thermal.isEnabled()) {
            addInsulation(lines, Clothing.of(stack));
            addClimateSuit(lines, stack);
        }
        if (ServerConfig.INSTANCE.agriculture.isEnabled()) {
            addFarming(lines, stack);
        }
        if (ServerConfig.INSTANCE.forge.isEnabled()) {
            addMetalwork(lines, stack, Minecraft.getInstance().level.getGameTime());
        }
        if (ServerConfig.INSTANCE.disaster.isEnabled()) {
            WEATHER_GEAR.stream().filter(stack::is).forEach(item -> addUsage(lines, item.getId()));
        }
        if (ServerConfig.INSTANCE.engineering.isEnabled()) {
            EngineeringContent.blocks().stream().filter(block -> stack.is(block.asItem())).forEach(block -> addUsage(lines, block.getId()));
        }
        InstrumentContent.blocks().stream().filter(block -> stack.is(block.asItem())).forEach(block -> addUsage(lines, block.getId()));
        if (ServerConfig.INSTANCE.livestock.isEnabled() && stack.is(LivestockContent.HAY_TROUGH_ITEM)) {
            addUsage(lines, LivestockContent.HAY_TROUGH_ITEM.getId());
        }
        if (ServerConfig.INSTANCE.expedition.isEnabled()) {
            EXPEDITION_GEAR.stream().filter(stack::is).forEach(item -> addUsage(lines, item.getId()));
        }
        if (stack.is(CryogenicCore.ITEM)) {
            addUsage(lines, CryogenicCore.ITEM.getId());
        }
        if (stack.is(AlmanacModule.ALMANAC)) {
            addUsage(lines, AlmanacModule.ALMANAC.getId());
        }
        if (stack.is(AtlasModule.CARTOGRAPHER_COMPASS)) {
            addUsage(lines, AtlasModule.CARTOGRAPHER_COMPASS.getId());
            if (AtlasModule.isCompassRequired(ClientConfig.INSTANCE.map.requireCompass.getAsBoolean())) {
                lines.add(Component.translatable("terracore.tooltip.cartographer_compass.required").withStyle(ChatFormatting.GRAY));
            }
        }
        if (stack.is(ShelterContent.PORTABLE_TENT_ITEM)) {
            addUsage(lines, ShelterContent.PORTABLE_TENT_ITEM.getId());
        }
    }

    private static void addUsage(List<Component> lines, Identifier item) {
        lines.add(Component.translatable("terracore.tooltip." + item.getPath()).withStyle(ChatFormatting.GRAY));
    }

    private static void addClimateSuit(List<Component> lines, ItemStack stack) {
        if (CLIMATE_SUIT.stream().noneMatch(stack::is)) {
            return;
        }
        if (ClimateSuit.isRechargeable(stack)) {
            int percent = ClimateSuit.percent(stack);
            lines.add(Component.translatable("terracore.suit.charge", percent).withStyle(percent > 10 ? ChatFormatting.GREEN : ChatFormatting.RED));
            if (ClimateSuit.isCryogenic(stack)) {
                lines.add(Component.translatable("terracore.suit.cryogenic").withStyle(ChatFormatting.AQUA));
            }
            addUsage(lines, ClothingContent.CLIMATE_CHESTPLATE.getId());
        } else {
            lines.add(Component.translatable("terracore.tooltip.climate_suit").withStyle(ChatFormatting.GRAY));
        }
    }

    private static void addFood(List<Component> lines, ItemStack stack, long now) {
        KITCHENWARE.stream().filter(stack::is).forEach(item -> addUsage(lines, item.getId()));
        long shelfLife = FoodStacks.shelfLife(stack);
        if (shelfLife > 0) {
            @Nullable Freshness freshness = stack.get(FoodStacks.FRESHNESS.get());
            double remaining = FoodStacks.remaining(stack, now);
            if (freshness != null) {
                lines.add(condition(remaining));
            }
            int rate = freshness == null ? Freshness.NORMAL_RATE : freshness.rate();
            if (rate == 0) {
                lines.add(Component.translatable("terracore.tooltip.freshness.frozen").withStyle(ChatFormatting.AQUA));
            } else if (remaining > 0) {
                double days = remaining * shelfLife * Freshness.NORMAL_RATE / rate / TICKS_PER_DAY;
                lines.add(Component.translatable("terracore.tooltip.shelf_life", decimal(days)).withStyle(ChatFormatting.GRAY));
            }
        }
        Preservation preservation = FoodStacks.preservation(stack);
        if (preservation.salted()) {
            lines.add(Component.translatable("terracore.tooltip.salted").withStyle(ChatFormatting.BLUE));
        }
        if (preservation.smoked()) {
            lines.add(Component.translatable("terracore.tooltip.smoked").withStyle(ChatFormatting.BLUE));
        }
        List<NutritionGroup> groups = Diet.groupsOf(stack);
        if (!groups.isEmpty() && ServerConfig.INSTANCE.food.dietVarietyEnabled.getAsBoolean()) {
            lines.add(Component.translatable("terracore.tooltip.nutrition",
                    ComponentUtils.formatList(groups, Component.literal(", "), NutritionGroup::getTranslatedName)).withStyle(ChatFormatting.DARK_GREEN));
        }
        addEffect(lines, MealEffect.of(stack));
    }

    private static void addEffect(List<Component> lines, @Nullable MobEffectInstance effect) {
        if (effect != null) {
            lines.add(describe(effect).withStyle(effect.getEffect().value().getCategory().getTooltipFormatting()));
        }
    }

    /** Como nas poções: nome, nível e duração. */
    private static MutableComponent describe(MobEffectInstance effect) {
        MutableComponent name = Component.translatable(effect.getDescriptionId());
        if (effect.getAmplifier() > 0) {
            name = Component.translatable("potion.withAmplifier", name, Component.translatable("potion.potency." + effect.getAmplifier()));
        }
        float ticksPerSecond = Minecraft.getInstance().level == null ? 20 : Minecraft.getInstance().level.tickRateManager().tickrate();
        return Component.translatable("potion.withDuration", name, MobEffectUtil.formatDuration(effect, 1, ticksPerSecond));
    }

    private static Component condition(double remaining) {
        int percent = (int) Math.round(remaining * 100);
        if (remaining <= 0) {
            return Component.translatable("terracore.tooltip.freshness.spoiled").withStyle(ChatFormatting.RED);
        }
        if (remaining < EXPIRING) {
            return Component.translatable("terracore.tooltip.freshness.expiring", percent).withStyle(ChatFormatting.GOLD);
        }
        return remaining < AGING
                ? Component.translatable("terracore.tooltip.freshness.aging", percent).withStyle(ChatFormatting.YELLOW)
                : Component.translatable("terracore.tooltip.freshness.fresh", percent).withStyle(ChatFormatting.GREEN);
    }

    private static void addWater(List<Component> lines, ItemStack stack) {
        WaterContent water = WaterContent.of(stack);
        if (stack.is(HealthContent.LEATHER_CANTEEN)) {
            lines.add(water.sips() == 0
                    ? Component.translatable("terracore.tooltip.water.empty").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("terracore.tooltip.water.sips", water.sips(), CanteenItem.CAPACITY).withStyle(ChatFormatting.GRAY));
        }
        if (water.sips() > 0) {
            lines.add(water.purified()
                    ? Component.translatable("terracore.tooltip.water.purified").withStyle(ChatFormatting.AQUA)
                    : Component.translatable("terracore.tooltip.water.raw").withStyle(ChatFormatting.YELLOW));
        }
        if (water.chilled()) {
            lines.add(Component.translatable("terracore.tooltip.water.chilled").withStyle(ChatFormatting.AQUA));
            addEffect(lines, CanteenItem.CHILLED_SIP.instance());
        }
        @Nullable Float hydration = stack.typeHolder().getData(HealthContent.HYDRATION);
        if (hydration != null) {
            lines.add(Component.translatable("terracore.tooltip.hydration", decimal(hydration)).withStyle(ChatFormatting.BLUE));
        }
    }

    private static void addInsulation(List<Component> lines, Insulation insulation) {
        if (insulation.equals(Insulation.NONE)) {
            return;
        }
        lines.add(CommonComponents.EMPTY);
        addDegrees(lines, "terracore.tooltip.insulation.cold", insulation.cold());
        addDegrees(lines, "terracore.tooltip.insulation.heat", insulation.heat());
    }

    private static void addDegrees(List<Component> lines, String key, float degrees) {
        if (degrees != 0) {
            lines.add(Component.translatable(key, (degrees > 0 ? "+" : "") + decimal(degrees))
                    .withStyle(degrees > 0 ? ChatFormatting.BLUE : ChatFormatting.RED));
        }
    }

    private static void addFarming(List<Component> lines, ItemStack stack) {
        if (stack.is(AgricultureModule.COMPOST)) {
            lines.add(Component.translatable("terracore.tooltip.compost").withStyle(ChatFormatting.GRAY));
        }
        if (!(stack.getItem() instanceof BlockItem item) || !CropCalendar.isCrop(item.getBlock().defaultBlockState())) {
            return;
        }
        BlockState crop = item.getBlock().defaultBlockState();
        Set<Season> seasons = CropCalendar.seasonsOf(crop);
        lines.add((seasons.isEmpty()
                ? Component.translatable("terracore.tooltip.crop.all_year")
                : Component.translatable("terracore.tooltip.crop.seasons", ComponentUtils.formatList(seasons, Component.literal(", "), Season::getTranslatedName)))
                .withStyle(ChatFormatting.DARK_GREEN));
        if (crop.is(CropCalendar.FROST_HARDY)) {
            lines.add(Component.translatable("terracore.tooltip.crop.frost_hardy").withStyle(ChatFormatting.AQUA));
        }
    }

    private static void addMetalwork(List<Component> lines, ItemStack stack, long now) {
        if (stack.is(ForgeContent.QUENCHING_OIL)) {
            lines.add(Component.translatable("terracore.tooltip.quenching_oil").withStyle(ChatFormatting.GRAY));
        }
        if (stack.has(ForgeContent.SHARPNESS.get())) {
            lines.add(Component.translatable("terracore.tooltip.sharpness", Math.round(Sharpness.remaining(stack) * 100)).withStyle(ChatFormatting.BLUE));
        }
        @Nullable Tempering tempering = stack.get(ForgeContent.TEMPERING.get());
        if (tempering != null) {
            lines.add(Component.translatable("terracore.tooltip.tempering", tempering.getTranslatedName(),
                    Math.round(ToolCare.durabilityBonus(stack) * 100)).withStyle(ChatFormatting.BLUE));
        }
        if (stack.getAttributeModifiers().modifiers().stream().anyMatch(entry -> entry.attribute().is(Attributes.ATTACK_DAMAGE))) {
            addBonus(lines, "terracore.tooltip.damage_bonus", ToolCare.damageBonus(stack));
        }
        addBonus(lines, "terracore.tooltip.mining_bonus", ToolCare.miningBonus(stack));
        if (stack.has(ForgeContent.METAL_HEAT.get())) {
            float celsius = MetalHeat.celsius(stack, now);
            if (celsius >= ForgeMath.COLD_CELSIUS) {
                lines.add(HotMetal.describe(celsius));
            }
        }
    }

    private static void addBonus(List<Component> lines, String key, double bonus) {
        long percent = Math.round(bonus * 100);
        if (percent > 0) {
            lines.add(Component.translatable(key, percent).withStyle(ChatFormatting.BLUE));
        }
    }

    /** Uma casa decimal, sem o zero final. */
    private static String decimal(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
