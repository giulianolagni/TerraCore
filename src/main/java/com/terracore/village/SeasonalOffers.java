package com.terracore.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.season.Season;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jspecify.annotations.Nullable;

/**
 * Trocas da estação que um fazendeiro recebeu. A lista do aldeão mistura estas com as do jogo, e a cópia guardada aqui é
 * o que permite tirar só estas depois.
 */
record SeasonalOffers(Season season, MerchantOffers offers) {
    private static final Codec<Season> SEASON_CODEC = Codec.stringResolver(season -> season.name().toLowerCase(Locale.ROOT), SeasonalOffers::seasonNamed);

    static final MapCodec<SeasonalOffers> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SEASON_CODEC.fieldOf("season").forGetter(SeasonalOffers::season),
            MerchantOffers.CODEC.fieldOf("offers").forGetter(SeasonalOffers::offers)).apply(instance, SeasonalOffers::new));

    private static @Nullable Season seasonNamed(String name) {
        return Stream.of(Season.values()).filter(season -> season.name().toLowerCase(Locale.ROOT).equals(name)).findFirst().orElse(null);
    }

    /** Tira da lista uma troca para cada uma daqui. */
    void removeFrom(MerchantOffers list) {
        for (MerchantOffer offer : this.offers) {
            for (int i = list.size() - 1; i >= 0; i--) {
                if (isSameTrade(list.get(i), offer)) {
                    list.remove(i);
                    break;
                }
            }
        }
    }

    /** Põe de volta as que sumiram, como quando o aldeão perde e recupera a profissão. */
    void restoreTo(MerchantOffers list) {
        for (MerchantOffer offer : this.offers) {
            if (list.stream().noneMatch(other -> isSameTrade(other, offer))) {
                list.add(offer.copy());
            }
        }
    }

    /** O estoque e a demanda mudam com o uso, e por isso não contam. */
    static boolean isSameTrade(MerchantOffer first, MerchantOffer second) {
        return isSameCost(first.getItemCostA(), second.getItemCostA())
                && isSameCost(first.getItemCostB().orElse(null), second.getItemCostB().orElse(null))
                && ItemStack.matches(first.getResult(), second.getResult());
    }

    /** O {@code equals} de {@link ItemCost} compara também uma pilha, que só é igual a si mesma: falharia depois de carregar o mundo. */
    private static boolean isSameCost(@Nullable ItemCost first, @Nullable ItemCost second) {
        if (first == null || second == null) {
            return first == second;
        }
        return first.item().equals(second.item()) && first.count() == second.count() && first.components().equals(second.components());
    }
}
