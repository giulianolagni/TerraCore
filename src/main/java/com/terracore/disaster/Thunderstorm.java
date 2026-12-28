package com.terracore.disaster;

import com.terracore.config.ServerConfig;
import com.terracore.mixin.ServerLevelInvoker;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Raios da monção, além dos que qualquer tempestade do jogo tem. */
final class Thunderstorm {
    /** Em média, um raio a cada tantos ticks em volta de cada grupo de jogadores. */
    private static final double INTERVAL = 200;
    private static final int RANGE = 96;

    private Thunderstorm() {
    }

    static void tick(ServerLevel level, List<ServerPlayer> witnesses, double strength) {
        double chance = strength * ServerConfig.INSTANCE.disaster.lightningFrequencyMultiplier.getAsDouble() / INTERVAL;
        if (chance <= 0) {
            return;
        }
        for (ServerPlayer player : Witnesses.onePerRegion(witnesses, 2 * RANGE)) {
            if (level.getRandom().nextDouble() < chance) {
                BlockPos column = Witnesses.randomColumn(player, RANGE, level.getRandom());
                if (level.isPositionEntityTicking(column)) {
                    strike(level, column);
                }
            }
        }
    }

    /** O alvo segue as regras do jogo: para-raios primeiro, depois criaturas ao ar livre. */
    static void strike(ServerLevel level, BlockPos column) {
        BlockPos target = ((ServerLevelInvoker) level).terracore$findLightningTargetAround(column);
        if (!level.isRainingAt(target)) {
            return;
        }
        @Nullable LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt != null) {
            bolt.snapTo(Vec3.atBottomCenterOf(target));
            // Um raio só visual não fere nem põe fogo, mas ainda carrega os para-raios.
            bolt.setVisualOnly(!ServerConfig.INSTANCE.disaster.blockDamageEnabled.getAsBoolean());
            level.addFreshEntity(bolt);
        }
    }
}
