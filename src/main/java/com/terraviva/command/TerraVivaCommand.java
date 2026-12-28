package com.terraviva.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import com.terraviva.disaster.ActiveDisaster;
import com.terraviva.disaster.DisasterType;
import com.terraviva.disaster.Disasters;
import com.terraviva.disaster.ForecastText;
import com.terraviva.disaster.PlannedDisaster;
import com.terraviva.ecology.Wildlife;
import com.terraviva.ecology.WildlifeMath;
import com.terraviva.season.Season;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.SeasonPhase;
import com.terraviva.season.Seasons;
import com.terraviva.season.SolarCycle;
import com.terraviva.season.SubSeason;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comandos de administração:
 * <ul>
 *   <li>{@code /terraviva season get}</li>
 *   <li>{@code /terraviva season set <estação> <subestação>}</li>
 *   <li>{@code /terraviva day set <dia do ano>}</li>
 *   <li>{@code /terraviva disaster list}</li>
 *   <li>{@code /terraviva disaster trigger <tipo>}</li>
 *   <li>{@code /terraviva disaster stop}</li>
 *   <li>{@code /terraviva forecast}</li>
 *   <li>{@code /terraviva wildlife}</li>
 * </ul>
 */
public final class TerraVivaCommand {
    private static final SimpleCommandExceptionType SEASONS_DISABLED =
            new SimpleCommandExceptionType(Component.translatable("commands.terraviva.season.disabled"));
    private static final DynamicCommandExceptionType DAY_OUT_OF_RANGE =
            new DynamicCommandExceptionType(days -> Component.translatable("commands.terraviva.day.out_of_range", days));
    private static final SimpleCommandExceptionType DISASTERS_DISABLED =
            new SimpleCommandExceptionType(Component.translatable("commands.terraviva.disaster.disabled"));
    private static final DynamicCommandExceptionType DISASTER_TYPE_DISABLED =
            new DynamicCommandExceptionType(type -> Component.translatable("commands.terraviva.disaster.type_disabled", type));
    private static final SimpleCommandExceptionType NO_DISASTER =
            new SimpleCommandExceptionType(Component.translatable("commands.terraviva.disaster.none"));
    private static final SimpleCommandExceptionType WILDLIFE_DISABLED =
            new SimpleCommandExceptionType(Component.translatable("commands.terraviva.wildlife.disabled"));

    private TerraVivaCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(TerraViva.MOD_ID)
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("season")
                        .then(Commands.literal("get").executes(context -> getSeason(context.getSource())))
                        .then(setSeason()))
                .then(Commands.literal("day")
                        .then(Commands.literal("set")
                                .then(Commands.argument("day", IntegerArgument.integer(1))
                                        .executes(context -> setDay(context.getSource(), IntegerArgument.getInteger(context, "day"))))))
                .then(Commands.literal("disaster")
                        .then(Commands.literal("list").executes(context -> listDisasters(context.getSource())))
                        .then(triggerDisaster())
                        .then(Commands.literal("stop").executes(context -> stopDisaster(context.getSource()))))
                .then(Commands.literal("forecast").executes(context -> forecast(context.getSource())))
                .then(Commands.literal("wildlife").executes(context -> wildlife(context.getSource()))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> triggerDisaster() {
        var trigger = Commands.literal("trigger");
        for (DisasterType type : DisasterType.values()) {
            trigger.then(Commands.literal(type.getSerializedName()).executes(context -> triggerDisaster(context.getSource(), type)));
        }
        return trigger;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> setSeason() {
        var set = Commands.literal("set");
        for (Season season : Season.values()) {
            var seasonNode = Commands.literal(season.name().toLowerCase(Locale.ROOT));
            for (SubSeason subSeason : SubSeason.values()) {
                SeasonPhase phase = SeasonPhase.of(season, subSeason);
                seasonNode.then(Commands.literal(subSeason.name().toLowerCase(Locale.ROOT))
                        .executes(context -> setPhase(context.getSource(), phase)));
            }
            set.then(seasonNode);
        }
        return set;
    }

    private static int getSeason(CommandSourceStack source) throws CommandSyntaxException {
        requireSeasons();
        SeasonDate date = Seasons.date(source.getServer());
        double daylight = SolarCycle.daylightFraction(date.startOfDayOrPhase().yearProgress(),
                ServerConfig.INSTANCE.season.dayLengthVariationMultiplier.getAsDouble());
        source.sendSuccess(() -> Component.translatable("commands.terraviva.season.get", date.phase().getTranslatedName(),
                date.dayOfYear(), date.daysPerYear(), date.year(), Math.round(daylight * 100)), false);
        return date.dayOfYear();
    }

    private static int setPhase(CommandSourceStack source, SeasonPhase phase) throws CommandSyntaxException {
        requireSeasons();
        SeasonDate date = Seasons.setPhase(source.getServer(), phase);
        source.sendSuccess(() -> Component.translatable("commands.terraviva.season.set", phase.getTranslatedName(),
                date.dayOfYear(), date.daysPerYear()), true);
        return date.dayOfYear();
    }

    private static int setDay(CommandSourceStack source, int day) throws CommandSyntaxException {
        requireSeasons();
        int daysPerYear = SeasonDate.daysPerYear(ServerConfig.INSTANCE.season.daysPerSeason.getAsInt());
        if (day > daysPerYear) {
            throw DAY_OUT_OF_RANGE.create(daysPerYear);
        }
        SeasonDate date = Seasons.setDayOfYear(source.getServer(), day);
        source.sendSuccess(() -> Component.translatable("commands.terraviva.day.set", date.dayOfYear(), date.daysPerYear(),
                date.phase().getTranslatedName()), true);
        return date.dayOfYear();
    }

    /** Os tipos, com a estação, a duração e a situação de cada um. Retorna quantos estão ligados. */
    private static int listDisasters(CommandSourceStack source) throws CommandSyntaxException {
        requireDisasters();
        Optional<DisasterType> active = Disasters.current().map(ActiveDisaster::type);
        source.sendSuccess(() -> Component.translatable("commands.terraviva.disaster.list"), false);
        int enabled = 0;
        for (DisasterType type : DisasterType.values()) {
            var options = ServerConfig.INSTANCE.disaster.event(type);
            boolean isEnabled = options.enabled().getAsBoolean();
            enabled += isEnabled ? 1 : 0;
            String status = !isEnabled ? "disabled" : active.filter(type::equals).isPresent() ? "active" : "enabled";
            source.sendSuccess(() -> Component.translatable("commands.terraviva.disaster.list.entry", type.getTranslatedName(),
                    type.season().getTranslatedName(), options.durationTicks().getAsInt(),
                    Component.translatable("commands.terraviva.disaster.status." + status)), false);
        }
        return enabled;
    }

    private static int triggerDisaster(CommandSourceStack source, DisasterType type) throws CommandSyntaxException {
        requireDisasters();
        if (!ServerConfig.INSTANCE.disaster.event(type).enabled().getAsBoolean()) {
            throw DISASTER_TYPE_DISABLED.create(type.getTranslatedName());
        }
        ActiveDisaster started = Disasters.trigger(source.getServer(), type);
        source.sendSuccess(() -> Component.translatable("commands.terraviva.disaster.trigger", type.getTranslatedName(),
                started.endsAt() - started.startedAt()), true);
        return 1;
    }

    private static int stopDisaster(CommandSourceStack source) throws CommandSyntaxException {
        ActiveDisaster stopped = Disasters.stop(source.getServer()).orElseThrow(NO_DISASTER::create);
        source.sendSuccess(() -> Component.translatable("commands.terraviva.disaster.stop", stopped.type().getTranslatedName()), true);
        return 1;
    }

    /** Mostra toda a fila planejada, além do alcance da estação meteorológica. Retorna quantos eventos há nela. */
    private static int forecast(CommandSourceStack source) throws CommandSyntaxException {
        requireDisasters();
        var server = source.getServer();
        Disasters.current().ifPresent(active -> source.sendSuccess(() -> ForecastText.active(active, server.overworld().getGameTime()), false));
        long clock = Seasons.clockTicks(server);
        List<PlannedDisaster> planned = Disasters.planned(server);
        if (planned.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.terraviva.forecast.empty"), false);
        }
        planned.forEach(event -> source.sendSuccess(() -> ForecastText.planned(event, clock), false));
        return planned.size();
    }

    /** Situação da fauna na região de quem executa. Retorna a porcentagem de surgimentos que ainda acontece. */
    private static int wildlife(CommandSourceStack source) throws CommandSyntaxException {
        var config = ServerConfig.INSTANCE.ecology;
        if (!config.isEnabled() || !config.huntingPressureEnabled.getAsBoolean()) {
            throw WILDLIFE_DISABLED.create();
        }
        double pressure = Wildlife.pressure(source.getLevel(), BlockPos.containing(source.getPosition()));
        int spawns = (int) Math.round(WildlifeMath.spawnFactor(pressure) * 100);
        source.sendSuccess(() -> Component.translatable("commands.terraviva.wildlife", String.format(Locale.ROOT, "%.1f", pressure),
                Math.round(WildlifeMath.MAX_PRESSURE), spawns), false);
        return spawns;
    }

    private static void requireDisasters() throws CommandSyntaxException {
        if (!ServerConfig.INSTANCE.disaster.isEnabled()) {
            throw DISASTERS_DISABLED.create();
        }
    }

    private static void requireSeasons() throws CommandSyntaxException {
        if (!ServerConfig.INSTANCE.season.isEnabled()) {
            throw SEASONS_DISABLED.create();
        }
    }
}
