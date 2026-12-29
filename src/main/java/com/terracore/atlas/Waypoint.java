package com.terracore.atlas;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

/**
 * Um lugar marcado no atlas do jogador.
 *
 * @param name    nome escolhido, ou vazio para usar o do ícone ou do tipo no idioma de quem lê
 * @param color   RGB, sem o canal alfa
 * @param visible se aparece no mapa e no mundo; escondido, continua na lista
 */
public record Waypoint(UUID id, Kind kind, String name, WaypointIcon icon, int color, GlobalPos location, boolean visible) {
    static final Codec<Waypoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Waypoint::id),
            Kind.CODEC.optionalFieldOf("kind", Kind.CUSTOM).forGetter(Waypoint::kind),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Waypoint::name),
            WaypointIcon.CODEC.fieldOf("icon").forGetter(Waypoint::icon),
            Codec.INT.fieldOf("color").forGetter(Waypoint::color),
            GlobalPos.MAP_CODEC.forGetter(Waypoint::location),
            Codec.BOOL.optionalFieldOf("visible", true).forGetter(Waypoint::visible)
    ).apply(instance, Waypoint::new));

    public Waypoint {
        name = WaypointShare.cleanName(name);
        color &= 0xFFFFFF;
    }

    public static Waypoint custom(String name, WaypointIcon icon, int color, GlobalPos location) {
        return new Waypoint(UUID.randomUUID(), Kind.CUSTOM, name, icon, color, location, true);
    }

    static Waypoint automatic(UUID id, Kind kind, GlobalPos location) {
        return new Waypoint(id, kind, "", kind.icon, kind.icon.color(), location, true);
    }

    public ResourceKey<Level> dimension() {
        return this.location.dimension();
    }

    public BlockPos pos() {
        return this.location.pos();
    }

    public Component displayName() {
        if (!this.name.isEmpty()) {
            return Component.translatable("terracore.waypoint.custom_name", this.name);
        }
        return this.kind == Kind.CUSTOM ? this.icon.getTranslatedName() : this.kind.getTranslatedName();
    }

    public Waypoint withVisible(boolean shown) {
        return new Waypoint(this.id, this.kind, this.name, this.icon, this.color, this.location, shown);
    }

    Waypoint withLocation(GlobalPos moved) {
        return new Waypoint(this.id, this.kind, this.name, this.icon, this.color, moved, this.visible);
    }

    /** Quem criou o marcador: o jogador ou o próprio atlas. */
    public enum Kind implements StringRepresentable {
        CUSTOM("custom", WaypointIcon.STAR),
        DEATH("death", WaypointIcon.SKULL),
        TENT("tent", WaypointIcon.CAMP),
        SLED("sled", WaypointIcon.SLED);

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String name;
        private final WaypointIcon icon;

        Kind(String name, WaypointIcon icon) {
            this.name = name;
            this.icon = icon;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        public Component getTranslatedName() {
            return Component.translatable("terracore.waypoint.kind." + this.name);
        }
    }
}
