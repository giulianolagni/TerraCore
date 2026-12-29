package com.terracore.food;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import org.jspecify.annotations.Nullable;

/** Defumador aprimorado: assa os crus e defuma os alimentos aos poucos, queimando lenha ou carvão. */
public final class ImprovedSmokerBlockEntity extends PreservationBlockEntity {
    public static final int INTERVAL_TICKS = 100;
    /** Alimentos defumados a cada intervalo. */
    public static final int PORTION = 2;

    private int burnTime;
    private int progress;

    public ImprovedSmokerBlockEntity(BlockPos pos, BlockState state) {
        super(FoodContent.IMPROVED_SMOKER_ENTITY.get(), pos, state);
    }

    @Override
    protected void preserve(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.burnTime > 0) {
            this.burnTime--;
            this.setChanged();
        }
        // Apagado, só procura trabalho uma vez por segundo.
        if (this.burnTime == 0 && level.getGameTime() % 20 == 0 && this.findWork() >= 0) {
            this.burnTime = this.takeFuel(level);
        }
        boolean burning = this.burnTime > 0;
        if (state.getValue(ImprovedSmokerBlock.LIT) != burning) {
            level.setBlockAndUpdate(pos, state.setValue(ImprovedSmokerBlock.LIT, burning));
        }
        if (!burning) {
            this.progress = 0;
        } else if (++this.progress >= INTERVAL_TICKS) {
            this.progress = 0;
            this.smokePortion(level, pos);
        }
    }

    @Override
    public @Nullable Process process(ServerLevel level) {
        int food = this.count(ImprovedSmokerBlockEntity::canSmoke);
        return this.burnTime == 0 || food == 0 ? null : Process.batches(this.progress, INTERVAL_TICKS, food, PORTION);
    }

    private static boolean canSmoke(ItemStack stack) {
        return stack.is(FoodTags.SMOKABLE) && FoodStacks.isPerishable(stack) && !FoodStacks.preservation(stack).smoked();
    }

    private int findWork() {
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            if (canSmoke(this.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    /** Consome um combustível e devolve por quantos ticks ele queima. */
    private int takeFuel(ServerLevel level) {
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            ItemStack stack = this.getItem(slot);
            if (stack.is(FoodTags.SMOKING_FUEL)) {
                int ticks = ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, this.getLootContext(level, stack), 0);
                if (ticks > 0) {
                    stack.shrink(1);
                    this.setChanged();
                    return ticks;
                }
            }
        }
        return 0;
    }

    private void smokePortion(ServerLevel level, BlockPos pos) {
        long now = SpoilageClock.now(level);
        FoodStorage.Place place = FoodStorage.placeAt(level, pos);
        FoodStorage.refresh(this, place, now);
        int slot = this.findWork();
        if (slot < 0) {
            return;
        }
        ItemStack stack = this.getItem(slot);
        int count = Math.min(PORTION, stack.getCount());
        ItemStack smoked = cook(level, stack);
        smoked.setCount(count);
        smoked.set(FoodStacks.PRESERVATION.get(), FoodStacks.preservation(stack).withSmoke());
        if (FoodStacks.isPerishable(smoked)) {
            FoodStacks.setRate(smoked, place.rateOf(smoked), now);
        }
        this.convert(slot, count, smoked);
    }

    /** O alimento assado, ou o próprio alimento se ele já não for cru. */
    public static ItemStack cook(ServerLevel level, ItemStack stack) {
        SingleRecipeInput input = new SingleRecipeInput(stack);
        return level.recipeAccess().getRecipeFor(RecipeType.SMOKING, input, level)
                .map(recipe -> recipe.value().assemble(input))
                .filter(result -> !result.isEmpty())
                .orElseGet(stack::copy);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.burnTime = input.getIntOr("burn_time", 0);
        this.progress = input.getIntOr("progress", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("burn_time", this.burnTime);
        output.putInt("progress", this.progress);
    }
}
