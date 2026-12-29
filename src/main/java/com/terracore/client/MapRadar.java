package com.terracore.client;

import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import com.terracore.config.section.MinimapConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Criaturas perto do jogador que o minimapa mostra. A lista é refeita algumas vezes por segundo; as posições, a cada quadro. */
final class MapRadar {
    private static final int INTERVAL_TICKS = 5;

    private static List<Blip> blips = List.of();

    private MapRadar() {
    }

    enum Kind {
        PLAYER(0xFFFFFF),
        PET(0x58E070),
        HOSTILE(0xF05048),
        PASSIVE(0xF0D060);

        private final int color;

        Kind(int color) {
            this.color = color;
        }

        int color() {
            return this.color;
        }
    }

    record Blip(Entity entity, Kind kind) {
    }

    static List<Blip> blips() {
        return blips;
    }

    static void clear() {
        blips = List.of();
    }

    static void tick(ClientLevel level, LocalPlayer player) {
        if (level.getGameTime() % INTERVAL_TICKS != 0) {
            return;
        }
        double radius = AtlasClient.canUseMap() ? ServerConfig.INSTANCE.atlas.entityRadius.getAsDouble() : 0;
        if (radius == 0) {
            blips = List.of();
            return;
        }
        MinimapConfig config = ClientConfig.INSTANCE.minimap;
        List<Blip> found = new ArrayList<>();
        for (Entity entity : level.getEntities(player, AABB.ofSize(player.position(), 2 * radius, 2 * radius, 2 * radius))) {
            @Nullable Kind kind = kindOf(entity, player);
            if (kind != null && isShown(config, kind) && !entity.isInvisibleTo(player)) {
                found.add(new Blip(entity, kind));
            }
        }
        blips = found;
    }

    private static boolean isShown(MinimapConfig config, Kind kind) {
        return switch (kind) {
            case PLAYER -> config.showPlayers.getAsBoolean();
            case PET -> config.showPets.getAsBoolean();
            case HOSTILE -> config.showHostile.getAsBoolean();
            case PASSIVE -> config.showPassive.getAsBoolean();
        };
    }

    /** Nulo para o que não é criatura e para quem está agachado, que se esconde como na plaqueta de nome. */
    private static @Nullable Kind kindOf(Entity entity, LocalPlayer player) {
        return switch (entity) {
            case Player other -> other.isDiscrete() ? null : Kind.PLAYER;
            case TamableAnimal pet when pet.isOwnedBy(player) -> Kind.PET;
            // O dono de um cavalo só o servidor sabe.
            case AbstractHorse horse when horse.isTamed() -> Kind.PET;
            case Enemy enemy -> Kind.HOSTILE;
            case Mob mob -> Kind.PASSIVE;
            default -> null;
        };
    }
}
