package com.terracore.shelter;

import com.terracore.core.Landmarks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jspecify.annotations.Nullable;

/** Tenda dobrada. Usada no chão, arma a tenda inteira com a porta virada para o jogador. */
public final class TentItem extends BlockItem {
    private final TentBlock tent;

    TentItem(TentBlock tent, Properties properties) {
        super(tent, properties);
        this.tent = tent;
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        if (level.getBlockState(anchor.below()).is(Blocks.SNOW)) {
            // O jogo põe blocos por cima da neve alta; a tenda a afasta e apoia no chão.
            anchor = anchor.below();
        }
        Direction facing = context.getHorizontalDirection().getOpposite();
        @Nullable Player player = context.getPlayer();
        if (!TentBlock.canPitch(level, anchor, facing)) {
            if (player != null && !level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("terracore.tent.no_room"));
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel serverLevel) {
            ItemStack stack = context.getItemInHand();
            this.tent.pitch(serverLevel, anchor, facing, stack.copyWithCount(1));
            if (player != null) {
                Landmarks.tentPitched(serverLevel, anchor, player.getUUID());
            }
            level.gameEvent(GameEvent.BLOCK_PLACE, anchor, GameEvent.Context.of(player, level.getBlockState(anchor)));
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }
}
