package com.terracore.atlas;

import com.mojang.logging.LogUtils;
import com.terracore.config.ServerConfig;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Teleporte pelo mapa, para quem está no criativo ou é operador. */
public final class MapTeleport {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MIN_INTERVAL_TICKS = 20;
    private static final RequestLimiter LIMITER = new RequestLimiter(MIN_INTERVAL_TICKS);

    private MapTeleport() {
    }

    /** O cliente usa a mesma regra para ligar o botão, e o servidor sempre a confere. */
    public static boolean isAllowed(Player player) {
        return AtlasModule.isEnabled() && ServerConfig.INSTANCE.atlas.teleportEnabled.getAsBoolean()
                && (player.isCreative() || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    static void request(ServerPlayer player, MapTeleportPayload request) {
        if (LIMITER.allows(player)) {
            teleport(player, request);
        }
    }

    /**
     * Leva o jogador ao ponto pedido, ou ao lugar seguro mais próximo na mesma coluna. Devolve se ele foi.
     *
     * <p>Como o {@code /tp}, carrega o chunk de destino: é um pedido explícito de quem administra o mundo.
     */
    public static boolean teleport(ServerPlayer player, MapTeleportPayload request) {
        @Nullable ServerLevel level = player.level().getServer().getLevel(request.target().dimension());
        BlockPos target = request.target().pos();
        if (!isAllowed(player) || level == null) {
            return false;
        }
        if (!WaypointShare.isInBounds(target) || !level.getWorldBorder().isWithinBounds(target)) {
            player.sendOverlayMessage(Component.translatable("terracore.map.teleport.out_of_bounds"));
            return false;
        }
        Optional<BlockPos> spot = findSpot(level, target, request.exactHeight());
        if (spot.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("terracore.map.teleport.unsafe"));
            return false;
        }
        BlockPos feet = spot.get();
        LOGGER.info("{} teleported to {} in {} using the map", player.getGameProfile().name(), feet.toShortString(), level.dimension().identifier());
        player.stopRiding();
        return player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
    }

    /** Procura a partir da altura pedida, ou da superfície, para cima e para baixo. */
    private static Optional<BlockPos> findSpot(ServerLevel level, BlockPos target, boolean exactHeight) {
        level.getChunk(target);
        int bottom = level.getMinY() + 1;
        // O teto do Nether conta como fora do mundo.
        int top = Math.min(level.getMaxY(), level.getMinY() + level.dimensionType().logicalHeight() - 1) - 1;
        int start = exactHeight ? target.getY() : level.dimensionType().hasCeiling() ? (bottom + top) / 2
                : level.getHeight(Heightmap.Types.MOTION_BLOCKING, target.getX(), target.getZ());
        start = Math.clamp(start, bottom, top);
        for (int distance = 0; distance <= top - bottom; distance++) {
            for (int y : new int[] {start + distance, start - distance}) {
                BlockPos feet = target.atY(y);
                if (y >= bottom && y <= top && isSafe(level, feet)) {
                    return Optional.of(feet);
                }
            }
        }
        return Optional.empty();
    }

    /** Espaço para o corpo, sem lava, e algo que segure embaixo: um bloco ou a água. */
    private static boolean isSafe(Level level, BlockPos feet) {
        BlockPos floorPos = feet.below();
        BlockState floor = level.getBlockState(floorPos);
        return isFree(level, feet) && isFree(level, feet.above())
                && (floor.getFluidState().is(FluidTags.WATER) || !floor.getCollisionShape(level, floorPos).isEmpty());
    }

    private static boolean isFree(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && !state.getFluidState().is(FluidTags.LAVA);
    }
}
