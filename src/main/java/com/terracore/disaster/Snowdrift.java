package com.terracore.disaster;

import com.terracore.config.ServerConfig;
import com.terracore.season.SeasonDate;
import com.terracore.season.SeasonPhase;
import com.terracore.season.SeasonState;
import com.terracore.season.SurfaceUpdater;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/** Neve que a nevasca acumula em volta dos jogadores, com as mesmas regras da superfície no auge do inverno. */
final class Snowdrift {
    private static final int RANGE = 64;
    /** Colunas sorteadas por jogador a cada tick. Com elas, a neve ganha uma camada a cada mil ticks, mais ou menos. */
    private static final int COLUMNS_PER_PLAYER = 48;
    private static final int MAX_COLUMNS = 512;

    /** A nevasca traz o próprio frio, então acumula neve mesmo se um comando a iniciar fora do inverno. */
    private static final SeasonState DEEP_WINTER = SeasonState.of(new SeasonDate(0, 24).withPhase(SeasonPhase.MID_WINTER, 0), 1);

    private Snowdrift() {
    }

    static void tick(ServerLevel level, List<ServerPlayer> witnesses, double strength) {
        var config = ServerConfig.INSTANCE.disaster;
        // Com as estações desligadas nada derreteria esta neve depois.
        if (witnesses.isEmpty() || !config.blockDamageEnabled.getAsBoolean() || !ServerConfig.INSTANCE.season.isEnabled() || !level.isRaining()) {
            return;
        }
        double wanted = COLUMNS_PER_PLAYER * strength * config.blizzardSnowMultiplier.getAsDouble();
        int columns = (int) Math.min(wanted, (double) MAX_COLUMNS / witnesses.size());
        SurfaceUpdater updater = updater(level);
        RandomSource random = level.getRandom();
        for (ServerPlayer player : witnesses) {
            for (int i = 0; i < columns; i++) {
                BlockPos column = Witnesses.randomColumn(player, RANGE, random);
                @Nullable LevelChunk chunk = level.getChunkSource().getChunkNow(
                        SectionPos.blockToSectionCoord(column.getX()), SectionPos.blockToSectionCoord(column.getZ()));
                if (chunk != null) {
                    updater.update(chunk, column.getX(), column.getZ());
                }
            }
        }
    }

    static SurfaceUpdater updater(ServerLevel level) {
        return new SurfaceUpdater(level, DEEP_WINTER, true, ServerConfig.INSTANCE.disaster.maxBlizzardSnowLayers.getAsInt(), level.getRandom());
    }
}
