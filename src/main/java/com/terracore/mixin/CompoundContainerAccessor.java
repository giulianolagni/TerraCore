package com.terracore.mixin;

import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Dá acesso às duas metades de um baú duplo, para saber onde cada uma está. */
@Mixin(CompoundContainer.class)
public interface CompoundContainerAccessor {
    @Accessor("container1")
    Container terracore$first();

    @Accessor("container2")
    Container terracore$second();
}
