package com.terracore.gametest;

import com.terracore.almanac.AlmanacModule;
import com.terracore.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Entrega do almanaque. O mod de testes desliga a opção para que os outros jogadores de teste comecem de mãos vazias. */
@ForEachTest(idPrefix = "almanac_", groups = "almanac")
public final class AlmanacGameTests {
    private static final BlockPos FLOOR = new BlockPos(2, 1, 2);

    private AlmanacGameTests() {
    }

    private static int almanacs(Player player) {
        return player.getInventory().countItem(AlmanacModule.ALMANAC.get());
    }

    @GameTest(batch = "almanac")
    @EmptyTemplate("5x5x5")
    @TestHolder(description = "Quem entra pela primeira vez recebe um só almanaque, mesmo depois de morrer, e a config desliga a entrega")
    static void givenOnce(DynamicTest test) {
        test.onGameTest(helper -> {
            var option = ServerConfig.INSTANCE.season.giveAlmanacOnFirstJoin;
            try {
                option.set(false);
                GameTestPlayer unlucky = TestPlayers.survivalAt(helper, FLOOR);
                helper.assertValueEqual(almanacs(unlucky), 0, "almanaques com a opção desligada");

                option.set(true);
                GameTestPlayer player = TestPlayers.survivalAt(helper, FLOOR);
                helper.assertValueEqual(almanacs(player), 1, "almanaques ao entrar");
                player.getInventory().clearContent();
                helper.assertFalse(AlmanacModule.giveOnce(player), "entregou duas vezes");
                helper.assertValueEqual(almanacs(player), 0, "almanaques ao entrar de novo");

                option.set(false);
                GameTestPlayer respawned = TestPlayers.survivalAt(helper, FLOOR);
                option.set(true);
                respawned.restoreFrom(player, false);
                helper.assertFalse(AlmanacModule.giveOnce(respawned), "entregou de novo depois da morte");
            } finally {
                option.set(false);
            }
            helper.succeed();
        });
    }

    @GameTest(batch = "almanac")
    @EmptyTemplate("5x5x5")
    @TestHolder(description = "Com o inventário cheio, o almanaque cai no chão em vez de sumir")
    static void fullInventory(DynamicTest test) {
        test.onGameTest(helper -> {
            var option = ServerConfig.INSTANCE.season.giveAlmanacOnFirstJoin;
            GameTestPlayer player = TestPlayers.survivalAt(helper, FLOOR);
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.STICK, 64));
            }
            option.set(true);
            try {
                helper.assertTrue(AlmanacModule.giveOnce(player), "não entregou");
            } finally {
                option.set(false);
            }
            helper.assertValueEqual(almanacs(player), 0, "almanaques no inventário cheio");
            helper.assertEntityPresent(EntityTypes.ITEM);
            helper.succeed();
        });
    }
}
