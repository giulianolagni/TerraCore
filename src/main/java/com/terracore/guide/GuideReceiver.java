package com.terracore.guide;

import java.io.ByteArrayOutputStream;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;

/** Junta os pedaços do índice, que chegam em ordem. O primeiro pedaço descarta o que tiver ficado pela metade. */
public final class GuideReceiver {
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private int expected;

    /** Devolve o índice quando chega o último pedaço. */
    public Optional<GuideIndex> accept(RecipeIndexPayload payload, RegistryAccess registries) {
        if (payload.part() == 0) {
            this.clear();
        }
        if (payload.part() != this.expected) {
            return Optional.empty();
        }
        this.bytes.writeBytes(payload.data());
        this.expected++;
        if (this.expected < payload.total()) {
            return Optional.empty();
        }
        GuideIndex index = new GuideIndex(GuideCodec.decode(registries, this.bytes.toByteArray()));
        this.clear();
        return Optional.of(index);
    }

    public void clear() {
        this.bytes.reset();
        this.expected = 0;
    }
}
