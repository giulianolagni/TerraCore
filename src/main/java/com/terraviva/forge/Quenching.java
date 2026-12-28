package com.terraviva.forge;

import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.event.RegisterCauldronInteractionEvent;

/** Têmpera: a peça em brasa é resfriada em um caldeirão de água ou de óleo, gastando um nível do líquido. */
final class Quenching {
    static final Identifier OIL = TerraViva.id("oil");
    static final CauldronInteraction.Dispatcher OIL_INTERACTIONS = new CauldronInteraction.Dispatcher();

    private Quenching() {
    }

    static void registerDispatcher(RegisterCauldronInteractionEvent.Dispatcher event) {
        event.register(OIL, OIL_INTERACTIONS);
    }

    static void registerInteractions(RegisterCauldronInteractionEvent.Interaction event) {
        event.register(Identifier.withDefaultNamespace("water"), ForgeContent.TEMPERABLE,
                (state, level, pos, player, hand, stack) -> quench(state, level, pos, player, stack, Tempering.WATER));
        event.register(OIL, ForgeContent.TEMPERABLE,
                (state, level, pos, player, hand, stack) -> quench(state, level, pos, player, stack, Tempering.OIL));
        event.register(Identifier.withDefaultNamespace("empty"), ForgeContent.QUENCHING_OIL.get(), Quenching::pourOil);
        event.register(OIL, ForgeContent.QUENCHING_OIL.get(), Quenching::pourOil);
        event.register(OIL, Items.GLASS_BOTTLE, Quenching::takeOil);
    }

    private static InteractionResult quench(BlockState state, Level level, BlockPos pos, Player player, ItemStack stack, Tempering tempering) {
        if (!ServerConfig.INSTANCE.forge.isEnabled() || MetalHeat.celsius(stack, level.getGameTime()) < ForgeMath.COLD_CELSIUS) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel serverLevel) {
            boolean ready = MetalHeat.celsius(stack, level.getGameTime()) >= ForgeMath.QUENCH_CELSIUS;
            MetalHeat.clear(stack);
            if (ready) {
                stack.set(ForgeContent.TEMPERING.get(), tempering);
            }
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            player.awardStat(Stats.USE_CAULDRON);
            serverLevel.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, tempering == Tempering.OIL ? 0.7F : 1.2F);
            serverLevel.sendParticles(tempering == Tempering.OIL ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CLOUD,
                    pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 15, 0.2, 0.1, 0.2, 0.03);
            player.sendOverlayMessage(ready
                    ? Component.translatable("terraviva.tempering.done", tempering.getTranslatedName()).withStyle(ChatFormatting.GREEN)
                    : Component.translatable("terraviva.tempering.too_cold", Math.round(ForgeMath.QUENCH_CELSIUS)).withStyle(ChatFormatting.RED));
        }
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult pourOil(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
        boolean hasOil = state.is(ForgeContent.OIL_CAULDRON);
        if (hasOil && state.getValue(LayeredCauldronBlock.LEVEL) == LayeredCauldronBlock.MAX_FILL_LEVEL) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, hasOil ? state.cycle(LayeredCauldronBlock.LEVEL) : ForgeContent.OIL_CAULDRON.get().defaultBlockState());
            exchange(level, pos, player, hand, stack, new ItemStack(Items.GLASS_BOTTLE), SoundEvents.BOTTLE_EMPTY);
            level.gameEvent(null, GameEvent.FLUID_PLACE, pos);
        }
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult takeOil(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
        if (!level.isClientSide()) {
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            exchange(level, pos, player, hand, stack, new ItemStack(ForgeContent.QUENCHING_OIL.get()), SoundEvents.BOTTLE_FILL);
            level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
        }
        return InteractionResult.SUCCESS;
    }

    private static void exchange(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack used, ItemStack result, SoundEvent sound) {
        player.awardStat(Stats.USE_CAULDRON);
        player.awardStat(Stats.ITEM_USED.get(used.getItem()));
        player.setItemInHand(hand, ItemUtils.createFilledResult(used, player, result));
        level.playSound(null, pos, sound, SoundSource.BLOCKS);
    }
}
