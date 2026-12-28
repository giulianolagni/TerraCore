package com.terracore.shelter;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * Resultado de uma busca em largura pelo ar em volta de um ponto.
 *
 * <p>Uma célula que vê o céu é uma <em>abertura</em>: ela é registrada, mas a busca não continua a partir dela. Assim o
 * ar do cômodo não escapa pela chaminé e a casa inteira não vira "ao ar livre". As aberturas são contadas por coluna.
 *
 * <ul>
 *   <li><b>Saída superior:</b> um poço vertical, como a chaminé ou um furo no teto.</li>
 *   <li><b>Vão:</b> as demais, como a porta aberta ou a janela sem vidro.</li>
 * </ul>
 *
 * <p>Um cômodo precisa de alguma célula coberta: um poço ou uma vala a céu aberto só tem aberturas e não abriga.
 *
 * @param enclosed   se o ponto está em um cômodo
 * @param cells      células de ar do cômodo; vazio ao ar livre
 * @param shafts     colunas de saída superior
 * @param gaps       colunas de vão
 * @param insulation isolamento médio das paredes, de 0 a 1, já descontadas as aberturas
 * @param heat       calor das fontes do cômodo, já diluído pelo volume e pelas aberturas
 * @param smoke      fumaça que não tem por onde sair
 */
record RoomScan(boolean enclosed, LongSet cells, int shafts, int gaps, double insulation, double heat, double smoke) {
    static final RoomScan OUTDOORS = new RoomScan(false, LongSets.EMPTY_SET, 0, 0, 0, 0, 0);

    /** Uma chaminé larga ainda conta como cômodo. Acima disso, falta um pedaço do telhado. */
    static final int MAX_SHAFTS = 4;
    /** Largura de uma porta dupla. */
    static final int MAX_GAPS = 2;
    /** Volume que uma fonte de calor aquece por inteiro. */
    static final int HEATED_VOLUME = 96;
    /** Altura, acima do fogo, a partir da qual uma abertura qualquer também puxa a fumaça. */
    private static final int DRAFT_HEIGHT = 2;
    /** Parte da fumaça que fica quando só há uma abertura baixa, como a porta. */
    private static final double SMOKE_LEFT_BY_GAP = 0.3;

    private static final double GAP_INSULATION_LOSS = 0.2;
    private static final double SHAFT_INSULATION_LOSS = 0.05;
    private static final Direction[] DIRECTIONS = Direction.values();

    int volume() {
        return this.cells.size();
    }

    static RoomScan scan(AirGrid grid, long start, int maxVolume) {
        if (!grid.isLoaded(start)) {
            return OUTDOORS;
        }
        LongOpenHashSet cells = new LongOpenHashSet();
        LongOpenHashSet walls = new LongOpenHashSet();
        LongOpenHashSet visitedSources = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        Openings openings = new Openings();
        List<Source> sources = new ArrayList<>();
        double insulationSum = 0;
        boolean covered = !grid.seesSky(start);

        cells.add(start);
        queue.enqueue(start);
        collectSource(grid, start, visitedSources, sources);
        if (!covered) {
            openings.add(start);
        }
        while (!queue.isEmpty()) {
            long cell = queue.dequeueLong();
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(cell, direction);
                if (cells.contains(next)) {
                    continue;
                }
                if (!grid.isLoaded(next)) {
                    return OUTDOORS;
                }
                collectSource(grid, next, visitedSources, sources);
                if (!grid.flows(cell, direction)) {
                    if (walls.add(next)) {
                        insulationSum += grid.insulation(cell, direction);
                    }
                    continue;
                }
                cells.add(next);
                if (cells.size() > maxVolume) {
                    return OUTDOORS;
                }
                if (!grid.seesSky(next)) {
                    covered = true;
                    queue.enqueue(next);
                } else if (openings.add(next) > MAX_SHAFTS + MAX_GAPS) {
                    return OUTDOORS;
                }
            }
        }

        int shafts = openings.countShafts(grid);
        int gaps = openings.size() - shafts;
        if (!covered || shafts > MAX_SHAFTS || gaps > MAX_GAPS) {
            return OUTDOORS;
        }
        double tightness = 1 - gaps * GAP_INSULATION_LOSS - shafts * SHAFT_INSULATION_LOSS;
        double insulation = walls.isEmpty() ? 0 : insulationSum / walls.size() * tightness;
        double spread = Math.sqrt(Math.min(1, (double) HEATED_VOLUME / cells.size())) * tightness;
        double heat = Math.clamp(sources.stream().mapToDouble(source -> source.block.heat()).sum(), -RadiantHeat.MAX_COOLING, RadiantHeat.MAX_WARMING) * spread;
        double smoke = sources.stream().mapToDouble(source -> source.block.smoke() * openings.smokeLeft(shafts, source.y)).sum();
        return new RoomScan(true, cells, shafts, gaps, insulation, heat, smoke);
    }

    /** Fontes que são blocos inteiros, como a fornalha, ficam na parede; as demais, dentro do cômodo. */
    private static void collectSource(AirGrid grid, long pos, LongOpenHashSet visited, List<Source> sources) {
        if (visited.add(pos)) {
            @Nullable ThermalBlock block = grid.thermalBlock(pos);
            if (block != null) {
                sources.add(new Source(block, BlockPos.getY(pos)));
            }
        }
    }

    private record Source(ThermalBlock block, int y) {
    }

    /** Aberturas agrupadas por coluna, com a altura da mais alta em cada uma. */
    private static final class Openings {
        private final Long2IntOpenHashMap topByColumn = new Long2IntOpenHashMap();

        /** Registra a abertura e devolve quantas colunas já existem. */
        int add(long pos) {
            this.topByColumn.merge(BlockPos.asLong(BlockPos.getX(pos), 0, BlockPos.getZ(pos)), BlockPos.getY(pos), Math::max);
            return this.topByColumn.size();
        }

        int size() {
            return this.topByColumn.size();
        }

        int countShafts(AirGrid grid) {
            int shafts = 0;
            for (Long2IntMap.Entry entry : this.topByColumn.long2IntEntrySet()) {
                if (isShaft(grid, BlockPos.asLong(BlockPos.getX(entry.getLongKey()), entry.getIntValue(), BlockPos.getZ(entry.getLongKey())))) {
                    shafts++;
                }
            }
            return shafts;
        }

        /** Dentro de um poço, no máximo dois lados também dão para o céu. Do lado de fora de uma porta, são três. */
        private static boolean isShaft(AirGrid grid, long pos) {
            int openSides = 0;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                long side = BlockPos.offset(pos, direction);
                if (grid.isLoaded(side) && grid.flows(pos, direction) && grid.seesSky(side)) {
                    openSides++;
                }
            }
            return openSides <= 2;
        }

        double smokeLeft(int shafts, int fireY) {
            if (this.topByColumn.isEmpty()) {
                return 1;
            }
            boolean drafts = shafts > 0 || this.topByColumn.values().intStream().anyMatch(y -> y >= fireY + DRAFT_HEIGHT);
            return drafts ? 0 : SMOKE_LEFT_BY_GAP;
        }
    }
}
