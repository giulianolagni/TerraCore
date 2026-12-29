package com.terracore.food;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.season.Season;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/** Operações de frescor sobre pilhas de itens. */
public final class FoodStacks {
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerraCore.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Freshness>> FRESHNESS = COMPONENTS.registerComponentType(
            "freshness", builder -> builder.persistent(Freshness.CODEC).networkSynchronized(Freshness.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Preservation>> PRESERVATION = COMPONENTS.registerComponentType(
            "preservation", builder -> builder.persistent(Preservation.CODEC).networkSynchronized(Preservation.STREAM_CODEC));

    /**
     * Validade em dias, em clima ameno e sem cuidados. As conservas duram um ano; o que não é conserva nem está
     * no data map {@code terracore:shelf_life} não estraga.
     */
    public static final DataMapType<Item, Float> SHELF_LIFE = DataMapType.builder(TerraCore.id("shelf_life"), Registries.ITEM,
            ExtraCodecs.POSITIVE_FLOAT).synced(ExtraCodecs.POSITIVE_FLOAT, true).build();

    private static final int TICKS_PER_DAY = 24000;
    /** Diferença de idade, em fração da validade, até a qual duas pilhas são igualadas sem o jogador pedir. */
    private static final double SIMILAR_AGE = 0.15;

    private FoodStacks() {
    }

    /** Validade em ticks de envelhecimento, ou zero se o item não estraga. */
    public static long shelfLife(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.is(FoodTags.PRESERVES)) {
            return (long) ServerConfig.INSTANCE.season.daysPerSeason.getAsInt() * Season.values().length * TICKS_PER_DAY;
        }
        @Nullable Float days = stack.typeHolder().getData(SHELF_LIFE);
        return days == null ? 0 : Math.max(1, (long) (days * TICKS_PER_DAY));
    }

    public static boolean isPerishable(ItemStack stack) {
        return shelfLife(stack) > 0;
    }

    /** Fração da validade que resta, de 1 a 0. Alimento sem componente ainda está fresco. */
    public static double remaining(ItemStack stack, long now) {
        @Nullable Freshness freshness = stack.get(FRESHNESS.get());
        long shelfLife = shelfLife(stack);
        return freshness == null || shelfLife == 0 ? 1 : SpoilageMath.remaining(freshness.ageAt(now), shelfLife);
    }

    public static boolean isSpoiled(ItemStack stack, long now) {
        return isPerishable(stack) && remaining(stack, now) <= 0;
    }

    public static Preservation preservation(ItemStack stack) {
        return stack.getOrDefault(PRESERVATION.get(), Preservation.NONE);
    }

    /** Ritmo de envelhecimento da pilha em um lugar cujo clima multiplica o ritmo por {@code placeFactor}. */
    static int rateOf(ItemStack stack, double placeFactor, boolean cellar) {
        return SpoilageMath.toRate(placeFactor * SpoilageMath.preservationFactor(preservation(stack), cellar,
                ServerConfig.INSTANCE.food.preservationMultiplier.getAsDouble()));
    }

    /** Passa a pilha para o ritmo informado. Um alimento ainda sem componente começa a envelhecer agora. */
    static void setRate(ItemStack stack, int rate, long now) {
        @Nullable Freshness current = stack.get(FRESHNESS.get());
        Freshness updated = current == null ? Freshness.ofAge(0, rate, now) : current.withRate(rate, now);
        if (!updated.equals(current)) {
            stack.set(FRESHNESS.get(), updated);
        }
    }

    /** Se as pilhas só diferem no frescor. */
    static boolean isSameFood(ItemStack a, ItemStack b) {
        if (a.isEmpty() || !ItemStack.isSameItem(a, b) || !isPerishable(a)) {
            return false;
        }
        return ItemStack.isSameItemSameComponents(withoutFreshness(a), withoutFreshness(b));
    }

    private static ItemStack withoutFreshness(ItemStack stack) {
        ItemStack copy = stack.copyWithCount(1);
        copy.remove(FRESHNESS.get());
        return copy;
    }

    /** Dá às duas pilhas a mesma idade média, para que possam ser juntadas. */
    static void equalize(ItemStack a, ItemStack b, long now) {
        Freshness first = a.getOrDefault(FRESHNESS.get(), Freshness.ofAge(0, Freshness.NORMAL_RATE, now));
        Freshness second = b.getOrDefault(FRESHNESS.get(), Freshness.ofAge(0, first.rate(), now));
        Freshness blended = Freshness.blend(first, a.getCount(), second, b.getCount(), now);
        a.set(FRESHNESS.get(), blended);
        b.set(FRESHNESS.get(), blended);
    }

    /** Se as idades são próximas o bastante para igualar as pilhas sem o jogador perceber diferença. */
    static boolean isSimilar(ItemStack a, ItemStack b, long now) {
        return Math.abs(remaining(a, now) - remaining(b, now)) <= SIMILAR_AGE;
    }

    /** Iguala as pilhas parecidas de uma lista, sem mover itens. Devolve se algo mudou. */
    static boolean equalizeSimilar(List<ItemStack> stacks, long now) {
        boolean changed = false;
        for (int i = 1; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (!isPerishable(stack)) {
                continue;
            }
            for (int j = 0; j < i; j++) {
                ItemStack other = stacks.get(j);
                if (isSameFood(stack, other) && !Objects.equals(stack.get(FRESHNESS.get()), other.get(FRESHNESS.get()))
                        && isSimilar(stack, other, now)) {
                    equalize(other, stack, now);
                    changed = true;
                }
            }
        }
        return changed;
    }
}
