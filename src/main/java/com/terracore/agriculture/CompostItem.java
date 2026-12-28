package com.terracore.agriculture;

import com.terracore.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Composto orgânico: usado na terra arada, ou na planta sobre ela, devolve fertilidade. */
public final class CompostItem extends Item {
    public static final float FERTILITY = 25;

    CompostItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        @Nullable BlockPos soil = SoilReport.findSoil(level, context.getClickedPos());
        if (soil == null || !ServerConfig.INSTANCE.agriculture.isEnabled()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            @Nullable Player player = context.getPlayer();
            if (!Soils.enrich(serverLevel, soil, FERTILITY)) {
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("terracore.soil.full"));
                }
                return InteractionResult.FAIL;
            }
            context.getItemInHand().consume(1, player);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, soil.getX() + 0.5, soil.getY() + 1.1, soil.getZ() + 0.5, 10, 0.3, 0.1, 0.3, 0);
            serverLevel.playSound(null, soil, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1, 0.8F);
            if (player != null) {
                player.sendOverlayMessage(SoilReport.describe(serverLevel, soil));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
