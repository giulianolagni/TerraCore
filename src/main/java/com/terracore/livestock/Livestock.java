package com.terracore.livestock;

import com.mojang.serialization.Codec;
import com.terracore.TerraCore;
import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.core.HeatZones;
import com.terracore.shelter.ShelterState;
import com.terracore.shelter.Shelters;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/** API do módulo de rebanho: quem sente o frio, quem está estressado e quem comeu. */
public final class Livestock {
    /** Animais de criação que sofrem com o inverno e comem nos cochos. */
    public static final TagKey<EntityType<?>> LIVESTOCK = TagKey.create(Registries.ENTITY_TYPE, TerraCore.id("livestock"));

    static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, TerraCore.MOD_ID);

    /** O cliente também precisa saber, para não encher o balde de quem não dá leite. É recalculado quando o animal carrega. */
    private static final Supplier<AttachmentType<Boolean>> COLD_STRESS = ATTACHMENT_TYPES.register("cold_stress",
            () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());
    /** Tempo de jogo até quando o animal está alimentado. */
    private static final Supplier<AttachmentType<Long>> FED_UNTIL = ATTACHMENT_TYPES.register("fed_until",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("time")).build());

    private Livestock() {
    }

    public static boolean isStressed(Entity animal) {
        return animal.getExistingData(COLD_STRESS).orElse(false);
    }

    /** Se comeu em um cocho há pouco tempo. */
    public static boolean isFed(Animal animal) {
        return animal.level().getGameTime() < animal.getExistingData(FED_UNTIL).orElse(0L);
    }

    /** Alimenta o animal, que se recupera na hora se já estiver abrigado. */
    static void feed(ServerLevel level, Animal animal) {
        double consumption = ServerConfig.INSTANCE.livestock.hayConsumptionMultiplier.getAsDouble();
        animal.setData(FED_UNTIL, level.getGameTime() + ColdStress.mealTicks(consumption));
        update(level, animal);
    }

    /** Reavalia o estresse do animal onde ele está. */
    public static void update(ServerLevel level, Animal animal) {
        boolean stressed = isStressed(animal);
        boolean harsh = suffersFromCold(level, animal.blockPosition());
        // Fora do inverno rigoroso nem é preciso procurar um celeiro em volta.
        boolean sheltered = harsh && isSheltered(level, animal, !stressed);
        boolean next = ColdStress.next(stressed, harsh, sheltered, isFed(animal));
        if (next && !stressed) {
            animal.setData(COLD_STRESS, true);
        } else if (!next && stressed) {
            animal.removeData(COLD_STRESS);
        }
    }

    /** Se o inverno está rigoroso no lugar, sem um radiador que o aqueça. Biomas áridos não têm neve nem nevasca. */
    static boolean suffersFromCold(Level level, BlockPos pos) {
        var config = ServerConfig.INSTANCE.livestock;
        return config.isEnabled() && config.coldStressEnabled.getAsBoolean() && Climate.isHarshWinter(level, pos)
                && level.getBiome(pos).value().hasPrecipitation() && !HeatZones.preventsFreezing(level, pos);
    }

    /** Sem o módulo de abrigo, basta um teto. */
    private static boolean isSheltered(ServerLevel level, Animal animal, boolean last) {
        BlockPos pos = animal.blockPosition();
        if (Climate.isUnderOpenSky(level, pos)) {
            return false;
        }
        if (!ServerConfig.INSTANCE.shelter.isEnabled()) {
            return true;
        }
        @Nullable ShelterState shelter = Shelters.at(level, pos);
        return shelter == null ? last : shelter.enclosed();
    }
}
