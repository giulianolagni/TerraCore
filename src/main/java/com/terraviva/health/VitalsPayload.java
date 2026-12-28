package com.terraviva.health;

import com.terraviva.TerraViva;
import com.terraviva.food.Nutrition;
import com.terraviva.shelter.ShelterState;
import com.terraviva.thermal.BodyState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Servidor → cliente: estado do corpo do próprio jogador, para o HUD. Os valores são arredondados, e o pacote só é
 * enviado quando algum deles muda.
 *
 * @param ambient     temperatura em volta do jogador, em graus Celsius
 * @param body        temperatura corporal, em décimos de grau
 * @param wetness     umidade das roupas, em porcentagem
 * @param enclosed    se está em um cômodo fechado
 * @param ventilated  se o cômodo tem saída de ar
 * @param greenhouse  se está em uma estufa
 * @param smoke       exposição à fumaça, em porcentagem
 * @param hydration   hidratação, de 0 a 20
 * @param nutrition   reserva de cada grupo de alimentos, em valores inteiros
 */
public record VitalsPayload(int ambient, int body, int wetness, boolean enclosed, boolean ventilated, boolean greenhouse, int smoke,
                            int hydration, Nutrition nutrition) implements CustomPacketPayload {
    public static final Type<VitalsPayload> TYPE = new Type<>(TerraViva.id("vitals"));

    static final StreamCodec<ByteBuf, VitalsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VitalsPayload::ambient,
            ByteBufCodecs.VAR_INT, VitalsPayload::body,
            ByteBufCodecs.VAR_INT, VitalsPayload::wetness,
            ByteBufCodecs.BOOL, VitalsPayload::enclosed,
            ByteBufCodecs.BOOL, VitalsPayload::ventilated,
            ByteBufCodecs.BOOL, VitalsPayload::greenhouse,
            ByteBufCodecs.VAR_INT, VitalsPayload::smoke,
            ByteBufCodecs.VAR_INT, VitalsPayload::hydration,
            Nutrition.STREAM_CODEC, VitalsPayload::nutrition,
            VitalsPayload::new);

    static VitalsPayload of(double ambient, BodyState body, ShelterState shelter, boolean greenhouse, double smoke, float hydration,
                            Nutrition nutrition) {
        return new VitalsPayload((int) Math.round(ambient), (int) Math.round(body.temperature() * 10), percent(body.wetness()),
                shelter.enclosed(), shelter.ventilated(), greenhouse, percent(smoke), (int) Math.ceil(hydration), nutrition.rounded());
    }

    private static int percent(double fraction) {
        return (int) Math.round(fraction * 100);
    }

    public double bodyCelsius() {
        return this.body / 10.0;
    }

    @Override
    public Type<VitalsPayload> type() {
        return TYPE;
    }
}
