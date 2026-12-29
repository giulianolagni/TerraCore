package com.terracore.health;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.jspecify.annotations.Nullable;

/**
 * Água guardada em um recipiente; é o componente {@code terracore:water_content}. Uma garrafa de água sem o componente tem
 * água crua.
 *
 * @param sips     goles restantes
 * @param purified se a água foi fervida ou filtrada
 * @param chilled  se foi gelada; só a água tratada pode ser
 */
public record WaterContent(int sips, boolean purified, boolean chilled) {
    public static final WaterContent EMPTY = new WaterContent(0, false);
    private static final WaterContent RAW_BOTTLE = new WaterContent(1, false);

    public static final Codec<WaterContent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("sips").forGetter(WaterContent::sips),
            Codec.BOOL.optionalFieldOf("purified", false).forGetter(WaterContent::purified),
            Codec.BOOL.optionalFieldOf("chilled", false).forGetter(WaterContent::chilled)
    ).apply(instance, WaterContent::new));

    public static final StreamCodec<ByteBuf, WaterContent> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WaterContent::sips,
            ByteBufCodecs.BOOL, WaterContent::purified,
            ByteBufCodecs.BOOL, WaterContent::chilled,
            WaterContent::new);

    /** Água na temperatura do ambiente. */
    public WaterContent(int sips, boolean purified) {
        this(sips, purified, false);
    }

    /** Água do cantil ou da garrafa; vazio para qualquer outro item. */
    public static WaterContent of(ItemStack stack) {
        @Nullable WaterContent content = stack.get(HealthContent.WATER_CONTENT.get());
        if (content != null) {
            return content;
        }
        return stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)
                ? RAW_BOTTLE : EMPTY;
    }

    public boolean isRaw() {
        return this.sips > 0 && !this.purified;
    }

    WaterContent afterSip() {
        return this.sips <= 1 ? EMPTY : new WaterContent(this.sips - 1, this.purified, this.chilled);
    }

    public WaterContent treated() {
        return new WaterContent(this.sips, this.sips > 0);
    }
}
