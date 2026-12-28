package com.terraviva.agriculture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terraviva.TerraViva;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/** Terras de um chunk que diferem de uma recém-arada. As demais não ocupam espaço. */
record ChunkSoil(Map<BlockPos, SoilPlot> plots) {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraViva.MOD_ID);

    private static final ChunkSoil EMPTY = new ChunkSoil(Map.of());

    private static final Supplier<AttachmentType<ChunkSoil>> TYPE = ATTACHMENT_TYPES.register("soil",
            () -> AttachmentType.builder(() -> EMPTY).serialize(codec(), soil -> !soil.plots.isEmpty()).build());

    ChunkSoil {
        plots = Map.copyOf(plots);
    }

    static ChunkSoil of(ChunkAccess chunk) {
        @Nullable ChunkSoil soil = chunk.getExistingDataOrNull(TYPE.get());
        return soil == null ? EMPTY : soil;
    }

    /** Grava uma terra e aproveita para esquecer as que já se refizeram, inclusive as que nem existem mais. */
    static void put(ChunkAccess chunk, BlockPos pos, SoilPlot plot, long now, double recoveryMultiplier) {
        Map<BlockPos, SoilPlot> plots = new HashMap<>(of(chunk).plots);
        plots.put(pos.immutable(), plot);
        plots.values().removeIf(other -> other.at(now, recoveryMultiplier).isNatural());
        chunk.setData(TYPE.get(), new ChunkSoil(plots));
    }

    static MapCodec<ChunkSoil> codec() {
        return Entry.CODEC.listOf().xmap(ChunkSoil::fromEntries, ChunkSoil::toEntries).fieldOf("plots");
    }

    private static ChunkSoil fromEntries(List<Entry> entries) {
        Map<BlockPos, SoilPlot> plots = new HashMap<>();
        entries.forEach(entry -> plots.put(entry.pos, entry.plot));
        return new ChunkSoil(plots);
    }

    private List<Entry> toEntries() {
        return this.plots.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue())).toList();
    }

    private record Entry(BlockPos pos, SoilPlot plot) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                SoilPlot.CODEC.fieldOf("soil").forGetter(Entry::plot)
        ).apply(instance, Entry::new));
    }
}
