package com.terracore.village;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.disaster.DisasterType;
import com.terracore.disaster.Disasters;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.DoNothing;
import net.minecraft.world.entity.ai.behavior.RunOne;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTarget;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * Atividade em que os aldeões largam o que fazem e esperam o desastre passar debaixo de um teto. Ela só toma o lugar da
 * rotina: pânico, invasões e trocas em andamento continuam valendo mais.
 */
public final class WeatherShelter {
    static final DeferredRegister<Activity> ACTIVITIES = DeferredRegister.create(Registries.ACTIVITY, TerraCore.MOD_ID);
    public static final Supplier<Activity> TAKE_SHELTER = ACTIVITIES.register("take_shelter", id -> new Activity(id.toString()));

    private static final Set<Activity> ROUTINE = Set.of(Activity.WORK, Activity.MEET, Activity.IDLE, Activity.PLAY, Activity.REST);

    private WeatherShelter() {
    }

    /** Chamado a cada vez que o jogo monta o cérebro de um aldeão, nos dois lados: não pode ler a config. */
    public static void addTo(Brain<Villager> brain) {
        brain.addActivity(Activity.CORE, ImmutableList.of(Pair.of(1, new SwitchActivity(true))), Set.of(), Set.of());
        brain.addActivity(TAKE_SHELTER.get(), ImmutableList.of(
                Pair.of(0, new SwitchActivity(false)),
                Pair.of(1, new GoUnderCover()),
                Pair.of(5, new RunOne<>(ImmutableList.of(
                        Pair.of(SetEntityLookTarget.create(EntityTypes.VILLAGER, 8), 2),
                        Pair.of(SetEntityLookTarget.create(EntityTypes.PLAYER, 8), 2),
                        Pair.of(new DoNothing(30, 60), 4))))), Set.of(), Set.of());
    }

    /** Se a rotina deve dar lugar ao abrigo. Quem tem casa e já é hora de dormir vai para a cama, que também abriga. */
    static boolean shouldEnter(ServerLevel level, Villager villager) {
        return !villager.isTrading() && !villager.isSleeping()
                && villager.getBrain().getActiveNonCoreActivity().filter(ROUTINE::contains).isPresent()
                && !isBedtime(level, villager) && isDangerous(level, villager);
    }

    static boolean shouldLeave(ServerLevel level, Villager villager) {
        return isBedtime(level, villager) || !isDangerous(level, villager);
    }

    private static boolean isBedtime(ServerLevel level, Villager villager) {
        var schedule = villager.isBaby() ? EnvironmentAttributes.BABY_VILLAGER_ACTIVITY : EnvironmentAttributes.VILLAGER_ACTIVITY;
        return villager.getBrain().hasMemoryValue(MemoryModuleType.HOME)
                && level.environmentAttributes().getValue(schedule, villager.position()) == Activity.REST;
    }

    /** O vendaval vale em qualquer lugar, a nevasca só onde neva ou chove e a onda de calor só de dia. */
    private static boolean isDangerous(ServerLevel level, Villager villager) {
        var config = ServerConfig.INSTANCE.village;
        if (!config.isEnabled() || !config.disasterShelterEnabled.getAsBoolean()) {
            return false;
        }
        @Nullable DisasterType type = Disasters.get(level).active().map(active -> active.type()).orElse(null);
        return switch (type) {
            case GALE -> true;
            case BLIZZARD -> level.getBiome(villager.blockPosition()).value().hasPrecipitation();
            case HEAT_WAVE -> level.isBrightOutside();
            case MONSOON -> false;
            case null -> false;
        };
    }
}
