package com.terracore.agriculture;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.shelter.GlazedRoom;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Estufas: cômodos fechados com pelo menos metade do teto de vidro sob o céu. Dentro delas é sempre época de plantio e
 * não há geada.
 *
 * <p>Uma porta aberta é tolerada, como nos abrigos; um buraco grande no teto ou nas paredes não.
 */
public final class Greenhouses {
    /** Blocos que contam como teto de estufa. Precisam deixar passar a luz do sol por inteiro. */
    public static final TagKey<Block> GLAZING = TagKey.create(Registries.BLOCK, TerraCore.id("greenhouse_glazing"));

    private static final double MIN_GLAZING = 0.5;
    /** Tempo em que uma varredura vale. Ao quebrar o teto, as plantas sentem em até dez segundos. */
    private static final int CACHE_TICKS = 200;

    private static final Map<ServerLevel, Cache> CACHES = new WeakHashMap<>();

    private Greenhouses() {
    }

    static void clear() {
        CACHES.clear();
    }

    /** Se a posição fica em uma estufa, reaproveitando varreduras recentes. */
    public static boolean covers(ServerLevel level, BlockPos pos) {
        return mayCover(level, pos) && CACHES.computeIfAbsent(level, key -> new Cache()).covers(level, pos);
    }

    /** Se a posição fica em uma estufa agora, sem usar o cache. */
    public static boolean scan(ServerLevel level, BlockPos pos) {
        return mayCover(level, pos) && isGreenhouse(scanRoom(level, pos));
    }

    /** Descarta sem varrer o que está a céu aberto ou onde a luz do sol não chega: quase todos os casos. */
    private static boolean mayCover(ServerLevel level, BlockPos pos) {
        return ServerConfig.INSTANCE.agriculture.isEnabled()
                && ServerConfig.INSTANCE.agriculture.greenhousesEnabled.getAsBoolean()
                && level.getBrightness(LightLayer.SKY, pos) > 0
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY();
    }

    private static GlazedRoom scanRoom(ServerLevel level, BlockPos pos) {
        return GlazedRoom.scan(level, pos, ServerConfig.INSTANCE.agriculture.maxGreenhouseVolume.getAsInt(), GLAZING);
    }

    private static boolean isGreenhouse(GlazedRoom room) {
        return room.glazing() >= MIN_GLAZING;
    }

    /** Varreduras recentes de uma dimensão: cômodos, com ou sem vidro, e posições sem cômodo nenhum. */
    private static final class Cache {
        private final List<Scanned> rooms = new ArrayList<>();
        private final Long2LongOpenHashMap outdoors = new Long2LongOpenHashMap();

        boolean covers(ServerLevel level, BlockPos pos) {
            long now = level.getGameTime();
            long key = pos.asLong();
            for (Scanned room : this.rooms) {
                if (isFresh(room.at, now) && room.room.cells().contains(key)) {
                    return isGreenhouse(room.room);
                }
            }
            if (this.outdoors.containsKey(key) && isFresh(this.outdoors.get(key), now)) {
                return false;
            }
            this.rooms.removeIf(room -> !isFresh(room.at, now));
            this.outdoors.values().removeIf((long at) -> !isFresh(at, now));
            GlazedRoom scanned = scanRoom(level, pos);
            if (scanned.cells().isEmpty()) {
                this.outdoors.put(key, now);
            } else {
                this.rooms.add(new Scanned(scanned, now));
            }
            return isGreenhouse(scanned);
        }

        private static boolean isFresh(long at, long now) {
            return now >= at && now - at < CACHE_TICKS;
        }
    }

    private record Scanned(GlazedRoom room, long at) {
    }
}
