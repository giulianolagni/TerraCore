package com.terracore.lens;

import com.terracore.agriculture.CropCalendar;
import com.terracore.agriculture.Greenhouses;
import com.terracore.agriculture.SoilReport;
import com.terracore.agriculture.Soils;
import com.terracore.climate.Climate;
import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.Wind;
import com.terracore.config.ServerConfig;
import com.terracore.core.Durations;
import com.terracore.disaster.DisasterContent;
import com.terracore.disaster.ForecastText;
import com.terracore.disaster.WeatherStationBlock;
import com.terracore.engineering.BoilerBlockEntity;
import com.terracore.engineering.EngineeringContent;
import com.terracore.engineering.HeatNetworkReading;
import com.terracore.engineering.RadiatorBlockEntity;
import com.terracore.food.FoodStacks;
import com.terracore.food.IceboxBlock;
import com.terracore.food.IceboxBlockEntity;
import com.terracore.food.PreparationBlockEntity;
import com.terracore.food.PreparationStatus;
import com.terracore.food.PreservationBlockEntity;
import com.terracore.food.Process;
import com.terracore.food.SpoilageClock;
import com.terracore.instrument.WallThermometerBlockEntity;
import com.terracore.instrument.WeathervaneBlockEntity;
import com.terracore.livestock.HayTroughBlock;
import com.terracore.season.Season;
import com.terracore.season.Seasons;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Leituras dos blocos do mod e das plantações. Um módulo desligado não mostra nada. */
public final class BlockInspector {
    private static final double FRESH = 0.5;
    private static final double EXPIRING = 0.2;
    /** Vento mais fraco que isto não tem direção que valha mostrar. */
    private static final double CALM_KILOMETERS_PER_HOUR = 1;

    private BlockInspector() {
    }

    public static List<LensLine> inspect(ServerLevel level, BlockPos pos) {
        List<LensLine> lines = new ArrayList<>();
        BlockState state = level.getBlockState(pos);
        if (ServerConfig.INSTANCE.agriculture.isEnabled()) {
            addFarming(lines, level, pos, state);
        }
        if (ServerConfig.INSTANCE.engineering.isEnabled() && state.is(EngineeringContent.HEAT_PIPE)) {
            addNetwork(lines, HeatNetworkReading.at(level, pos));
        }
        if (ServerConfig.INSTANCE.livestock.isEnabled() && state.getBlock() instanceof HayTroughBlock) {
            int hay = state.getValue(HayTroughBlock.HAY);
            lines.add(LensLine.bar(Component.translatable("terracore.hay_trough.contents", hay, HayTroughBlock.CAPACITY), (double) hay / HayTroughBlock.CAPACITY));
        }
        if (ServerConfig.INSTANCE.disaster.isEnabled() && state.is(DisasterContent.WEATHER_STATION)) {
            addForecast(lines, level, pos);
        }
        switch (level.getBlockEntity(pos)) {
            case BoilerBlockEntity boiler when ServerConfig.INSTANCE.engineering.isEnabled() -> addBoiler(lines, level, boiler);
            case RadiatorBlockEntity radiator when ServerConfig.INSTANCE.engineering.isEnabled() -> addRadiator(lines, level, radiator);
            case PreparationBlockEntity preparation when ServerConfig.INSTANCE.food.isEnabled() && !preparation.isLocked() -> {
                addPreparation(lines, preparation);
                addFreshness(lines, level, preparation);
            }
            case PreservationBlockEntity storage when ServerConfig.INSTANCE.food.isEnabled() && !storage.isLocked() -> {
                addStorage(lines, level, storage, state);
                addFreshness(lines, level, storage);
            }
            case WallThermometerBlockEntity thermometer -> thermometer.celsius().ifPresent(celsius ->
                    lines.add(LensLine.text(Component.translatable("terracore.lens.temperature", decimal(celsius)))));
            case WeathervaneBlockEntity ignored -> lines.add(LensLine.text(wind(ExtremeWeather.wind(level), Climate.isUnderOpenSky(level, pos))));
            case null, default -> {
            }
        }
        return lines;
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static long percent(double fraction) {
        return Math.round(fraction * 100);
    }

    private static void addFarming(List<LensLine> lines, ServerLevel level, BlockPos pos, BlockState state) {
        if (CropCalendar.isCrop(state)) {
            CropCalendar.growth(state).ifPresent(growth -> lines.add(LensLine.bar(growth >= 1
                    ? Component.translatable("terracore.lens.mature").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("terracore.lens.growth", percent(growth)), growth)));
            addSeason(lines, level, pos, state);
        }
        @Nullable BlockPos soil = SoilReport.findSoil(level, pos);
        if (soil != null) {
            int fertility = Math.round(Soils.fertility(level, soil));
            lines.add(LensLine.bar(Component.translatable("terracore.soil.report", SoilReport.levelName(fertility), fertility), fertility / 100.0));
            // A terra vazia também responde se já dá para plantar fora de época.
            if (soil.equals(pos) && Greenhouses.covers(level, pos.above())) {
                lines.add(LensLine.text(Component.translatable("terracore.lens.greenhouse").withStyle(ChatFormatting.AQUA)));
            }
        }
    }

    private static void addSeason(List<LensLine> lines, ServerLevel level, BlockPos pos, BlockState state) {
        if (!Seasons.get(level).active()) {
            return;
        }
        Set<Season> seasons = CropCalendar.seasonsOf(state);
        lines.add(LensLine.text(seasons.isEmpty() ? Component.translatable("terracore.tooltip.crop.all_year").withStyle(ChatFormatting.GREEN)
                : Component.translatable("terracore.tooltip.crop.seasons", ComponentUtils.formatList(seasons, Component.literal(", "), Season::getTranslatedName))
                        .withStyle(CropCalendar.isInSeason(state, Seasons.get(level)) ? ChatFormatting.GREEN : ChatFormatting.RED)));
        if (Greenhouses.covers(level, pos)) {
            lines.add(LensLine.text(Component.translatable("terracore.lens.greenhouse").withStyle(ChatFormatting.AQUA)));
        } else if (!CropCalendar.isInSeason(state, Seasons.get(level))) {
            lines.add(LensLine.text(Component.translatable("terracore.lens.out_of_season").withStyle(ChatFormatting.RED)));
        }
    }

    private static void addNetwork(List<LensLine> lines, HeatNetworkReading network) {
        if (network.oversized()) {
            lines.add(LensLine.text(Component.translatable("terracore.boiler.oversized", ServerConfig.INSTANCE.engineering.maxNetworkSize.getAsInt())
                    .withStyle(ChatFormatting.RED)));
            return;
        }
        if (network.boilers() == 0) {
            lines.add(LensLine.text(Component.translatable("terracore.lens.no_boiler").withStyle(ChatFormatting.GRAY)));
        } else {
            lines.add(LensLine.bar(Component.translatable("terracore.lens.pressure", percent(network.pressure())), network.pressure()));
        }
        lines.add(LensLine.text(Component.translatable("terracore.lens.network", network.boilers(), network.pipes(), network.radiators())
                .withStyle(ChatFormatting.GRAY)));
    }

    private static void addBoiler(List<LensLine> lines, ServerLevel level, BoilerBlockEntity boiler) {
        lines.add(LensLine.bar(Component.translatable("terracore.lens.pressure", percent(boiler.pressure())), boiler.pressure()));
        lines.add(LensLine.bar(Component.translatable("terracore.lens.water", boiler.waterAmount(), BoilerBlockEntity.WATER_CAPACITY),
                (double) boiler.waterAmount() / BoilerBlockEntity.WATER_CAPACITY));
        lines.add(LensLine.text(Component.translatable("terracore.lens.fuel", boiler.fuelCount())));
        HeatNetworkReading network = HeatNetworkReading.at(level, boiler.getBlockPos());
        lines.add(LensLine.text(network.oversized()
                ? Component.translatable("terracore.boiler.oversized", ServerConfig.INSTANCE.engineering.maxNetworkSize.getAsInt()).withStyle(ChatFormatting.RED)
                : Component.translatable("terracore.lens.network", network.boilers(), network.pipes(), network.radiators()).withStyle(ChatFormatting.GRAY)));
    }

    private static void addRadiator(List<LensLine> lines, ServerLevel level, RadiatorBlockEntity radiator) {
        if (!radiator.isOpen(level)) {
            lines.add(LensLine.text(Component.translatable("terracore.radiator.closed", radiator.radius()).withStyle(ChatFormatting.RED)));
            return;
        }
        lines.add(LensLine.bar(Component.translatable("terracore.radiator.report", radiator.radius(), percent(radiator.heat())), radiator.heat()));
    }

    private static void addPreparation(List<LensLine> lines, PreparationBlockEntity preparation) {
        @Nullable Process process = preparation.process();
        if (process != null) {
            addProcess(lines, process);
            return;
        }
        PreparationStatus status = preparation.status();
        lines.add(LensLine.text((status == PreparationStatus.NEEDS_CONTAINER
                ? Component.translatable(status.translationKey(), preparation.wantedContainer().getHoverName())
                : Component.translatable(status.translationKey())).withStyle(status == PreparationStatus.EMPTY ? ChatFormatting.GRAY : ChatFormatting.GOLD)));
    }

    private static void addProcess(List<LensLine> lines, Process process) {
        lines.add(LensLine.bar(Component.translatable("terracore.lens.progress", percent(process.progress())), process.progress()));
        lines.add(LensLine.text((process.remaining() == Process.STOPPED ? Component.translatable("terracore.lens.stopped")
                : Component.translatable("terracore.lens.remaining", Durations.describe(process.remaining()))).withStyle(ChatFormatting.GRAY)));
    }

    private static void addStorage(List<LensLine> lines, ServerLevel level, PreservationBlockEntity storage, BlockState state) {
        @Nullable Process process = storage.process(level);
        if (process != null) {
            addProcess(lines, process);
        }
        if (storage instanceof IceboxBlockEntity icebox) {
            if (state.getValue(IceboxBlock.CRYOGENIC)) {
                lines.add(LensLine.text(Component.translatable("terracore.lens.cryogenic").withStyle(ChatFormatting.AQUA)));
            } else if (icebox.coldTicks() > 0) {
                lines.add(LensLine.text(Component.translatable("terracore.lens.ice", Durations.describe(icebox.coldTicks())).withStyle(ChatFormatting.AQUA)));
            } else {
                lines.add(LensLine.text(Component.translatable("terracore.lens.no_ice").withStyle(ChatFormatting.RED)));
            }
        }
    }

    /** O alimento guardado que está mais perto de estragar. */
    private static void addFreshness(List<LensLine> lines, ServerLevel level, Container container) {
        long now = SpoilageClock.now(level);
        ItemStack stalest = ItemStack.EMPTY;
        double lowest = Double.MAX_VALUE;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (FoodStacks.isPerishable(stack) && FoodStacks.remaining(stack, now) < lowest) {
                stalest = stack;
                lowest = FoodStacks.remaining(stack, now);
            }
        }
        if (!stalest.isEmpty()) {
            ChatFormatting color = lowest > FRESH ? ChatFormatting.GREEN : lowest > EXPIRING ? ChatFormatting.YELLOW : ChatFormatting.RED;
            lines.add(LensLine.bar(Component.translatable("terracore.lens.freshness", stalest.getHoverName(), percent(lowest)).withStyle(color), lowest));
        }
    }

    /** O nome do vento é o do lado de onde ele vem, como na seta do catavento. */
    static Component wind(Wind wind, boolean openSky) {
        if (!openSky) {
            return Component.translatable("terracore.lens.wind_sheltered").withStyle(ChatFormatting.GRAY);
        }
        double speed = wind.kilometersPerHour();
        return speed < CALM_KILOMETERS_PER_HOUR ? Component.translatable("terracore.lens.wind_calm").withStyle(ChatFormatting.GRAY)
                : Component.translatable("terracore.lens.wind", Component.translatable("terracore.compass." + Compass.opposite(wind.angle()).key()), Math.round(speed));
    }

    private static void addForecast(List<LensLine> lines, ServerLevel level, BlockPos pos) {
        if (!WeatherStationBlock.works(level, pos)) {
            lines.add(LensLine.text(Component.translatable("terracore.station.blocked").withStyle(ChatFormatting.RED)));
            return;
        }
        ForecastText.upcoming(level).forEach(line -> lines.add(LensLine.text(line)));
    }
}
