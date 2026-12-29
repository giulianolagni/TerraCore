package com.terracore.core;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.jspecify.annotations.Nullable;

/** Zonas de uma dimensão, indexadas pelas colunas de chunk que tocam: a consulta olha só as do chunk da posição. */
final class ZoneIndex {
    private final Long2ObjectMap<Zone> bySource = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<List<Zone>> byChunk = new Long2ObjectOpenHashMap<>();

    /** Uma esfera aquecida. Vale até o instante {@code expiresAt}, inclusive. */
    record Zone(BlockPos center, int radius, double strength, double target, long expiresAt) {
        boolean covers(BlockPos pos, long now) {
            return now <= this.expiresAt && this.center.distSqr(pos) <= (double) this.radius * this.radius;
        }

        boolean thaws(BlockPos pos, long now) {
            return this.strength >= HeatZones.THAWING_STRENGTH && this.covers(pos, now);
        }
    }

    void put(long source, Zone zone) {
        this.remove(source);
        this.bySource.put(source, zone);
        forEachChunk(zone, chunk -> this.byChunk.computeIfAbsent(chunk, key -> new ArrayList<>()).add(zone));
    }

    void remove(long source) {
        @Nullable Zone old = this.bySource.remove(source);
        if (old != null) {
            forEachChunk(old, chunk -> {
                List<Zone> zones = this.byChunk.get(chunk);
                zones.remove(old);
                if (zones.isEmpty()) {
                    this.byChunk.remove(chunk);
                }
            });
        }
    }

    double warm(BlockPos pos, double celsius, long now) {
        double warmest = celsius;
        for (Zone zone : this.at(pos)) {
            if (zone.target > celsius && zone.covers(pos, now)) {
                warmest = Math.max(warmest, celsius + (zone.target - celsius) * zone.strength);
            }
        }
        return warmest;
    }

    boolean preventsFreezing(BlockPos pos, long now) {
        return this.at(pos).stream().anyMatch(zone -> zone.thaws(pos, now));
    }

    List<HeatZones.Area> warmingAreas(BlockPos pos, long now) {
        return this.at(pos).stream().filter(zone -> zone.thaws(pos, now)).map(zone -> new HeatZones.Area(zone.center, zone.radius)).toList();
    }

    private List<Zone> at(BlockPos pos) {
        List<Zone> zones = this.byChunk.get(chunkKey(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())));
        return zones == null ? List.of() : zones;
    }

    private static void forEachChunk(Zone zone, LongConsumer action) {
        int minX = SectionPos.blockToSectionCoord(zone.center.getX() - zone.radius);
        int maxX = SectionPos.blockToSectionCoord(zone.center.getX() + zone.radius);
        int minZ = SectionPos.blockToSectionCoord(zone.center.getZ() - zone.radius);
        int maxZ = SectionPos.blockToSectionCoord(zone.center.getZ() + zone.radius);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                action.accept(chunkKey(x, z));
            }
        }
    }

    private static long chunkKey(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
