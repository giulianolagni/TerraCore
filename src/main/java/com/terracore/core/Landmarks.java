package com.terracore.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * Onde cada jogador deixou o que é dele: a tenda armada e o trenó estacionado. Vale para o mundo inteiro e continua certo
 * com o chunk descarregado, que é quando interessa saber.
 *
 * <p>Os módulos donos das coisas escrevem aqui e o atlas lê, então nenhum deles depende do outro. Guarda também o
 * identificador do mundo, com o qual o cliente separa os mapas de cada um.
 */
public final class Landmarks extends SavedData {
    static final Codec<Landmarks> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("world_id").forGetter(data -> data.worldId),
            Landmark.CODEC.listOf().fieldOf("landmarks").forGetter(data -> List.copyOf(data.landmarks.values()))
    ).apply(instance, Landmarks::new));

    private static final SavedDataType<Landmarks> TYPE = new SavedDataType<>(TerraCore.id("landmarks"), Landmarks::new, CODEC);

    private final UUID worldId;
    private final Map<UUID, Landmark> landmarks = new LinkedHashMap<>();
    /** Jogadores cuja lista mudou desde a última leitura de {@link #drainChanges}. Não é gravado. */
    private final Set<UUID> changedOwners = new HashSet<>();

    Landmarks() {
        this(UUID.randomUUID(), List.of());
        this.setDirty();
    }

    private Landmarks(UUID worldId, List<Landmark> landmarks) {
        this.worldId = worldId;
        landmarks.forEach(landmark -> this.landmarks.put(landmark.id, landmark));
    }

    public static Landmarks get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public UUID worldId() {
        return this.worldId;
    }

    /** Lugares de um jogador, na ordem em que foram marcados. */
    public List<Landmark> of(UUID owner) {
        return this.landmarks.values().stream().filter(landmark -> landmark.owner.equals(owner)).toList();
    }

    /** Marca um lugar ou o troca de posição e de dono. */
    public void put(Landmark landmark) {
        @Nullable Landmark previous = this.landmarks.put(landmark.id, landmark);
        if (!landmark.equals(previous)) {
            if (previous != null) {
                this.changedOwners.add(previous.owner);
            }
            this.changedOwners.add(landmark.owner);
            this.setDirty();
        }
    }

    public void remove(UUID id) {
        @Nullable Landmark removed = this.landmarks.remove(id);
        if (removed != null) {
            this.changedOwners.add(removed.owner);
            this.setDirty();
        }
    }

    /** Atualiza a posição de algo já marcado. O que não está marcado continua assim. */
    public void move(UUID id, GlobalPos pos) {
        @Nullable Landmark landmark = this.landmarks.get(id);
        if (landmark != null) {
            this.put(new Landmark(id, landmark.owner, landmark.kind, pos));
        }
    }

    /** Devolve e esquece os jogadores cuja lista mudou. */
    public Set<UUID> drainChanges() {
        if (this.changedOwners.isEmpty()) {
            return Set.of();
        }
        Set<UUID> changed = Set.copyOf(this.changedOwners);
        this.changedOwners.clear();
        return changed;
    }

    /** Marca a tenda com a porta em {@code door}. */
    public static void tentPitched(ServerLevel level, BlockPos door, UUID owner) {
        GlobalPos pos = GlobalPos.of(level.dimension(), door.immutable());
        get(level.getServer()).put(new Landmark(idAt(pos), owner, Kind.TENT, pos));
    }

    public static void tentStruck(ServerLevel level, BlockPos door) {
        get(level.getServer()).remove(idAt(GlobalPos.of(level.dimension(), door.immutable())));
    }

    /** Uma tenda não tem identificador próprio; armada de novo no mesmo lugar, ela conta como a mesma. */
    static UUID idAt(GlobalPos pos) {
        return UUID.nameUUIDFromBytes((pos.dimension().identifier() + "@" + pos.pos().asLong()).getBytes(StandardCharsets.UTF_8));
    }

    /** O que está marcado. O número na rede é o ordinal e o nome vai para o mundo salvo. */
    public enum Kind implements StringRepresentable {
        TENT("tent"),
        SLED("sled");

        static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        static final StreamCodec<ByteBuf, Kind> STREAM_CODEC =
                ByteBufCodecs.idMapper(ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), Kind::ordinal);

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /** Um lugar marcado e o jogador a quem ele interessa. */
    public record Landmark(UUID id, UUID owner, Kind kind, GlobalPos pos) {
        static final Codec<Landmark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Landmark::id),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Landmark::owner),
                Kind.CODEC.fieldOf("kind").forGetter(Landmark::kind),
                GlobalPos.CODEC.fieldOf("pos").forGetter(Landmark::pos)
        ).apply(instance, Landmark::new));

        public static final StreamCodec<ByteBuf, Landmark> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Landmark::id,
                UUIDUtil.STREAM_CODEC, Landmark::owner,
                Kind.STREAM_CODEC, Landmark::kind,
                GlobalPos.STREAM_CODEC, Landmark::pos,
                Landmark::new);
    }
}
