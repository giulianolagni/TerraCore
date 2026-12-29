package com.terracore.lens;

import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.livestock.Livestock;
import com.terracore.thermal.BodyState;
import com.terracore.thermal.BodyTemperature;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import org.jspecify.annotations.Nullable;

/** O que o cliente não sabe de uma criatura: o dono, o frio que ela passa e os ferimentos. */
public final class EntityInspector {
    private static final List<Holder<MobEffect>> INJURIES = List.of(ModEffects.FRACTURE, ModEffects.BLEEDING, ModEffects.COMMON_COLD);

    private EntityInspector() {
    }

    public static List<LensLine> inspect(ServerLevel level, Entity entity) {
        List<LensLine> lines = new ArrayList<>();
        if (entity instanceof OwnableEntity owned) {
            @Nullable EntityReference<LivingEntity> owner = owned.getOwnerReference();
            if (owner != null) {
                lines.add(LensLine.text(ownerName(level, owned, owner)));
            }
        }
        if (entity instanceof Animal animal && animal.is(Livestock.LIVESTOCK) && ServerConfig.INSTANCE.livestock.isEnabled()) {
            addLivestock(lines, animal);
        }
        if (entity instanceof ServerPlayer player) {
            addBody(lines, player);
        }
        if (entity instanceof LivingEntity living) {
            for (Holder<MobEffect> injury : INJURIES) {
                if (living.hasEffect(injury)) {
                    lines.add(LensLine.text(injury.value().getDisplayName().copy().withStyle(ChatFormatting.RED)));
                }
            }
        }
        return lines;
    }

    /** O nome vem do dono, se ele está por perto, ou de quem já entrou neste servidor. */
    private static Component ownerName(ServerLevel level, OwnableEntity owned, EntityReference<LivingEntity> reference) {
        @Nullable LivingEntity owner = owned.getOwner();
        Optional<Object> name = owner != null ? Optional.of(owner.getDisplayName())
                : level.getServer().services().nameToIdCache().get(reference.getUUID()).map(NameAndId::name);
        return name.map(known -> Component.translatable("terracore.lens.owner", known))
                .orElseGet(() -> Component.translatable("terracore.lens.owner_unknown")).withStyle(ChatFormatting.GRAY);
    }

    private static void addLivestock(List<LensLine> lines, Animal animal) {
        if (Livestock.isStressed(animal)) {
            lines.add(LensLine.text(Component.translatable("terracore.lens.cold_stress").withStyle(ChatFormatting.AQUA)));
        }
        if (Livestock.isFed(animal)) {
            lines.add(LensLine.text(Component.translatable("terracore.lens.fed").withStyle(ChatFormatting.GREEN)));
        }
    }

    private static void addBody(List<LensLine> lines, ServerPlayer player) {
        if (!ServerConfig.INSTANCE.thermal.isEnabled()) {
            return;
        }
        BodyState body = BodyTemperature.of(player);
        lines.add(LensLine.text(Component.translatable("terracore.hud.body", String.format(Locale.ROOT, "%.1f", body.temperature()))
                .withStyle(ChatFormatting.GRAY)));
        @Nullable Holder<MobEffect> stage = body.stage().effect();
        if (stage != null) {
            lines.add(LensLine.text(stage.value().getDisplayName().copy().withStyle(body.stage().isCold() ? ChatFormatting.AQUA : ChatFormatting.GOLD)));
        }
    }
}
