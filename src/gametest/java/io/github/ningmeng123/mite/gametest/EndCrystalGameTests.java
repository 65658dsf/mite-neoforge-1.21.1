package io.github.ningmeng123.mite.gametest;

import io.github.ningmeng123.mite.registry.MiteTools;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the crystal's actual damage and explosion handling. @author NingMeng123 */
@GameTestHolder("mite_gameplay")
@PrefixGameTestTemplate(false)
public final class EndCrystalGameTests {
    @GameTest(template = "empty")
    public static void crystalsRequireDirectPickaxeStrikes(GameTestHelper helper) {
        var level = helper.getLevel();
        var sources = level.damageSources();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var pos = helper.absolutePos(new BlockPos(2, 40, 2));
        player.moveTo(pos.getX() + .5D, pos.getY(), pos.getZ() - 1D);
        var crystal = new EndCrystal(level, pos.getX(), pos.getY(), pos.getZ());
        var neighbor = new EndCrystal(level, pos.getX() + 1, pos.getY(), pos.getZ());
        level.addFreshEntity(crystal);
        level.addFreshEntity(neighbor);
        try {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(MiteTools.get("vibranium_pickaxe")));
            for (var item : List.of(Items.AIR, MiteTools.get("mithril_pickaxe"),
                    MiteTools.get("adamantium_sword"), MiteTools.get("vibranium_war_hammer"))) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                helper.assertFalse(crystal.hurt(sources.playerAttack(player), 100F), "Rejected main-hand tool: " + item);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MiteTools.get("adamantium_pickaxe")));
            var arrow = EntityType.ARROW.create(level);
            helper.assertFalse(crystal.hurt(sources.arrow(arrow, player), 100F), "Arrows cannot use the held pickaxe's tier");
            helper.assertFalse(crystal.hurt(sources.explosion(null, player), 100F), "Player-owned explosions cannot bypass the rule");
            helper.assertFalse(crystal.hurt(sources.onFire(), 100F), "Environmental damage cannot break the crystal");
            player.attack(crystal);
            helper.assertTrue(crystal.isRemoved(), "An in-range adamantium pickaxe strike breaks the crystal");
            helper.assertTrue(neighbor.isAlive(), "The explosion does not break the neighboring crystal");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MiteTools.get("vibranium_pickaxe")));
            player.attack(neighbor);
            helper.assertTrue(neighbor.isRemoved(), "Vibranium also breaks a crystal");
        } finally {
            crystal.discard();
            neighbor.discard();
        }
        helper.succeed();
    }
}
