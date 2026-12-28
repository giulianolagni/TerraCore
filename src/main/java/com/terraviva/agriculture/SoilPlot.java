package com.terraviva.agriculture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;

/**
 * Estado de um bloco de terra cultivada.
 *
 * <p>O descanso é calculado sob demanda: guarda-se só o instante em que a terra ficou livre. Por isso ela se recupera
 * também em chunks descarregados, sem ser visitada.
 *
 * @param fertility    fertilidade, de 0 a 100, no instante {@code restingSince}
 * @param lastCrop     última cultura colhida, para reconhecer a rotação
 * @param restingSince tempo de jogo em que a terra ficou sem planta, ou {@link #PLANTED}
 */
public record SoilPlot(float fertility, Optional<ResourceKey<Block>> lastCrop, long restingSince) {
    static final long PLANTED = -1;

    /** Terra em que nada foi feito ainda. */
    public static final SoilPlot NATURAL = new SoilPlot(FarmingMath.NATURAL_FERTILITY, Optional.empty(), PLANTED);

    static final Codec<SoilPlot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0, FarmingMath.MAX_FERTILITY).fieldOf("fertility").forGetter(SoilPlot::fertility),
            ResourceKey.codec(Registries.BLOCK).optionalFieldOf("last_crop").forGetter(SoilPlot::lastCrop),
            Codec.LONG.optionalFieldOf("resting_since", PLANTED).forGetter(SoilPlot::restingSince)
    ).apply(instance, SoilPlot::new));

    boolean isResting() {
        return this.restingSince != PLANTED;
    }

    /** O mesmo solo neste instante, com o descanso já somado. Um dia inteiro livre apaga a memória da última cultura. */
    SoilPlot at(long now, double recoveryMultiplier) {
        if (!this.isResting() || now <= this.restingSince) {
            return this;
        }
        long elapsed = now - this.restingSince;
        float rested = FarmingMath.rested(this.fertility, elapsed, recoveryMultiplier);
        boolean refreshed = rested >= FarmingMath.NATURAL_FERTILITY && elapsed >= FarmingMath.TICKS_PER_DAY;
        return new SoilPlot(rested, refreshed ? Optional.empty() : this.lastCrop, now);
    }

    SoilPlot planted() {
        return this.isResting() ? new SoilPlot(this.fertility, this.lastCrop, PLANTED) : this;
    }

    SoilPlot restingFrom(long now) {
        return this.isResting() ? this : new SoilPlot(this.fertility, this.lastCrop, now);
    }

    /** Desconta uma colheita. A primeira cultura de uma terra descansada não conta como rotação. */
    SoilPlot harvested(ResourceKey<Block> crop, double demand, double recoveryMultiplier) {
        boolean rotated = this.lastCrop.isPresent() && !this.lastCrop.get().equals(crop);
        return new SoilPlot(FarmingMath.harvested(this.fertility, demand, rotated, recoveryMultiplier), Optional.of(crop), this.restingSince);
    }

    SoilPlot enriched(float points) {
        return new SoilPlot(Math.min(FarmingMath.MAX_FERTILITY, this.fertility + points), this.lastCrop, this.restingSince);
    }

    /** Se não há nada a lembrar: a terra é igual a uma recém-arada. */
    boolean isNatural() {
        return this.fertility == FarmingMath.NATURAL_FERTILITY && this.lastCrop.isEmpty();
    }
}
