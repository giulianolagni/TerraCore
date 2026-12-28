package com.terracore.expedition;

import com.terracore.config.ServerConfig;
import java.util.EnumSet;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Mantém o animal atrelado à frente do trenó conduzido por um jogador, em duplas. */
final class PullSledGoal extends Goal {
    private static final double FRONT = 3.5;
    private static final double ROW = 1.75;
    private static final double SIDE = 0.8;
    private static final double SPEED = 1.8;
    private static final double CLOSE_ENOUGH = 0.6;

    private final Mob animal;

    PullSledGoal(Mob animal) {
        this.animal = animal;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    private @Nullable CargoSled sled() {
        return this.animal.getLeashHolder() instanceof CargoSled sled && sled.getControllingPassenger() instanceof Player ? sled : null;
    }

    @Override
    public boolean canUse() {
        return ServerConfig.INSTANCE.expedition.isEnabled() && this.sled() != null && CargoSled.canPull(this.animal)
                && !(this.animal instanceof TamableAnimal pet && pet.isOrderedToSit());
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    /** Vai em linha reta: procurar um caminho a cada passo do trenó custaria caro. */
    @Override
    public void tick() {
        @Nullable CargoSled sled = this.sled();
        if (sled == null) {
            return;
        }
        Vec3 place = place(sled, Math.max(0, sled.team().indexOf(this.animal)));
        this.animal.getNavigation().stop();
        if (place.distanceToSqr(this.animal.position()) > CLOSE_ENOUGH * CLOSE_ENOUGH) {
            this.animal.getMoveControl().setWantedPosition(place.x, place.y, place.z, SPEED);
        }
    }

    private static Vec3 place(CargoSled sled, int index) {
        Vec3 heading = sled.heading();
        double ahead = FRONT + index / 2 * ROW;
        double side = index % 2 == 0 ? SIDE : -SIDE;
        return sled.position().add(heading.x * ahead + heading.z * side, 0, heading.z * ahead - heading.x * side);
    }
}
