package com.terraviva.season;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terraviva.TerraViva;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/**
 * Lama criada pela chuva da primavera em um chunk, com o bloco que havia antes em cada posição.
 *
 * <p>Só a lama registrada aqui seca. A dos pântanos e a colocada por jogadores nunca é tocada.
 */
public record SeasonalMud(Map<BlockPos, BlockState> originals) {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraViva.MOD_ID);

    private static final SeasonalMud EMPTY = new SeasonalMud(Map.of());

    private static final Supplier<AttachmentType<SeasonalMud>> TYPE = ATTACHMENT_TYPES.register("seasonal_mud",
            () -> AttachmentType.builder(() -> EMPTY).serialize(codec(), mud -> !mud.originals.isEmpty()).build());

    public SeasonalMud {
        originals = Map.copyOf(originals);
    }

    static SeasonalMud of(LevelChunk chunk) {
        @Nullable SeasonalMud mud = chunk.getExistingDataOrNull(TYPE.get());
        return mud == null ? EMPTY : mud;
    }

    static void remember(LevelChunk chunk, BlockPos pos, BlockState original) {
        Map<BlockPos, BlockState> originals = new HashMap<>(of(chunk).originals);
        originals.put(pos.immutable(), original);
        chunk.setData(TYPE.get(), new SeasonalMud(originals));
    }

    static void forget(LevelChunk chunk, BlockPos pos) {
        Map<BlockPos, BlockState> originals = new HashMap<>(of(chunk).originals);
        originals.remove(pos);
        chunk.setData(TYPE.get(), new SeasonalMud(originals));
    }

    static MapCodec<SeasonalMud> codec() {
        return Entry.CODEC.listOf().xmap(SeasonalMud::fromEntries, SeasonalMud::toEntries).fieldOf("blocks");
    }

    private static SeasonalMud fromEntries(List<Entry> entries) {
        Map<BlockPos, BlockState> originals = new HashMap<>();
        entries.forEach(entry -> originals.put(entry.pos, entry.original));
        return new SeasonalMud(originals);
    }

    private List<Entry> toEntries() {
        return this.originals.entrySet().stream().map(entry -> new Entry(entry.getKey(), entry.getValue())).toList();
    }

    private record Entry(BlockPos pos, BlockState original) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                BlockState.CODEC.fieldOf("original").forGetter(Entry::original)
        ).apply(instance, Entry::new));
    }
}
