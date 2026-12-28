package com.terracore.core;

import com.terracore.TerraCore;
import java.util.Collection;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sons do ambiente, sintetizados por {@code tools/generate_sounds.py}. */
public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, TerraCore.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SUMMER_CICADAS = ambient("summer_cicadas");
    public static final DeferredHolder<SoundEvent, SoundEvent> SUMMER_CRICKETS = ambient("summer_crickets");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPRING_BIRDS = ambient("spring_birds");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINTER_ICE = ambient("winter_ice");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOWLING_WIND = ambient("howling_wind");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> ambient(String name) {
        return SOUNDS.register("ambient." + name, SoundEvent::createVariableRangeEvent);
    }

    public static Collection<DeferredHolder<SoundEvent, ? extends SoundEvent>> all() {
        return SOUNDS.getEntries();
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
