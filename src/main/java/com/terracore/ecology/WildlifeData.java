package com.terracore.ecology;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.TerraCore;
import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Pressão de caça de cada região de uma dimensão. Só as regiões caçadas ocupam espaço. */
public final class WildlifeData extends SavedData {
    static final Codec<WildlifeData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("updated_at").forGetter(data -> data.updatedAt),
            Region.CODEC.listOf().fieldOf("regions").forGetter(WildlifeData::regions)
    ).apply(instance, WildlifeData::new));

    private static final SavedDataType<WildlifeData> TYPE = new SavedDataType<>(TerraCore.id("wildlife"), WildlifeData::new, CODEC);

    private final Long2DoubleMap pressure = new Long2DoubleOpenHashMap();
    /** Data da última recuperação, em anos do calendário. */
    private Optional<Double> updatedAt;

    WildlifeData() {
        this(Optional.empty(), List.of());
    }

    private WildlifeData(Optional<Double> updatedAt, List<Region> regions) {
        this.updatedAt = updatedAt;
        regions.forEach(region -> this.pressure.put(ChunkPos.pack(region.x, region.z), region.pressure));
    }

    static WildlifeData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private List<Region> regions() {
        return this.pressure.long2DoubleEntrySet().stream()
                .map(entry -> new Region(ChunkPos.getX(entry.getLongKey()), ChunkPos.getZ(entry.getLongKey()), entry.getDoubleValue())).toList();
    }

    /** Pressão na região do chunk; zero onde ninguém caçou. */
    double pressureAt(int chunkX, int chunkZ) {
        return this.pressure.get(key(chunkX, chunkZ));
    }

    void setPressureAt(int chunkX, int chunkZ, double value) {
        double last = value > 0 ? this.pressure.put(key(chunkX, chunkZ), Math.min(value, WildlifeMath.MAX_PRESSURE))
                : this.pressure.remove(key(chunkX, chunkZ));
        if (last != value) {
            this.setDirty();
        }
    }

    /** Aplica a recuperação desde a última chamada e esquece as regiões já recuperadas. */
    void advanceTo(double years, boolean seasonal, double reproduction) {
        if (this.updatedAt.isPresent() && this.updatedAt.get() == years) {
            return;
        }
        double recovered = WildlifeMath.recovery(this.updatedAt.orElse(years), years, seasonal, reproduction);
        this.updatedAt = Optional.of(years);
        if (this.pressure.isEmpty()) {
            // Sem caça a data não importa, e gravá-la a cada passo só gastaria disco.
            return;
        }
        this.setDirty();
        if (recovered > 0) {
            var entries = this.pressure.long2DoubleEntrySet().iterator();
            while (entries.hasNext()) {
                var entry = entries.next();
                double left = entry.getDoubleValue() - recovered;
                if (left > 0) {
                    entry.setValue(left);
                } else {
                    entries.remove();
                }
            }
        }
    }

    private static long key(int chunkX, int chunkZ) {
        return ChunkPos.pack(WildlifeMath.region(chunkX), WildlifeMath.region(chunkZ));
    }

    private record Region(int x, int z, double pressure) {
        static final Codec<Region> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("x").forGetter(Region::x),
                Codec.INT.fieldOf("z").forGetter(Region::z),
                Codec.doubleRange(0, WildlifeMath.MAX_PRESSURE).fieldOf("pressure").forGetter(Region::pressure)
        ).apply(instance, Region::new));
    }
}
