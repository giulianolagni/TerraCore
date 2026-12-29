package com.terracore.core;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Áreas aquecidas por máquinas, em cada dimensão. O módulo de engenharia as publica e os demais só as consultam, sem
 * saber o que as produz.
 *
 * <p>Uma zona vence sozinha pouco depois de deixar de ser renovada: assim o calor não sobrevive a um chunk
 * descarregado. Só existe no servidor.
 */
public final class HeatZones {
    /** Tempo, em ticks, que uma zona vale sem ser renovada. */
    public static final int LIFETIME_TICKS = 40;

    /** Força a partir da qual a água não congela. */
    public static final double THAWING_STRENGTH = 0.5;

    private static final Map<Level, ZoneIndex> LEVELS = new WeakHashMap<>();

    private HeatZones() {
    }

    /**
     * Cria ou renova a zona em volta de uma fonte.
     *
     * @param strength fração do aquecimento necessário que está sendo entregue, de 0 a 1
     * @param target   temperatura mantida com força total, em graus Celsius
     */
    public static void publish(ServerLevel level, BlockPos source, int radius, double strength, double target) {
        LEVELS.computeIfAbsent(level, key -> new ZoneIndex())
                .put(source.asLong(), new ZoneIndex.Zone(source.immutable(), radius, strength, target, level.getGameTime() + LIFETIME_TICKS));
    }

    public static void remove(Level level, BlockPos source) {
        ZoneIndex zones = LEVELS.get(level);
        if (zones != null) {
            zones.remove(source.asLong());
        }
    }

    /** Temperatura do ar com o calor das zonas que cobrem a posição. Elas nunca esfriam nem passam da temperatura alvo. */
    public static double warm(Level level, BlockPos pos, double celsius) {
        ZoneIndex zones = LEVELS.get(level);
        return zones == null ? celsius : zones.warm(pos, celsius, level.getGameTime());
    }

    /** Se o calor na posição basta para impedir gelo e neve. */
    public static boolean preventsFreezing(Level level, BlockPos pos) {
        ZoneIndex zones = LEVELS.get(level);
        return zones != null && zones.preventsFreezing(pos, level.getGameTime());
    }

    /** Zonas que aquecem a posição com força bastante para degelar. */
    public static List<Area> warmingAreas(Level level, BlockPos pos) {
        ZoneIndex zones = LEVELS.get(level);
        return zones == null ? List.of() : zones.warmingAreas(pos, level.getGameTime());
    }

    /** Esquece tudo quando o servidor para. */
    public static void clear() {
        LEVELS.clear();
    }

    /** Esfera aquecida em volta de uma fonte. */
    public record Area(BlockPos center, int radius) {
    }
}
