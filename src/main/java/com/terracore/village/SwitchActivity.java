package com.terracore.village;

import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.npc.villager.Villager;

/** Põe o aldeão na atividade de abrigo quando o tempo fica perigoso, ou o devolve à rotina quando o perigo passa. */
final class SwitchActivity extends Behavior<Villager> {
    private static final int CHECK_TICKS = 20;

    private final boolean entering;
    private long nextCheck;

    SwitchActivity(boolean entering) {
        super(Map.of());
        this.entering = entering;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager villager) {
        long now = level.getGameTime();
        if (now < this.nextCheck) {
            return false;
        }
        // O sorteio espalha a reação da vila por cerca de um segundo.
        this.nextCheck = now + CHECK_TICKS + villager.getRandom().nextInt(CHECK_TICKS);
        return this.entering ? WeatherShelter.shouldEnter(level, villager) : WeatherShelter.shouldLeave(level, villager);
    }

    @Override
    protected void start(ServerLevel level, Villager villager, long time) {
        var brain = villager.getBrain();
        if (this.entering) {
            brain.setActiveActivityIfPossible(WeatherShelter.TAKE_SHELTER.get());
        } else {
            // O horário só é consultado de tempos em tempos: até lá o aldeão fica livre, e a atividade livre o consulta.
            brain.useDefaultActivity();
            brain.updateActivityFromSchedule(level.environmentAttributes(), time, villager.position());
        }
    }
}
