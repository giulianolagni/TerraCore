package com.terracore.health;

import com.terracore.core.ModEffects;
import com.terracore.food.MealEffect;
import com.terracore.shelter.ThermalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/** Cantil de couro: enche em qualquer fonte de água ou em um caldeirão e guarda alguns goles. */
public final class CanteenItem extends Item {
    public static final int CAPACITY = 4;
    public static final float HYDRATION_PER_SIP = 5;

    /** O frescor de cada gole de água gelada: o mais fraco, para o suco e o chá gelados ainda valerem a pena. */
    public static final MealEffect CHILLED_SIP = new MealEffect(ModEffects.INTERNAL_COOLING, 1, 180);

    private static final int BAR_WIDTH = 13;
    private static final int RAW_COLOR = 0x6F9A6A;
    private static final int PURIFIED_COLOR = 0x4FA8F0;
    private static final int CHILLED_COLOR = 0xBDEBFF;

    public CanteenItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        WaterContent content = WaterContent.of(stack);
        if (content.sips() < CAPACITY) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            BlockPos pos = hit.getBlockPos();
            if (hit.getType() == HitResult.Type.BLOCK && level.getFluidState(pos).is(FluidTags.WATER) && level.mayInteract(player, pos)) {
                fill(stack, false);
                level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL);
                level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                player.awardStat(Stats.ITEM_USED.get(this));
                return InteractionResult.SUCCESS;
            }
        }
        return content.sips() > 0 ? super.use(level, player, hand) : InteractionResult.PASS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        WaterContent content = WaterContent.of(stack);
        if (content.sips() > 0) {
            if (entity instanceof ServerPlayer player) {
                Thirst.drink(player, HYDRATION_PER_SIP, content.purified());
                if (content.chilled()) {
                    MealEffect.apply(player, CHILLED_SIP.instance());
                }
                player.awardStat(Stats.ITEM_USED.get(this));
            }
            if (!(entity instanceof Player player && player.hasInfiniteMaterials())) {
                stack.set(HealthContent.WATER_CONTENT.get(), content.afterSip());
            }
        }
        return stack;
    }

    /** Enche no caldeirão. A água sobre o fogo já foi fervida. */
    static InteractionResult fillFromCauldron(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
        if (WaterContent.of(stack).sips() >= CAPACITY) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            @Nullable ThermalBlock below = ThermalBlock.of(level.getBlockState(pos.below()));
            fill(stack, below != null && below.heat() > 0);
            player.awardStat(Stats.USE_CAULDRON);
            player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS);
            level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Completa o cantil, e a água gelada deixa de sê-lo. Misturada com água crua, a água tratada deixa de ser segura. */
    private static void fill(ItemStack stack, boolean purified) {
        WaterContent current = WaterContent.of(stack);
        stack.set(HealthContent.WATER_CONTENT.get(), new WaterContent(CAPACITY, purified && !current.isRaw()));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return WaterContent.of(stack).sips() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.clamp(Math.round((float) BAR_WIDTH * WaterContent.of(stack).sips() / CAPACITY), 0, BAR_WIDTH);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        WaterContent content = WaterContent.of(stack);
        return content.chilled() ? CHILLED_COLOR : content.purified() ? PURIFIED_COLOR : RAW_COLOR;
    }
}
