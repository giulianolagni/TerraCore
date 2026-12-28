package com.terracore.shelter;

import com.mojang.serialization.Codec;
import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jspecify.annotations.Nullable;

/**
 * API do módulo de abrigo.
 *
 * <p>O custo é limitado de três formas: cada varredura para em {@code maxRoomVolume} blocos; o servidor faz no máximo
 * {@code maxScansPerTick} por tick; e um cômodo já varrido serve a todos que estão nele até vencer
 * {@code scanIntervalTicks}. Sem orçamento no tick, vale o último resultado.
 */
public final class Shelters {
    /** Blocos que vedam o ar mesmo sem ocupar a face inteira, como vidraças. */
    public static final TagKey<Block> AIRTIGHT = TagKey.create(Registries.BLOCK, TerraCore.id("airtight"));

    /** Isolamento de cada material, de 0 a 1, no data map {@code terracore:block_insulation}. */
    public static final DataMapType<Block, Float> INSULATION = DataMapType.builder(TerraCore.id("block_insulation"), Registries.BLOCK,
            Codec.floatRange(0, 1)).build();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraCore.MOD_ID);

    /** Só em memória: é recalculado assim que o jogador volta. */
    private static final Supplier<AttachmentType<PlayerShelter>> PLAYER_SHELTER = ATTACHMENT_TYPES.register("shelter",
            () -> AttachmentType.builder(() -> PlayerShelter.UNKNOWN).build());

    /** Distância que invalida o último resultado de imediato, como em um teletransporte. */
    private static final int STALE_DISTANCE_SQR = 8 * 8;

    private static final Map<ServerLevel, List<CachedRoom>> ROOMS = new WeakHashMap<>();
    private static int budgetTick = -1;
    private static int scansThisTick;

    private Shelters() {
    }

    public static void register(IEventBus modBus) {
        ShelterContent.register(modBus);
        ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(Shelters::registerDataMaps);
        NeoForge.EVENT_BUS.addListener(Shelters::onServerStopped);
    }

    private static void registerDataMaps(RegisterDataMapTypesEvent event) {
        event.register(ThermalBlock.DATA_MAP);
        event.register(INSULATION);
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        ROOMS.clear();
        budgetTick = -1;
    }

    /** Ambiente do jogador, reaproveitando o último resultado enquanto ele vale. */
    public static ShelterState of(ServerPlayer player) {
        var config = ServerConfig.INSTANCE.shelter;
        if (!config.isEnabled()) {
            return ShelterState.NONE;
        }
        ServerLevel level = player.level();
        BlockPos pos = BlockPos.containing(player.getEyePosition());
        long now = level.getGameTime();
        int interval = config.scanIntervalTicks.getAsInt();
        PlayerShelter last = player.getData(PLAYER_SHELTER);
        boolean sameArea = last.level == level && last.pos.distSqr(pos) < STALE_DISTANCE_SQR;
        if (sameArea && isFresh(last.scannedAt, now, interval)) {
            return last.state;
        }
        @Nullable CachedRoom room = findRoom(level, pos, now, interval);
        if (room == null && !takeBudget(level.getServer().getTickCount(), config.maxScansPerTick.getAsInt())) {
            return sameArea ? last.state : ShelterState.NONE;
        }
        ShelterState state = room != null ? room.state : scanAndCache(level, pos, now, interval);
        player.setData(PLAYER_SHELTER, new PlayerShelter(level, pos, room != null ? room.scannedAt : now, state, last.smokeExposure));
        return state;
    }

    /**
     * Ambiente de um ponto fixo, como o de um instrumento, com o mesmo cache e o mesmo orçamento dos jogadores. É nulo
     * quando não sobra orçamento neste tick.
     */
    public static @Nullable ShelterState at(ServerLevel level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.shelter;
        if (!config.isEnabled()) {
            return ShelterState.NONE;
        }
        long now = level.getGameTime();
        int interval = config.scanIntervalTicks.getAsInt();
        @Nullable CachedRoom room = findRoom(level, pos, now, interval);
        if (room != null) {
            return room.state;
        }
        return takeBudget(level.getServer().getTickCount(), config.maxScansPerTick.getAsInt()) ? scanAndCache(level, pos, now, interval) : null;
    }

    /** Varre o ambiente agora, sem usar o cache nem o orçamento por tick. */
    public static ShelterState scan(ServerLevel level, BlockPos pos) {
        return ServerConfig.INSTANCE.shelter.isEnabled() ? toState(level, pos, scanRoom(level, pos)) : ShelterState.NONE;
    }

    /** Graus somados pelas fontes de calor em volta de um bloco, como uma fogueira ao lado de uma máquina. */
    public static double radiantHeat(ServerLevel level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.shelter;
        return config.isEnabled() ? RadiantHeat.at(level, pos) * config.heatSourceMultiplier.getAsDouble() : 0;
    }

    /** Exposição do jogador à fumaça, de 0 a 1. */
    public static double smokeExposure(ServerPlayer player) {
        return player.getData(PLAYER_SHELTER).smokeExposure;
    }

    /** Avança a exposição à fumaça e devolve o novo valor. */
    public static double updateSmoke(ServerPlayer player, ShelterState state, double seconds) {
        PlayerShelter last = player.getData(PLAYER_SHELTER);
        double smoke = state.smoke() * ServerConfig.INSTANCE.shelter.smokeMultiplier.getAsDouble();
        double exposure = SmokeMath.next(last.smokeExposure, smoke, state.volume(), seconds);
        if (exposure != last.smokeExposure) {
            player.setData(PLAYER_SHELTER, new PlayerShelter(last.level, last.pos, last.scannedAt, last.state, exposure));
        }
        return exposure;
    }

    private static ShelterState scanAndCache(ServerLevel level, BlockPos pos, long now, int interval) {
        RoomScan scan = scanRoom(level, pos);
        ShelterState state = toState(level, pos, scan);
        List<CachedRoom> rooms = ROOMS.computeIfAbsent(level, key -> new ArrayList<>());
        rooms.removeIf(room -> !isFresh(room.scannedAt, now, interval));
        if (scan.enclosed()) {
            rooms.add(new CachedRoom(scan, state, now));
        }
        return state;
    }

    private static RoomScan scanRoom(ServerLevel level, BlockPos pos) {
        return RoomScan.scan(new LevelAirGrid(level), pos.asLong(), ServerConfig.INSTANCE.shelter.maxRoomVolume.getAsInt());
    }

    private static ShelterState toState(ServerLevel level, BlockPos pos, RoomScan scan) {
        var config = ServerConfig.INSTANCE.shelter;
        double heatMultiplier = config.heatSourceMultiplier.getAsDouble();
        if (!scan.enclosed()) {
            return ShelterState.outdoors(RadiantHeat.at(level, pos) * heatMultiplier);
        }
        return new ShelterState(true, scan.shafts() + scan.gaps() > 0,
                Math.clamp(scan.insulation() * config.insulationMultiplier.getAsDouble(), 0, 1),
                scan.heat() * heatMultiplier, scan.smoke(), scan.volume());
    }

    private static @Nullable CachedRoom findRoom(ServerLevel level, BlockPos pos, long now, int interval) {
        for (CachedRoom room : ROOMS.getOrDefault(level, List.of())) {
            if (isFresh(room.scannedAt, now, interval) && room.scan.cells().contains(pos.asLong())) {
                return room;
            }
        }
        return null;
    }

    private static boolean isFresh(long scannedAt, long now, int interval) {
        return now >= scannedAt && now - scannedAt < interval;
    }

    private static boolean takeBudget(int tick, int maxScans) {
        if (tick != budgetTick) {
            budgetTick = tick;
            scansThisTick = 0;
        }
        return scansThisTick++ < maxScans;
    }

    private record CachedRoom(RoomScan scan, ShelterState state, long scannedAt) {
    }

    private record PlayerShelter(@Nullable ServerLevel level, BlockPos pos, long scannedAt, ShelterState state, double smokeExposure) {
        private static final PlayerShelter UNKNOWN = new PlayerShelter(null, BlockPos.ZERO, 0, ShelterState.NONE, 0);
    }
}
