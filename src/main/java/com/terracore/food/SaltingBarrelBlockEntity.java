package com.terracore.food;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Barril de salga: cada porção de sal cura até oito carnes ou peixes. */
public final class SaltingBarrelBlockEntity extends PreservationBlockEntity {
    private static final int INTERVAL_TICKS = 200;
    private static final int PORTION = 8;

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
            if (!stack.is(FoodTags.SALTABLE) || !FoodStacks.isPerishable(stack) || FoodStacks.preservation(stack).salted()) {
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

    private int findSalt() {
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            if (this.getItem(slot).is(FoodTags.SALT)) {
                return slot;
            }
        }
        return -1;
    }
}
