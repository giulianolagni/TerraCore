package com.terraviva.ecology;

import com.terraviva.config.ServerConfig;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.Seasons;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/** API das populações selvagens: a caça esvazia a região, e a primavera a recupera. */
public final class Wildlife {
    private Wildlife() {
    }

    private static boolean isEnabled() {
        var config = ServerConfig.INSTANCE.ecology;
        return config.isEnabled() && config.huntingPressureEnabled.getAsBoolean();
    }

    /**
     * Se o animal nasceu na natureza e não tem dono. Crias de fazenda, ovos e animais de gerador não contam, então abater
     * o próprio rebanho nunca esvazia a região.
     */
    public static boolean isWild(LivingEntity entity) {
        if (!(entity instanceof Mob mob) || mob.getType().getCategory() != MobCategory.CREATURE
                || mob instanceof TamableAnimal pet && pet.isTame() || mob instanceof AbstractHorse horse && horse.isTamed()) {
            return false;
        }
        EntitySpawnReason origin = mob.getSpawnType();
        return origin == EntitySpawnReason.NATURAL || origin == EntitySpawnReason.CHUNK_GENERATION;
    }

    /** Pressão de caça na região, de 0 a {@link WildlifeMath#MAX_PRESSURE}. */
    public static double pressure(ServerLevel level, BlockPos pos) {
        return isEnabled() ? current(level).pressureAt(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) : 0;
    }

    public static void setPressure(ServerLevel level, BlockPos pos, double pressure) {
        current(level).setPressureAt(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), pressure);
    }

    /** Dados da dimensão já com a recuperação até este instante. */
    private static WildlifeData current(ServerLevel level) {
        WildlifeData data = WildlifeData.get(level);
        SeasonDate date = Seasons.date(level.getServer());
        data.advanceTo((double) date.ticks() / date.ticksPerYear(), Seasons.get(level).active(),
                ServerConfig.INSTANCE.ecology.reproductionMultiplier.getAsDouble());
        return data;
    }

    static void tick(ServerLevel level) {
        if (isEnabled() && level.getGameTime() % ServerConfig.INSTANCE.ecology.updateIntervalTicks.getAsInt() == 0) {
            current(level);
        }
    }

    /** O crédito do abate cobre também flechas, armadilhas e animais de estimação do jogador. */
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level() instanceof ServerLevel level && isEnabled() && isWild(victim)
                && victim.getKillCredit() instanceof ServerPlayer hunter && !hunter.isCreative()) {
            double before = pressure(level, victim.blockPosition());
            double after = WildlifeMath.afterKill(before, ServerConfig.INSTANCE.ecology.populationCapMultiplier.getAsDouble());
            setPressure(level, victim.blockPosition(), after);
            warn(hunter, WildlifeMath.spawnFactor(before), WildlifeMath.spawnFactor(after));
        }
    }

    /** Avisa só quando a situação muda, para o jogador poder parar a tempo. */
    private static void warn(ServerPlayer hunter, double before, double after) {
        if (after <= 0 && before > 0) {
            hunter.sendOverlayMessage(Component.translatable("terraviva.wildlife.depleted").withStyle(ChatFormatting.RED));
        } else if (after < 1 && before >= 1) {
            hunter.sendOverlayMessage(Component.translatable("terraviva.wildlife.declining").withStyle(ChatFormatting.GOLD));
        }
    }

    /**
     * Reprova parte dos surgimentos naturais onde a caça foi excessiva. Os animais que nascem com o terreno passam pelo
     * mesmo evento em outra thread, com um mundo parcial, e não são afetados.
     */
    static void onSpawnCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getSpawnType() != EntitySpawnReason.NATURAL || !event.getDefaultResult()
                || event.getEntityType().getCategory() != MobCategory.CREATURE
                || !(event.getLevel() instanceof ServerLevel level) || !isEnabled()) {
            return;
        }
        double factor = WildlifeMath.spawnFactor(pressure(level, event.getPos()));
        if (factor < 1 && event.getRandom().nextDouble() >= factor) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }
}
