package com.terraviva.agriculture;

import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/** API do solo vivo: fertilidade da terra arada, consumo pela colheita e recuperação. Posições são as da terra. */
public final class Soils {
    /** Fertilidade que cada colheita consome, no data map {@code terraviva:soil_demand}. */
    public static final DataMapType<Block, Float> DEMAND = DataMapType.builder(TerraViva.id("soil_demand"), Registries.BLOCK,
            ExtraCodecs.NON_NEGATIVE_FLOAT).build();
    /** Consumo das plantas fora do data map. */
    static final float DEFAULT_DEMAND = 5;

    private Soils() {
    }

    public static boolean isFarmland(BlockState state) {
        return state.getBlock() instanceof FarmlandBlock;
    }

    /** Estado da terra neste instante. */
    public static SoilPlot get(ServerLevel level, BlockPos soil) {
        return ChunkSoil.of(level.getChunkAt(soil)).plots().getOrDefault(soil, SoilPlot.NATURAL).at(level.getGameTime(), recovery());
    }

    /** Fertilidade da terra, de 0 a 100. */
    public static float fertility(ServerLevel level, BlockPos soil) {
        return get(level, soil).fertility();
    }

    /** Encerra o descanso: há uma planta sobre a terra. */
    static void onPlanted(ServerLevel level, BlockPos soil) {
        update(level, soil, SoilPlot::planted);
    }

    /** Começa o descanso: a planta saiu sem render colheita. */
    static void onCleared(ServerLevel level, BlockPos soil) {
        update(level, soil, plot -> plot.restingFrom(level.getGameTime()));
    }

    /**
     * Desconta a colheita.
     *
     * @param vacated se a terra ficou livre; os caules de melancia e abóbora continuam plantados
     */
    static void onHarvested(ServerLevel level, BlockPos soil, BlockState crop, boolean vacated) {
        @Nullable Float demand = crop.typeHolder().getData(DEMAND);
        double cost = (demand == null ? DEFAULT_DEMAND : demand) * ServerConfig.INSTANCE.agriculture.soilDepletionMultiplier.getAsDouble();
        update(level, soil, plot -> {
            SoilPlot harvested = plot.planted().harvested(crop.typeHolder().unwrapKey().orElseThrow(), cost, recovery());
            return vacated ? harvested.restingFrom(level.getGameTime()) : harvested;
        });
    }

    /** Aduba a terra. Devolve falso se ela já está no máximo. */
    static boolean enrich(ServerLevel level, BlockPos soil, float points) {
        if (fertility(level, soil) >= FarmingMath.MAX_FERTILITY) {
            return false;
        }
        update(level, soil, plot -> plot.enriched(points));
        return true;
    }

    private static void update(ServerLevel level, BlockPos soil, UnaryOperator<SoilPlot> change) {
        var chunk = level.getChunkAt(soil);
        SoilPlot stored = ChunkSoil.of(chunk).plots().getOrDefault(soil, SoilPlot.NATURAL);
        SoilPlot current = stored.at(level.getGameTime(), recovery());
        SoilPlot updated = change.apply(current);
        // Uma terra que segue descansando não precisa ser regravada: o tempo já conta sozinho.
        if (!updated.equals(current)) {
            ChunkSoil.put(chunk, soil, updated, level.getGameTime(), recovery());
        }
    }

    private static double recovery() {
        return ServerConfig.INSTANCE.agriculture.soilRecoveryMultiplier.getAsDouble();
    }
}
