package com.terracore.thermal;

import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jspecify.annotations.Nullable;

/**
 * Traje climatizado: aquece no frio e resfria no calor. A carga fica no peitoral, e sem ele as outras peças só isolam.
 */
public final class ClimateSuit {
    /** Carga máxima, em graus vezes segundos: cerca de dois dias a -30 °C com o conjunto completo. */
    public static final int CAPACITY = 64000;
    private static final int LOW_CHARGE = CAPACITY / 10;

    /** Peças do traje. */
    public static final TagKey<Item> PIECES = TagKey.create(Registries.ITEM, TerraCore.id("clothing/climate_suit"));

    /** Carga que cada item rende, no data map {@code terracore:suit_fuel}. O cliente a conhece, para prever o clique no inventário. */
    public static final DataMapType<Item, Integer> FUEL = DataMapType.builder(TerraCore.id("suit_fuel"), Registries.ITEM, ExtraCodecs.POSITIVE_INT)
            .synced(ExtraCodecs.POSITIVE_INT, true).build();

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerraCore.MOD_ID);
    // Muda a cada segundo em uso, e por isso não repete a animação de trocar de item.
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CHARGE = COMPONENTS.registerComponentType("thermal_charge",
            builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).ignoreSwapAnimation());

    /** Presente no peitoral que recebeu o núcleo criogênico, na bancada. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> CRYOGENIC = COMPONENTS.registerComponentType("cryogenic",
            builder -> builder.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));

    private ClimateSuit() {
    }

    static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        modBus.addListener(RegisterDataMapTypesEvent.class, event -> event.register(FUEL));
    }

    /** Se a pilha é o peitoral, que guarda a carga. */
    public static boolean isRechargeable(ItemStack stack) {
        return stack.is(ClothingContent.CLIMATE_CHESTPLATE);
    }

    /** Se o peitoral resfria com o reforço do núcleo criogênico. */
    public static boolean isCryogenic(ItemStack stack) {
        return isRechargeable(stack) && stack.has(CRYOGENIC.get());
    }

    public static int charge(ItemStack stack) {
        return stack.getOrDefault(CHARGE.get(), 0);
    }

    public static void setCharge(ItemStack stack, int charge) {
        stack.set(CHARGE.get(), Math.clamp(charge, 0, CAPACITY));
    }

    /** Carga em porcentagem. Só mostra zero quando está mesmo vazia. */
    public static int percent(ItemStack stack) {
        return Math.ceilDiv(charge(stack) * 100, CAPACITY);
    }

    /** Carrega o traje com itens da pilha, sem desperdiçar o que não cabe. Devolve quantos usou. */
    public static int refuel(ItemStack suit, ItemStack fuel) {
        @Nullable Integer value = fuel.isEmpty() ? null : fuel.typeHolder().getData(FUEL);
        int charge = charge(suit);
        if (value == null || charge >= CAPACITY) {
            return 0;
        }
        int used = Math.min(fuel.getCount(), (CAPACITY - charge) / value);
        // Um combustível maior que o tanque ainda serve para um traje vazio.
        used = used == 0 && charge == 0 ? 1 : used;
        if (used > 0) {
            setCharge(suit, (int) Math.min(CAPACITY, charge + (long) value * used));
            fuel.shrink(used);
        }
        return used;
    }

    /** Soma ao isolamento do jogador o que o traje corrige e gasta a carga. */
    static Insulation regulate(ServerPlayer player, double surroundings, Insulation clothing, double tolerance, double seconds) {
        ItemStack core = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!isRechargeable(core)) {
            return clothing;
        }
        int charge = charge(core);
        ClimateControl control = ClimateControl.regulate(surroundings, clothing, tolerance, countPieces(player), isCryogenic(core), charge, seconds,
                ServerConfig.INSTANCE.thermal.climateSuitConsumptionMultiplier.getAsDouble());
        if (control.spent() > 0) {
            int left = charge - control.spent();
            setCharge(core, left);
            warn(player, charge, left);
        }
        return clothing.plus(new Insulation(control.cold(), control.heat()));
    }

    private static int countPieces(Player player) {
        int pieces = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && player.getItemBySlot(slot).is(PIECES)) {
                pieces++;
            }
        }
        return pieces;
    }

    private static void warn(ServerPlayer player, int before, int after) {
        if (after == 0) {
            player.sendOverlayMessage(Component.translatable("terracore.suit.empty").withStyle(ChatFormatting.RED));
        } else if (before > LOW_CHARGE && after <= LOW_CHARGE) {
            player.sendOverlayMessage(Component.translatable("terracore.suit.low").withStyle(ChatFormatting.GOLD));
        }
    }
}
