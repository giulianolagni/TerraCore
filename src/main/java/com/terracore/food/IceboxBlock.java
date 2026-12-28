package com.terracore.food;

import com.terracore.core.CryogenicCore;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Caixa de gelo. Um núcleo criogênico instalado nela dispensa o gelo. */
public final class IceboxBlock extends PreservationBlock {
    /** Se há gelo mantendo o frio. */
    public static final BooleanProperty COLD = BooleanProperty.create("cold");
    /** Se tem o núcleo criogênico instalado. */
    public static final BooleanProperty CRYOGENIC = BooleanProperty.create("cryogenic");

    IceboxBlock(BlockBehaviour.Properties properties) {
        super(properties, FoodContent.ICEBOX_ENTITY);
        this.registerDefaultState(this.stateDefinition.any().setValue(COLD, false).setValue(CRYOGENIC, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COLD, CRYOGENIC);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hitResult) {
        if (!stack.is(CryogenicCore.ITEM) || state.getValue(CRYOGENIC)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.setValue(CRYOGENIC, true));
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 0.8F, 1.4F);
            stack.consume(1, player);
            player.sendOverlayMessage(Component.translatable("terracore.icebox.core_installed"));
        }
        return InteractionResult.SUCCESS;
    }

    /** Agachado e de mãos vazias, o jogador retira o núcleo. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!state.getValue(CRYOGENIC) || !player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
            return super.useWithoutItem(state, level, pos, player, hitResult);
        }
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.setValue(CRYOGENIC, false));
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 0.8F, 0.9F);
            player.getInventory().placeItemBackInInventory(new ItemStack(CryogenicCore.ITEM.get()), Prediction.SERVER_ONLY);
            player.sendOverlayMessage(Component.translatable("terracore.icebox.core_removed"));
        }
        return InteractionResult.SUCCESS;
    }
}
