package com.terraviva.agriculture;

import com.terraviva.config.ServerConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/** O que a colheita rende e o que ela tira do solo. */
public final class Harvest {
    private Harvest() {
    }

    /**
     * Se a planta está no último estágio. Os caules nunca estão, porque o que se colhe neles é o fruto, nem a cana, cuja
     * idade só conta o tempo até o próximo bloco.
     */
    static boolean isMature(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (state.getBlock() instanceof StemBlock || state.getBlock() instanceof SugarCaneBlock) {
            return false;
        }
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                return state.getValue(age).equals(age.getPossibleValues().getLast());
            }
        }
        return false;
    }

    static void onDrops(BlockDropsEvent event) {
        BlockState state = event.getState();
        if (!ServerConfig.INSTANCE.agriculture.isEnabled() || !CropCalendar.isCrop(state)) {
            return;
        }
        ServerLevel level = event.getLevel();
        BlockPos soil = event.getPos().below();
        boolean onSoil = growsOnSoil(state, level.getBlockState(soil));
        if (isMature(state)) {
            double factor = ServerConfig.INSTANCE.agriculture.yieldMultiplier.getAsDouble();
            if (onSoil) {
                factor *= FarmingMath.yieldFactor(Soils.fertility(level, soil));
                Soils.onHarvested(level, soil, state, true);
            }
            scale(event, factor, level.getRandom());
        } else if (onSoil) {
            Soils.onCleared(level, soil);
        }
    }

    /**
     * Colheita com a mão, que deixa a planta viva e não passa pelo evento de quebra: ajusta o que ela rende e cobra do solo,
     * uma vez por colheita.
     */
    public static List<ItemStack> pick(ServerLevel level, BlockPos plant, BlockState state, List<ItemStack> picked) {
        if (!ServerConfig.INSTANCE.agriculture.isEnabled() || !CropCalendar.isCrop(state)) {
            return picked;
        }
        double factor = ServerConfig.INSTANCE.agriculture.yieldMultiplier.getAsDouble();
        BlockPos soil = plant.below();
        if (Soils.isFarmland(level.getBlockState(soil))) {
            factor *= FarmingMath.yieldFactor(Soils.fertility(level, soil));
            Soils.onHarvested(level, soil, state, false);
        }
        double yield = factor;
        return picked.stream().map(stack -> stack.copyWithCount(Math.min(stack.getMaxStackSize(),
                FarmingMath.roundRandomly(stack.getCount() * yield, level.getRandom().nextDouble())))).filter(stack -> !stack.isEmpty()).toList();
    }

    /** Ao pisotear a plantação, a terra já voltou a ser comum quando a planta se solta. */
    private static boolean growsOnSoil(BlockState crop, BlockState soil) {
        return Soils.isFarmland(soil) || soil.is(BlockTags.DIRT) && crop.is(BlockTags.MAINTAINS_FARMLAND);
    }

    /** Ajusta a quantidade de cada item. Sempre sobra uma muda, para que a plantação possa continuar. */
    private static void scale(BlockDropsEvent event, double factor, RandomSource random) {
        if (factor == 1) {
            return;
        }
        Item seed = event.getState().getBlock().asItem();
        boolean seedKept = false;
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            int count = Math.min(stack.getMaxStackSize(), FarmingMath.roundRandomly(stack.getCount() * factor, random.nextDouble()));
            if (count == 0 && !seedKept && stack.is(seed)) {
                count = 1;
            }
            seedKept |= count > 0 && stack.is(seed);
            drop.setItem(stack.copyWithCount(count));
        }
        event.getDrops().removeIf(drop -> drop.getItem().isEmpty());
    }

    /** Algumas plantas viram outro bloco ao dar fruto, como os caules e a flor-tocha. É aí que elas cobram do solo. */
    static void onGrown(CropGrowEvent.Post event) {
        BlockState before = event.getOriginalState();
        BlockState after = event.getState();
        if (!(event.getLevel() instanceof ServerLevel level) || !ServerConfig.INSTANCE.agriculture.isEnabled()
                || !CropCalendar.isCrop(before) || after.is(before.getBlock())) {
            return;
        }
        BlockPos soil = event.getPos().below();
        if (Soils.isFarmland(level.getBlockState(soil))) {
            Soils.onHarvested(level, soil, before, !CropCalendar.isCrop(after));
        }
    }
}
