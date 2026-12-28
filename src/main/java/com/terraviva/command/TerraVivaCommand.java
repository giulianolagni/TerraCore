package com.terraviva.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import com.terraviva.season.Season;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.SeasonPhase;
import com.terraviva.season.Seasons;
import com.terraviva.season.SolarCycle;
import com.terraviva.season.SubSeason;
import java.util.Locale;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comandos de administração:
 * <ul>
 *   <li>{@code /terraviva season get}</li>
 *   <li>{@code /terraviva season set <estação> <subestação>}</li>
 *   <li>{@code /terraviva day set <dia do ano>}</li>
 * </ul>
 */
public final class TerraVivaCommand {
    private static final SimpleCommandExceptionType SEASONS_DISABLED =
            new SimpleCommandExceptionType(Component.translatable("commands.terraviva.season.disabled"));
    private static final DynamicCommandExceptionType DAY_OUT_OF_RANGE =
            new DynamicCommandExceptionType(days -> Component.translatable("commands.terraviva.day.out_of_range", days));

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
                                        .executes(context -> setDay(context.getSource(), IntegerArgument.getInteger(context, "day")))))));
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

    private static void requireSeasons() throws CommandSyntaxException {
        if (!ServerConfig.INSTANCE.season.isEnabled()) {
            throw SEASONS_DISABLED.create();
        }
    }
}
