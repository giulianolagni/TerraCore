package com.terracore.food;

import com.terracore.TerraCore;
import com.terracore.climate.Climate;
import com.terracore.climate.GroundLevel;
import com.terracore.config.ServerConfig;
import com.terracore.core.Humidity;
import com.terracore.mixin.CompoundContainerAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * Ritmo de deterioração em cada lugar: inventário, baús e porões.
 *
 * <p>Um baú comum é atualizado ao ser aberto e fechado. Enquanto isso, a comida envelhece sozinha no último ritmo, mesmo
 * com o chunk descarregado.
 */
public final class FoodStorage {
    /** Recipientes em que o porão conserva melhor. As fornalhas ficam de fora: mudar a saída delas impediria empilhar. */
    public static final TagKey<Block> STORAGE = TagKey.create(Registries.BLOCK, TerraCore.id("food_storage"));

    private FoodStorage() {
    }

    /**
     * Condições de um ponto do mundo.
     *
     * @param climate efeito da temperatura e da umidade típicas do lugar
     * @param cellar  se é um porão: fundo o bastante e sem luz do céu
     */
    public record Place(double climate, boolean cellar) {
        /** Dentro do gelo, onde nada envelhece. */
        static final Place FROZEN = new Place(0, false);

        /**
         * O inventário de um jogador. Não acompanha o bioma, para o ritmo não mudar a cada passo; só a umidade da config o
         * afeta.
         */
        static Place carried() {
            return new Place(SpoilageMath.humidityFactor(Humidity.average()), false);
        }

        int rateOf(ItemStack stack) {
            return this.climate == 0 ? 0 : FoodStacks.rateOf(stack, this.climate, this.cellar);
        }
    }

    public static Place placeAt(Level level, BlockPos pos) {
        return new Place(SpoilageMath.climateFactor(Climate.typicalTemperature(level, pos)) * humidityAt(level, pos), isCellar(level, pos));
    }

    static double humidityAt(Level level, BlockPos pos) {
        return SpoilageMath.humidityFactor(Humidity.typical(level, pos));
    }

    /** O bloco cheio não guarda luz, então a do céu é medida nos vizinhos. */
    static boolean isCellar(Level level, BlockPos pos) {
        if (!level.dimensionType().hasSkyLight() || GroundLevel.depth(level, pos) < ServerConfig.INSTANCE.food.cellarMinDepth.getAsInt()) {
            return false;
        }
        for (Direction direction : Direction.values()) {
            if (level.getBrightness(LightLayer.SKY, pos.relative(direction)) > 0) {
                return false;
            }
        }
        return true;
    }

    /** Atualiza o que o jogador carrega: ritmo, pilhas parecidas e o que estragou. */
    static void refreshInventory(ServerPlayer player) {
        long now = SpoilageClock.now(player.level());
        Place carried = Place.carried();
        List<ItemStack> stacks = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            // Trocar a pilha em uso interromperia a refeição.
            if (stack.isEmpty() || player.isUsingItem() && stack == player.getUseItem()) {
                continue;
            }
            if (FoodStacks.isSpoiled(stack, now)) {
                inventory.setItem(slot, spoil(stack));
            } else if (FoodStacks.isPerishable(stack)) {
                FoodStacks.setRate(stack, carried.rateOf(stack), now);
                stacks.add(stack);
            }
        }
        FoodStacks.equalizeSimilar(stacks, now);
    }

    /** Atualiza os recipientes de um menu aberto ou fechado pelo jogador. */
    static void refreshMenu(AbstractContainerMenu menu) {
        List<Container> seen = new ArrayList<>();
        for (Slot slot : menu.slots) {
            if (!seen.contains(slot.container)) {
                seen.add(slot.container);
                refreshStorage(slot.container);
            }
        }
    }

    private static void refreshStorage(Container container) {
        if (container instanceof CompoundContainer) {
            var halves = (CompoundContainerAccessor) container;
            refreshStorage(halves.terracore$first());
            refreshStorage(halves.terracore$second());
        } else if (container instanceof BlockEntity blockEntity && blockEntity.getBlockState().is(STORAGE)) {
            @Nullable Level level = blockEntity.getLevel();
            if (level != null) {
                refresh(container, placeAt(level, blockEntity.getBlockPos()), SpoilageClock.now(level));
            }
        }
    }

    /** Passa os alimentos do recipiente para o ritmo do lugar. */
    public static void refresh(Container container, Place place, long now) {
        boolean changed = false;
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (FoodStacks.isSpoiled(stack, now)) {
                container.setItem(slot, spoil(stack));
                changed = true;
            } else if (FoodStacks.isPerishable(stack)) {
                @Nullable Freshness before = stack.get(FoodStacks.FRESHNESS.get());
                FoodStacks.setRate(stack, place.rateOf(stack), now);
                changed |= stack.get(FoodStacks.FRESHNESS.get()) != before;
                stacks.add(stack);
            }
        }
        changed |= FoodStacks.equalizeSimilar(stacks, now);
        if (changed) {
            container.setChanged();
        }
    }

    /** O que sobra de um alimento vencido. Serve de composto e não pode ser cozido para voltar a ser fresco. */
    static ItemStack spoil(ItemStack stack) {
        return new ItemStack(FoodContent.SPOILED_FOOD.get(), stack.getCount());
    }
}
