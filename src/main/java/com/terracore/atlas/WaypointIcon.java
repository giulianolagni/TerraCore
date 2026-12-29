package com.terracore.atlas;

import com.mojang.serialization.Codec;
import com.terracore.TerraCore;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Ícone de um marcador. O nome vai para o arquivo do jogador e para o convite do chat, então não muda depois de publicado. */
public enum WaypointIcon implements TranslatableEnum, StringRepresentable {
    HOME("home", 0x5FB85A),
    SHELTER("shelter", 0xB08A5A),
    VILLAGE("village", 0xE0B040),
    GREENHOUSE("greenhouse", 0x4FC98A),
    FORGE("forge", 0xE8702E),
    MINE("mine", 0x9098A8),
    ICE_CAVE("ice_cave", 0x6FC8F0),
    CAMP("camp", 0xD89048),
    DANGER("danger", 0xF0C030),
    SKULL("skull", 0xD04848),
    STAR("star", 0xB070E0),
    SLED("sled", 0x4888D0);

    public static final Codec<WaypointIcon> CODEC = StringRepresentable.fromEnum(WaypointIcon::values);
    /** Os que o jogador escolhe. O do trenó é só do marcador automático. */
    public static final List<WaypointIcon> CHOICES = Arrays.stream(values()).filter(icon -> icon != SLED).toList();

    private final String name;
    private final int color;

    WaypointIcon(String name, int color) {
        this.name = name;
        this.color = color;
    }

    public static Optional<WaypointIcon> byName(String name) {
        return Arrays.stream(values()).filter(icon -> icon.name.equals(name)).findFirst();
    }

    /** Cor sugerida para um marcador novo com este ícone, em RGB. */
    public int color() {
        return this.color;
    }

    public Identifier sprite() {
        return TerraCore.id("map/icon_" + this.name);
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.waypoint.icon." + this.name);
    }
}
