package com.terracore.lens;

import java.util.List;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A ferramenta mais simples que serve para um bloco, pelas tags do jogo, que os outros mods também usam. */
public enum HarvestTool {
    PICKAXE(BlockTags.MINEABLE_WITH_PICKAXE, Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE),
    AXE(BlockTags.MINEABLE_WITH_AXE, Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.DIAMOND_AXE),
    SHOVEL(BlockTags.MINEABLE_WITH_SHOVEL, Items.WOODEN_SHOVEL, Items.STONE_SHOVEL, Items.IRON_SHOVEL, Items.DIAMOND_SHOVEL),
    HOE(BlockTags.MINEABLE_WITH_HOE, Items.WOODEN_HOE, Items.STONE_HOE, Items.IRON_HOE, Items.DIAMOND_HOE);

    private final TagKey<Block> mineable;
    /** Do material mais fraco ao mais forte. */
    private final List<Item> tiers;

    HarvestTool(TagKey<Block> mineable, Item... tiers) {
        this.mineable = mineable;
        this.tiers = List.of(tiers);
    }

    /** A ferramenta recomendada, ou nulo se a mão ou qualquer item serve igualmente. */
    public static @Nullable Item recommended(BlockState state) {
        for (HarvestTool tool : values()) {
            if (state.is(tool.mineable)) {
                return tool.tiers.get(tier(state));
            }
        }
        return null;
    }

    private static int tier(BlockState state) {
        if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) {
            return 3;
        }
        if (state.is(BlockTags.NEEDS_IRON_TOOL)) {
            return 2;
        }
        return state.is(BlockTags.NEEDS_STONE_TOOL) ? 1 : 0;
    }
}
