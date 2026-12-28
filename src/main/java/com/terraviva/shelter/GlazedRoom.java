package com.terraviva.shelter;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * Cômodo visto pelo teto, para saber quanto dele deixa a luz do sol entrar.
 *
 * @param cells   células de ar do cômodo; vazio ao ar livre
 * @param glazing parte do teto, de 0 a 1, feita de vidro com o céu logo acima
 */
public record GlazedRoom(LongSet cells, double glazing) {
    /**
     * Varre o cômodo em volta da posição. Não depende de o módulo de abrigo estar ligado.
     *
     * @param glass blocos que deixam a luz passar e vedam o ar
     */
    public static GlazedRoom scan(ServerLevel level, BlockPos pos, int maxVolume, TagKey<Block> glass) {
        LongSet cells = RoomScan.scan(new LevelAirGrid(level), pos.asLong(), maxVolume).cells();
        return new GlazedRoom(cells, glazing(cells, ceiling -> {
            BlockPos above = BlockPos.of(ceiling);
            return level.getBlockState(above).is(glass) && level.canSeeSky(above.above());
        }));
    }

    /** Parte das colunas do cômodo cujo ponto mais alto fica sob um vidro. */
    static double glazing(LongSet cells, LongPredicate isGlass) {
        Long2IntOpenHashMap ceilings = new Long2IntOpenHashMap();
        cells.forEach((long cell) -> ceilings.merge(BlockPos.asLong(BlockPos.getX(cell), 0, BlockPos.getZ(cell)), BlockPos.getY(cell), Math::max));
        if (ceilings.isEmpty()) {
            return 0;
        }
        long glazed = ceilings.long2IntEntrySet().stream()
                .map(entry -> BlockPos.asLong(BlockPos.getX(entry.getLongKey()), entry.getIntValue(), BlockPos.getZ(entry.getLongKey())))
                .filter(top -> isGlass.test(BlockPos.offset(top, Direction.UP)))
                .count();
        return (double) glazed / ceilings.size();
    }
}
