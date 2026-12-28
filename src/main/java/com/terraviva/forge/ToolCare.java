package com.terraviva.forge;

import com.terraviva.TerraViva;
import com.terraviva.config.ServerConfig;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/** Efeito do fio e da têmpera sobre o dano, a mineração e o desgaste. */
public final class ToolCare {
    private static final Identifier DAMAGE_BONUS = TerraViva.id("tool_care");

    private ToolCare() {
    }

    /** Os atributos de um item podem ser consultados antes de haver um mundo, quando a config ainda não existe. */
    private static boolean isEnabled() {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.INSTANCE.forge.isEnabled();
    }

    private static double quality() {
        return ServerConfig.INSTANCE.forge.qualityMultiplier.getAsDouble();
    }

    /** Aumento do dano de ataque, em que 0,1 é 10%. */
    public static double damageBonus(ItemStack stack) {
        return isEnabled() ? bonus(stack, ForgeMath.SHARP_DAMAGE) : 0;
    }

    /** Aumento da velocidade de mineração, em que 0,1 é 10%. */
    public static double miningBonus(ItemStack stack) {
        return isEnabled() ? bonus(stack, ForgeMath.SHARP_MINING) : 0;
    }

    /** Aumento da durabilidade, em que 0,1 é 10%. */
    public static double durabilityBonus(ItemStack stack) {
        @Nullable Tempering tempering = stack.get(ForgeContent.TEMPERING.get());
        return tempering == null || !isEnabled() ? 0 : tempering.durability() * quality();
    }

    private static double bonus(ItemStack stack, double sharp) {
        @Nullable Tempering tempering = stack.get(ForgeContent.TEMPERING.get());
        double total = tempering == null ? 0 : tempering.performance();
        if (stack.has(ForgeContent.SHARPNESS.get())) {
            total += sharp * Sharpness.keenness(stack);
        }
        return total * quality();
    }

    static void onAttributes(ItemAttributeModifierEvent event) {
        double bonus = damageBonus(event.getItemStack());
        if (bonus > 0 && event.getModifiers().stream().anyMatch(entry -> entry.attribute().is(Attributes.ATTACK_DAMAGE))) {
            event.replaceModifier(Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(DAMAGE_BONUS, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.MAINHAND);
        }
    }

    /** Só acelera os blocos para os quais a ferramenta serve. */
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        ItemStack tool = event.getEntity().getMainHandItem();
        double bonus = miningBonus(tool);
        if (bonus > 0 && tool.getDestroySpeed(event.getState()) > 1) {
            event.setNewSpeed((float) (event.getNewSpeed() * (1 + bonus)));
        }
    }

    /**
     * Chamado a cada uso que desgastaria o item: gasta o fio e deixa a têmpera poupar parte do dano.
     *
     * @param damage desgaste que restou depois dos encantamentos
     * @return desgaste a aplicar
     */
    public static int onWorn(ItemStack stack, int damage, RandomSource random) {
        if (!isEnabled()) {
            return damage;
        }
        int edge = Sharpness.of(stack).edge();
        if (edge > 0) {
            Sharpness.set(stack, edge - wornEdge(random));
        }
        double avoidance = ForgeMath.wearAvoidance(durabilityBonus(stack));
        int remaining = damage;
        for (int i = 0; i < damage && avoidance > 0; i++) {
            if (random.nextDouble() < avoidance) {
                remaining--;
            }
        }
        return remaining;
    }

    private static int wornEdge(RandomSource random) {
        double wear = ServerConfig.INSTANCE.forge.sharpnessWearMultiplier.getAsDouble();
        int whole = (int) wear;
        return random.nextDouble() < wear - whole ? whole + 1 : whole;
    }
}
