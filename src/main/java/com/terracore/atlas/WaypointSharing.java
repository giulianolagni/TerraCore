package com.terracore.atlas;

import com.terracore.config.ServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;

/** Mostra no chat de todos o marcador de um jogador, com um botão que o guarda no atlas de quem clica. */
public final class WaypointSharing {
    private static final int MIN_INTERVAL_TICKS = 40;
    private static final RequestLimiter LIMITER = new RequestLimiter(MIN_INTERVAL_TICKS);

    private WaypointSharing() {
    }

    /** Se o servidor permite. O cliente usa a mesma regra para mostrar o botão. */
    public static boolean isAllowed() {
        return AtlasModule.isEnabled() && ServerConfig.INSTANCE.atlas.waypointSharingEnabled.getAsBoolean();
    }

    static void share(ServerPlayer player, WaypointShare share) {
        if (isAllowed() && LIMITER.allows(player)) {
            player.level().getServer().getPlayerList().broadcastSystemMessage(message(player.getDisplayName(), share), false);
        }
    }

    /** Só textos traduzíveis: cada jogador lê a mensagem no próprio idioma. */
    public static Component message(Component sender, WaypointShare share) {
        BlockPos pos = share.location().pos();
        Component save = Component.translatable("terracore.waypoint.share.save").withStyle(style -> style.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent.RunCommand("/" + WaypointShare.COMMAND + " " + share.token()))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("terracore.waypoint.share.save.hint"))));
        return Component.translatable("terracore.waypoint.share.message", sender,
                share.toWaypoint().displayName().copy().withColor(share.color()), pos.getX(), pos.getY(), pos.getZ(),
                AtlasDimensions.name(share.location().dimension()), save);
    }
}
