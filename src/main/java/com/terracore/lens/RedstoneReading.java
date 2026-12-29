package com.terracore.lens;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Estado de redstone de um bloco. O cliente já conhece os estados dos blocos, então não precisa perguntar ao servidor. */
public final class RedstoneReading {
    private RedstoneReading() {
    }

    public static List<Component> describe(Level level, BlockPos pos, BlockState state) {
        List<Component> lines = new ArrayList<>();
        if (state.hasProperty(BlockStateProperties.POWER)) {
            lines.add(signal("terracore.lens.redstone.power", state.getValue(BlockStateProperties.POWER)));
        } else if (state.hasProperty(BlockStateProperties.POWERED)) {
            lines.add(state.getValue(BlockStateProperties.POWERED)
                    ? Component.translatable("terracore.lens.redstone.on").withStyle(ChatFormatting.RED)
                    : Component.translatable("terracore.lens.redstone.off").withStyle(ChatFormatting.GRAY));
        }
        if (state.hasProperty(BlockStateProperties.DELAY)) {
            lines.add(Component.translatable("terracore.lens.redstone.delay", state.getValue(BlockStateProperties.DELAY)).withStyle(ChatFormatting.GRAY));
        }
        if (state.hasProperty(BlockStateProperties.ENABLED) && !state.getValue(BlockStateProperties.ENABLED)) {
            lines.add(Component.translatable("terracore.lens.redstone.locked").withStyle(ChatFormatting.RED));
        }
        // O próprio sinal de uma fonte volta pelos vizinhos e só confundiria.
        int received = lines.isEmpty() && !state.isSignalSource() ? level.getBestNeighborSignal(pos) : 0;
        if (received > 0) {
            lines.add(signal("terracore.lens.redstone.received", received));
        }
        return lines;
    }

    private static Component signal(String key, int strength) {
        return Component.translatable(key, strength).withStyle(strength > 0 ? ChatFormatting.RED : ChatFormatting.GRAY);
    }
}
