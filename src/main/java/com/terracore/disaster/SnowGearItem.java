package com.terracore.disaster;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/** Calçados para neve e gelo: não afundam na neve fofa e mudam a velocidade conforme o chão. */
public final class SnowGearItem extends Item {
    /** Blocos em que o calçado ajuda, sob os pés ou, no caso das camadas de neve, em volta deles. */
    public static final TagKey<Block> SNOWY_GROUND = TagKey.create(Registries.BLOCK, TerraCore.id("snowy_ground"));
    private static final Identifier SPEED = TerraCore.id("snow_gear");

    private final double onSnow;
    private final double offSnow;

    /**
     * @param onSnow  velocidade ganha sobre neve e gelo, como fração da normal
     * @param offSnow o mesmo nos demais pisos
     */
    SnowGearItem(Item.Properties properties, double onSnow, double offSnow) {
        super(properties);
        this.onSnow = onSnow;
        this.offSnow = offSnow;
    }

    @Override
    public boolean canWalkOnPowderedSnow(ItemStack stack, LivingEntity wearer) {
        return ServerConfig.INSTANCE.disaster.isEnabled();
    }

    /** Os atributos são sincronizados pelo jogo, então basta o servidor calculá-los. */
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        @Nullable AttributeInstance speed = player.level().isClientSide() ? null : player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        if (!ServerConfig.INSTANCE.disaster.isEnabled() || !(player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof SnowGearItem gear)) {
            speed.removeModifier(SPEED);
        } else if (player.onGround()) {
            // No ar vale o último piso: um salto não interrompe a corrida.
            double bonus = gear.speedBonus(isOnSnow(player));
            @Nullable AttributeModifier current = speed.getModifier(SPEED);
            if (current == null || current.amount() != bonus) {
                speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    private double speedBonus(boolean snowy) {
        return snowy ? this.onSnow * ServerConfig.INSTANCE.disaster.snowGearSpeedMultiplier.getAsDouble() : this.offSnow;
    }

    private static boolean isOnSnow(Player player) {
        return player.getInBlockState().is(SNOWY_GROUND) || player.getBlockStateOn().is(SNOWY_GROUND);
    }
}
