package com.terraviva.ecology;

import com.terraviva.climate.Climate;
import com.terraviva.climate.ExtremeWeather;
import com.terraviva.config.ServerConfig;
import com.terraviva.season.Season;
import com.terraviva.season.Seasons;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.wolf.Wolf;

/** A matilha em volta de um lobo selvagem e o inverno que a deixa agressiva. */
final class WolfPack {
    private static final double RANGE = 24;
    private static final double FREEZING_CELSIUS = 0;
    /** Um lobo sozinho nunca ataca por território nem persegue presas grandes. */
    private static final int HUNTING_SIZE = 2;

    private WolfPack() {
    }

    /** Se o lobo se comporta como parte de uma matilha de inverno. Os domesticados e os filhotes ficam de fora. */
    static boolean isActive(Wolf wolf) {
        var config = ServerConfig.INSTANCE.ecology;
        return wolf.level() instanceof ServerLevel level && !wolf.isTame() && !wolf.isBaby()
                && config.isEnabled() && config.predationMultiplier.getAsDouble() > 0 && isHarshWinter(level, wolf);
    }

    /** Sorteia, na frequência da config, se o lobo aproveita esta oportunidade de caçar ou defender o território. */
    static boolean takesAction(Wolf wolf) {
        double chance = WildlifeMath.actionChance(ServerConfig.INSTANCE.ecology.predationMultiplier.getAsDouble());
        return wolf.getRandom().nextDouble() < chance && isActive(wolf);
    }

    private static boolean isHarshWinter(ServerLevel level, Wolf wolf) {
        return ExtremeWeather.get(level).snowstorm()
                || Seasons.get(level).is(Season.WINTER) && Climate.airTemperature(level, wolf.blockPosition()) <= FREEZING_CELSIUS;
    }

    /** Lobos selvagens adultos por perto, incluindo o próprio. */
    static List<Wolf> members(Wolf wolf) {
        return wolf.level().getEntitiesOfClass(Wolf.class, wolf.getBoundingBox().inflate(RANGE, RANGE / 2, RANGE),
                member -> member.isAlive() && !member.isTame() && !member.isBaby());
    }

    static boolean canHunt(Wolf wolf) {
        return members(wolf).size() >= HUNTING_SIZE;
    }

    /** O mais antigo da matilha: assim todos concordam sobre quem seguir. */
    static Wolf leader(Wolf wolf) {
        return members(wolf).stream().min(Comparator.comparingInt(Wolf::getId)).orElse(wolf);
    }
}
