package com.terracore.food;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Barril de fermentação: transforma a sobra da colheita em conservas, sidra e hidromel. */
public final class FermentationBarrelBlock extends PreparationBlock {
    FermentationBarrelBlock(BlockBehaviour.Properties properties) {
        super(properties, KitchenContent.FERMENTATION_BARREL_ENTITY);
    }

    /** O gás da fermentação escapa pela tampa. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(WORKING) && random.nextInt(8) == 0) {
            level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0, 0.02, 0);
            level.playLocalSound(pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.3F, 0.5F + random.nextFloat() * 0.2F, false);
        }
    }
}
