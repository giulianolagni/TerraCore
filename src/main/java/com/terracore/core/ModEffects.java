package com.terracore.core;

import com.terracore.TerraCore;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Efeitos de estado do mod. Eles só carregam os modificadores de atributo; quem decide quando aplicá-los e o dano é
 * cada módulo.
 */
public final class ModEffects {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, TerraCore.MOD_ID);

    // Frio, do mais leve ao mais grave.
    public static final Holder<MobEffect> SHIVERING = harmful("shivering", 0x9CC9E6, new Modifier(Attributes.ATTACK_SPEED, -0.05));
    public static final Holder<MobEffect> NUMBNESS = harmful("numbness", 0x6FA8D8,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.12), new Modifier(Attributes.ATTACK_SPEED, -0.1));
    public static final Holder<MobEffect> HYPOTHERMIA = harmful("hypothermia", 0x3D6FB4,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.25), new Modifier(Attributes.ATTACK_SPEED, -0.2),
            new Modifier(Attributes.BLOCK_BREAK_SPEED, -0.3));

    // Calor, do mais leve ao mais grave.
    public static final Holder<MobEffect> HEAT_FATIGUE = harmful("heat_fatigue", 0xF2C14E, new Modifier(Attributes.BLOCK_BREAK_SPEED, -0.08));
    public static final Holder<MobEffect> HEAT_EXHAUSTION = harmful("heat_exhaustion", 0xE98A3A,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.1), new Modifier(Attributes.BLOCK_BREAK_SPEED, -0.2));
    public static final Holder<MobEffect> HYPERTHERMIA = harmful("hyperthermia", 0xD2452B,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.2), new Modifier(Attributes.BLOCK_BREAK_SPEED, -0.3),
            new Modifier(Attributes.ATTACK_DAMAGE, -0.2));

    public static final Holder<MobEffect> DEHYDRATION = harmful("dehydration", 0xB59A6A,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.08), new Modifier(Attributes.BLOCK_BREAK_SPEED, -0.1));
    /** Causado por água não tratada; faz a sede aumentar mais depressa. */
    public static final Holder<MobEffect> UPSET_STOMACH = harmful("upset_stomach", 0x7F8F3A, new Modifier(Attributes.MOVEMENT_SPEED, -0.05));
    public static final Holder<MobEffect> SMOKE_INHALATION = harmful("smoke_inhalation", 0x5A5A5A,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.1), new Modifier(Attributes.BLOCK_BREAK_SPEED, -0.1));

    /** O pulo continua alcançando um bloco inteiro, para ninguém ficar preso em um buraco. */
    public static final Holder<MobEffect> FRACTURE = harmful("fracture", 0xD8CDB4,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.2), new Modifier(Attributes.JUMP_STRENGTH, -0.1));
    /** O dano é aplicado pelo módulo de saúde, que nunca o deixa matar. */
    public static final Holder<MobEffect> BLEEDING = harmful("bleeding", 0xA31621);
    public static final Holder<MobEffect> COMMON_COLD = harmful("common_cold", 0x8FB7A8,
            new Modifier(Attributes.MOVEMENT_SPEED, -0.05), new Modifier(Attributes.BLOCK_BREAK_SPEED, -0.1));

    /** Recompensa da dieta variada. O nível também define a resistência térmica e a regeneração. */
    public static final Holder<MobEffect> NOURISHED = register("nourished", MobEffectCategory.BENEFICIAL, 0x7BC65A,
            new Modifier(Attributes.MOVEMENT_SPEED, 0.03));
    /** O calor de uma refeição quente e o frescor de uma bebida gelada. O módulo térmico converte o nível em graus. */
    public static final Holder<MobEffect> INTERNAL_WARMTH = register("internal_warmth", MobEffectCategory.BENEFICIAL, 0xF08A3C);
    public static final Holder<MobEffect> INTERNAL_COOLING = register("internal_cooling", MobEffectCategory.BENEFICIAL, 0x7FD6E8);
    /** Avisa que o jogador está em uma vila aquecida no inverno, onde os aldeões dão desconto. */
    public static final Holder<MobEffect> WINTER_GUARDIAN = register("winter_guardian", MobEffectCategory.BENEFICIAL, 0xF29A3F);

    private ModEffects() {
    }

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    private static Holder<MobEffect> harmful(String name, int color, Modifier... modifiers) {
        return register(name, MobEffectCategory.HARMFUL, color, modifiers);
    }

    private static Holder<MobEffect> register(String name, MobEffectCategory category, int color, Modifier... modifiers) {
        return EFFECTS.register(name, id -> {
            MobEffect effect = new StatusEffect(category, color);
            for (Modifier modifier : modifiers) {
                effect.addAttributeModifier(modifier.attribute, id.withPrefix("effect."), modifier.amount,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            }
            return effect;
        });
    }

    private record Modifier(Holder<Attribute> attribute, double amount) {
    }

    private static final class StatusEffect extends MobEffect {
        StatusEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
