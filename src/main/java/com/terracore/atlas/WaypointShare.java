package com.terracore.atlas;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringUtil;
import org.jspecify.annotations.Nullable;

/**
 * Marcador em uma linha de texto, a forma em que ele viaja no botão do chat:
 * {@code <ícone> <cor> <dimensão> <x> <y> <z> [nome]}. O texto vem de outro jogador, então tudo é conferido na leitura.
 */
public record WaypointShare(String name, WaypointIcon icon, int color, GlobalPos location) {
    public static final int MAX_NAME_LENGTH = 32;
    /** Comando do cliente que guarda um marcador recebido. */
    public static final String COMMAND = TerraCore.MOD_ID + "_waypoint";

    private static final int MAX_TOKEN_LENGTH = 512;
    private static final int MAX_HORIZONTAL = 30_000_000;
    private static final int MAX_VERTICAL = 2048;
    private static final int FIELDS = 6;

    static final StreamCodec<ByteBuf, WaypointShare> STREAM_CODEC = ByteBufCodecs.stringUtf8(MAX_TOKEN_LENGTH).map(
            token -> parse(token).orElseThrow(() -> new IllegalArgumentException("Invalid shared waypoint")), WaypointShare::token);

    public WaypointShare {
        name = cleanName(name);
        color &= 0xFFFFFF;
    }

    public static WaypointShare of(Waypoint waypoint) {
        return new WaypointShare(waypoint.name(), waypoint.icon(), waypoint.color(), waypoint.location());
    }

    /** Sem quebras de linha, caracteres de controle nem códigos de cor, e com no máximo {@link #MAX_NAME_LENGTH} letras. */
    public static String cleanName(String name) {
        String clean = StringUtil.filterText(name).strip();
        if (clean.length() > MAX_NAME_LENGTH) {
            int end = Character.isHighSurrogate(clean.charAt(MAX_NAME_LENGTH - 1)) ? MAX_NAME_LENGTH - 1 : MAX_NAME_LENGTH;
            clean = clean.substring(0, end).strip();
        }
        return clean;
    }

    public static Optional<WaypointShare> parse(String token) {
        String[] fields = token.strip().split(" ", FIELDS + 1);
        if (fields.length < FIELDS || !fields[1].matches("[0-9a-fA-F]{6}")) {
            return Optional.empty();
        }
        Optional<WaypointIcon> icon = WaypointIcon.byName(fields[0]);
        @Nullable Identifier dimension = Identifier.tryParse(fields[2]);
        if (icon.isEmpty() || dimension == null) {
            return Optional.empty();
        }
        try {
            BlockPos pos = new BlockPos(Integer.parseInt(fields[3]), Integer.parseInt(fields[4]), Integer.parseInt(fields[5]));
            GlobalPos location = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimension), pos);
            return isInBounds(pos)
                    ? Optional.of(new WaypointShare(fields.length > FIELDS ? fields[FIELDS] : "", icon.get(), HexFormat.fromHexDigits(fields[1]), location))
                    : Optional.empty();
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    /** Se um marcador pode estar neste lugar, dentro dos limites que o jogo aceita. */
    public static boolean isInBounds(BlockPos pos) {
        return pos.getX() >= -MAX_HORIZONTAL && pos.getX() <= MAX_HORIZONTAL && pos.getZ() >= -MAX_HORIZONTAL && pos.getZ() <= MAX_HORIZONTAL
                && pos.getY() >= -MAX_VERTICAL && pos.getY() <= MAX_VERTICAL;
    }

    public String token() {
        BlockPos pos = this.location.pos();
        return String.format(Locale.ROOT, "%s %06x %s %d %d %d %s", this.icon.getSerializedName(), this.color,
                this.location.dimension().identifier(), pos.getX(), pos.getY(), pos.getZ(), this.name).strip();
    }

    public Waypoint toWaypoint() {
        return Waypoint.custom(this.name, this.icon, this.color, this.location);
    }
}
