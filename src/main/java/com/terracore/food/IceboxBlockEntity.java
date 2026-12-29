package com.terracore.food;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/**
 * Caixa de gelo: enquanto há gelo, os alimentos não envelhecem. O gelo só derrete quando há o que conservar, e nunca com o
 * núcleo criogênico instalado, que mantém o frio sozinho.
 */
public final class IceboxBlockEntity extends PreservationBlockEntity {
    /** Dias de frio que cada item oferece, no data map {@code terracore:coolant}. */
    public static final DataMapType<Item, Float> COOLANT = DataMapType.builder(TerraCore.id("coolant"), Registries.ITEM,
            ExtraCodecs.POSITIVE_FLOAT).synced(ExtraCodecs.POSITIVE_FLOAT, true).build();

    private static final int INTERVAL_TICKS = 20;
    private static final int TICKS_PER_DAY = 24000;
    private static final long UNKNOWN = -1;

    private long reserve;
    private long lastUpdate = UNKNOWN;

    public IceboxBlockEntity(BlockPos pos, BlockState state) {
        super(FoodContent.ICEBOX_ENTITY.get(), pos, state);
    }

    @Override
    protected void preserve(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getGameTime() % INTERVAL_TICKS != 0) {
            return;
        }
        long now = SpoilageClock.now(level);
        long elapsed = this.lastUpdate == UNKNOWN ? 0 : Math.max(0, now - this.lastUpdate);
        this.lastUpdate = now;

        IntList iceSlots = new IntArrayList();
        LongList iceTicks = new LongArrayList();
        boolean hasFood = false;
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            ItemStack stack = this.getItem(slot);
            long ticks = coolingTicks(stack);
            for (int i = 0; ticks > 0 && i < stack.getCount(); i++) {
                iceSlots.add(slot);
                iceTicks.add(ticks);
            }
            hasFood |= FoodStacks.isPerishable(stack);
        }
        long exposed = 0;
        int used = 0;
        boolean cryogenic = state.getValue(IceboxBlock.CRYOGENIC);
        if (hasFood && !cryogenic) {
            IceReserve melted = IceReserve.melt(this.reserve, elapsed, iceTicks.toLongArray());
            this.reserve = melted.reserve();
            exposed = melted.exposed();
            used = melted.used();
            for (int i = 0; i < used; i++) {
                this.getItem(iceSlots.getInt(i)).shrink(1);
            }
        }
        boolean cold = cryogenic || this.reserve > 0 || used < iceSlots.size();
        this.refreshFood(level, pos, now, cold, exposed);
        if (state.getValue(IceboxBlock.COLD) != cold) {
            level.setBlockAndUpdate(pos, state.setValue(IceboxBlock.COLD, cold));
        }
        this.setChanged();
    }

    /** Tempo de frio que resta, somando a unidade em uso e o gelo guardado. Não se aplica com o núcleo criogênico. */
    public long coldTicks() {
        return this.reserve + this.getItems().stream().mapToLong(stack -> coolingTicks(stack) * stack.getCount()).sum();
    }

    private void refreshFood(ServerLevel level, BlockPos pos, long now, boolean cold, long exposed) {
        FoodStorage.Place place = FoodStorage.placeAt(level, pos);
        // Com o benefício zerado na config, o gelo também não conserva.
        boolean paused = cold && ServerConfig.INSTANCE.food.preservationMultiplier.getAsDouble() > 0;
        if (exposed > 0) {
            for (ItemStack stack : this.getItems()) {
                @Nullable Freshness freshness = stack.get(FoodStacks.FRESHNESS.get());
                if (freshness != null && freshness.rate() == 0) {
                    int rate = place.rateOf(stack);
                    long age = freshness.ageAt(now) + exposed * rate / Freshness.NORMAL_RATE;
                    stack.set(FoodStacks.FRESHNESS.get(), Freshness.ofAge(age, rate, now));
                }
            }
        }
        FoodStorage.refresh(this, paused ? FoodStorage.Place.FROZEN : place, now);
    }

    /** Por quanto tempo um item mantém a caixa fria, ou zero se ele não é gelo. */
    public static long coolingTicks(ItemStack stack) {
        @Nullable Float days = stack.isEmpty() ? null : stack.typeHolder().getData(COOLANT);
        return days == null ? 0 : (long) (days * TICKS_PER_DAY);
    }

    /** Um alimento parado no tempo só sai pelas mãos do jogador, que o faz voltar a envelhecer. Um funil o deixaria eterno. */
    @Override
    public boolean canTakeItem(Container into, int slot, ItemStack stack) {
        return !FoodStacks.isPerishable(stack);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.reserve = input.getLongOr("cold_reserve", 0);
        this.lastUpdate = input.getLongOr("last_update", UNKNOWN);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("cold_reserve", this.reserve);
        output.putLong("last_update", this.lastUpdate);
    }
}
