package com.terracore.food;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Barril de salga: cada porção de sal cura até oito carnes ou peixes. */
public final class SaltingBarrelBlockEntity extends PreservationBlockEntity {
    public static final int INTERVAL_TICKS = 200;
    /** Alimentos que cada sal cura. */
    public static final int PORTION = 8;

    public SaltingBarrelBlockEntity(BlockPos pos, BlockState state) {
        super(FoodContent.SALTING_BARREL_ENTITY.get(), pos, state);
    }

    @Override
    protected void preserve(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % INTERVAL_TICKS != 0) {
            return;
        }
        long now = SpoilageClock.now(level);
        FoodStorage.Place place = FoodStorage.placeAt(level, pos);
        FoodStorage.refresh(this, place, now);
        int salt = this.findSalt();
        if (salt < 0) {
            return;
        }
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            ItemStack stack = this.getItem(slot);
            if (!canCure(stack)) {
                continue;
            }
            int count = Math.min(PORTION, stack.getCount());
            ItemStack cured = stack.copyWithCount(count);
            cured.set(FoodStacks.PRESERVATION.get(), FoodStacks.preservation(stack).withSalt());
            FoodStacks.setRate(cured, place.rateOf(cured), now);
            if (this.convert(slot, count, cured)) {
                this.getItem(salt).shrink(1);
                level.playSound(null, pos, SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 0.6F, 1.2F);
                return;
            }
        }
    }

    @Override
    public @Nullable Process process(ServerLevel level) {
        if (this.findSalt() < 0) {
            return null;
        }
        int food = this.count(SaltingBarrelBlockEntity::canCure);
        // O barril trabalha em instantes fixos do relógio do jogo, iguais para todos.
        long elapsed = level.getGameTime() % INTERVAL_TICKS;
        return food == 0 ? null : Process.batches(elapsed, INTERVAL_TICKS, food, PORTION);
    }

    private static boolean canCure(ItemStack stack) {
        return stack.is(FoodTags.SALTABLE) && FoodStacks.isPerishable(stack) && !FoodStacks.preservation(stack).salted();
    }

    private int findSalt() {
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            if (this.getItem(slot).is(FoodTags.SALT)) {
                return slot;
            }
        }
        return -1;
    }
}
