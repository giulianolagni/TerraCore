package com.terracore.agriculture;

import com.terracore.config.ServerConfig;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import org.jspecify.annotations.Nullable;

/** Exame da terra: usar uma enxada na plantação mostra a fertilidade e a situação da planta. */
public final class SoilReport {
    private static final int EXHAUSTED_BELOW = 20;
    private static final int POOR_BELOW = 45;
    private static final int RICH_FROM = 70;

    /** Chaves de tradução dos níveis de fertilidade, do pior ao melhor. */
    public static final List<String> LEVELS = List.of("exhausted", "poor", "balanced", "rich").stream().map(name -> "terracore.soil." + name).toList();

    private SoilReport() {
    }

    /** A terra arada da posição, ou a que está sob a planta clicada. */
    public static @Nullable BlockPos findSoil(Level level, BlockPos clicked) {
        if (Soils.isFarmland(level.getBlockState(clicked))) {
            return clicked;
        }
        BlockPos pos = clicked;
        // Plantas de dois blocos podem ser clicadas pela metade de cima.
        for (int i = 0; i < 2 && CropCalendar.isCrop(level.getBlockState(pos)); i++) {
            pos = pos.below();
        }
        return Soils.isFarmland(level.getBlockState(pos)) ? pos : null;
    }

    static void onUseHoe(UseItemOnBlockEvent event) {
        @Nullable Player player = event.getPlayer();
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK || player == null
                || !event.getItemStack().is(ItemTags.HOES) || !ServerConfig.INSTANCE.agriculture.isEnabled()) {
            return;
        }
        @Nullable BlockPos soil = findSoil(event.getLevel(), event.getPos());
        if (soil != null) {
            if (event.getLevel() instanceof ServerLevel level) {
                player.sendOverlayMessage(describe(level, soil));
            }
            event.cancelWithResult(InteractionResult.SUCCESS);
        }
    }

    static Component describe(ServerLevel level, BlockPos soil) {
        int fertility = Math.round(Soils.fertility(level, soil));
        MutableComponent report = Component.translatable("terracore.soil.report", levelName(fertility), fertility);
        BlockPos plant = soil.above();
        BlockState state = level.getBlockState(plant);
        if (CropCalendar.isCrop(state)) {
            report.append(" · ").append(state.getBlock().getName()).append(": ").append(situation(level, plant, state));
        }
        return report;
    }

    public static Component levelName(int fertility) {
        if (fertility < EXHAUSTED_BELOW) {
            return Component.translatable(LEVELS.get(0)).withStyle(ChatFormatting.RED);
        }
        if (fertility < POOR_BELOW) {
            return Component.translatable(LEVELS.get(1)).withStyle(ChatFormatting.GOLD);
        }
        return fertility < RICH_FROM
                ? Component.translatable(LEVELS.get(2)).withStyle(ChatFormatting.YELLOW)
                : Component.translatable(LEVELS.get(3)).withStyle(ChatFormatting.GREEN);
    }

    private static Component situation(ServerLevel level, BlockPos plant, BlockState state) {
        if (Greenhouses.covers(level, plant)) {
            return Component.translatable("terracore.crop.greenhouse").withStyle(ChatFormatting.AQUA);
        }
        return CropGrowth.thrives(level, plant, state)
                ? Component.translatable("terracore.crop.in_season").withStyle(ChatFormatting.GREEN)
                : Component.translatable("terracore.crop.out_of_season").withStyle(ChatFormatting.RED);
    }
}
