package io.github.ningmeng123.mite.gametest.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.impl.IAnimatedPlayer;
import io.github.ningmeng123.mite.client.BetterCombatPlayerAnimationState;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import net.bettercombat.client.BetterCombatClientMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/** Compare real attack-key swings across the synchronized combat toggle. @author NingMeng123 */
final class PunchyCombatSwingAudit {
    enum Swing { BETTER_COMBAT, VANILLA, RESTORED }

    private static Method visualEpoch, handBlacklisted;
    private static long before;
    private static int tick, nativeFrames;
    private static ItemStack previousOffhand;
    private static HumanoidArm previousArm;
    private static float previousPitch;
    private static boolean previousShowArms;
    private static int[] idleSky;

    private PunchyCombatSwingAudit() {}

    static boolean swing(Minecraft mc, JsonObject report, Swing swing) throws ReflectiveOperationException {
        var player = mc.player;
        boolean vanilla = swing == Swing.VANILLA;
        if (++tick == 1) {
            visualEpoch = Class.forName("punchy.client.state.AttackActionTracker").getMethod("peekVisualEpoch");
            handBlacklisted = Class.forName("punchy.config.PunchyConfig")
                    .getMethod("isHandBlacklisted", Player.class, InteractionHand.class);
            previousOffhand = player.getOffhandItem();
            previousArm = player.getMainArm();
            previousPitch = player.getXRot();
            previousShowArms = BetterCombatClientMod.config.isShowingArmsInFirstPerson;
            if (swing == Swing.RESTORED) {
                player.setMainArm(previousArm.getOpposite());
                BetterCombatClientMod.config.isShowingArmsInFirstPerson = !previousShowArms;
            }
            var lantern = ModList.get().isLoaded("modern_ite")
                    ? BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("modern_ite:dynamic_core_vibranium")).orElseThrow()
                    : Items.LANTERN;
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(lantern));
            // Equip the disposable creative player on the integrated server before the real attack packet arrives.
            mc.gameMode.handleCreativeModeItemAdd(player.getMainHandItem(), 36 + player.getInventory().selected);
            mc.gameMode.handleCreativeModeItemAdd(player.getOffhandItem(), 45);
            report.addProperty("attack_offhand", BuiltInRegistries.ITEM.getKey(lantern).toString());
            player.setXRot(-10F);
            player.xRotO = -10F;
        }
        if (tick < 40) return false;
        if (tick == 40) {
            if ((boolean) handBlacklisted.invoke(null, player, InteractionHand.MAIN_HAND))
                throw new AssertionError("Punchy must own the idle sword hand");
            before = (long) visualEpoch.invoke(null);
            if (!vanilla) idleSky = screenshot(mc, swing, "idle");
            KeyMapping.click(mc.options.keyAttack.getKey());
            mc.options.keyAttack.setDown(true);
            report.addProperty("damage_or_attack_packets_sent", true);
            return false;
        }
        mc.options.keyAttack.setDown(false);
        boolean active = BetterCombatPlayerAnimationState.active(player);
        boolean punchyPlayed = (long) visualEpoch.invoke(null) != before;
        if (vanilla && active || !vanilla && punchyPlayed)
            throw new AssertionError("The other combat mode played a second attack");
        if (active) {
            if (!((boolean) handBlacklisted.invoke(null, player, InteractionHand.MAIN_HAND)
                    && (boolean) handBlacklisted.invoke(null, player, InteractionHand.OFF_HAND)))
                throw new AssertionError("Punchy must yield both hands during the attack");
            var animator = ((IAnimatedPlayer) player).playerAnimator_getAnimation();
            // The layer can still be fading after Player Animator has released its camera pass.
            if (animator.getFirstPersonMode() == FirstPersonMode.THIRD_PERSON_MODEL && ++nativeFrames == 4) {
                int[] attackSky = screenshot(mc, swing, "attack");
                int clear = 0;
                for (int i = 0; i < idleSky.length; i++) {
                    int a = idleSky[i], b = attackSky[i];
                    int difference = Math.abs((a & 255) - (b & 255))
                            + Math.abs((a >> 8 & 255) - (b >> 8 & 255))
                            + Math.abs((a >> 16 & 255) - (b >> 16 & 255));
                    if (difference < 60) clear++;
                }
                report.addProperty(swing.name() + "_open_sky_fraction", (double) clear / idleSky.length);
                if (clear < idleSky.length / 2) throw new AssertionError("Player geometry obscures the sky during the swing");
            }
        }
        if (tick >= 100) {
            if (vanilla ? !punchyPlayed : active || nativeFrames < 4)
                throw new AssertionError("Expected attack and recovery were not observed, vanilla=" + vanilla);
            if ((boolean) handBlacklisted.invoke(null, player, InteractionHand.MAIN_HAND))
                throw new AssertionError("Recovery did not return the sword hand to Punchy");
            report.addProperty(swing.name() + "_attack_and_recovery", true);
            player.setItemInHand(InteractionHand.OFF_HAND, previousOffhand);
            mc.gameMode.handleCreativeModeItemAdd(previousOffhand, 45);
            player.setMainArm(previousArm);
            player.setXRot(previousPitch);
            player.xRotO = previousPitch;
            BetterCombatClientMod.config.isShowingArmsInFirstPerson = previousShowArms;
            tick = nativeFrames = 0;
            return true;
        }
        return false;
    }

    private static int[] screenshot(Minecraft mc, Swing swing, String phase) {
        String prefix = swing == Swing.RESTORED ? "lantern-switched-back-" : "lantern-";
        Path file = Path.of(System.getProperty("mite.betterCombatPlayerReachAuditOutput")).resolveSibling(prefix + phase + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(file.toAbsolutePath().getParent());
            image.writeToFile(file);
            // The camera faces the horizon of a flat world. Sample above the crosshair, clear of the HUD.
            int[] sky = new int[16 * 8];
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 16; x++) {
                    sky[16 * y + x] = image.getPixelRGBA(image.getWidth() * (8 + x) / 32, image.getHeight() * (4 + y) / 32);
                }
            }
            return sky;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
