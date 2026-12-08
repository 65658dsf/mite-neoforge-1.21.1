package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.combat.SpearCombat;
import io.github.ningmeng123.mite.item.SpearItem;
import io.github.ningmeng123.mite.network.SpearJabPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Jab on the attack key even when the crosshair is on a block or empty air. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public final class SpearInput {
    private static boolean attackHeld;
    private SpearInput() {}
    @SubscribeEvent public static void release(ClientTickEvent.Pre event) {
        if (!Minecraft.getInstance().options.keyAttack.isDown()) attackHeld = false;
    }
    @SubscribeEvent public static void jab(InputEvent.InteractionKeyMappingTriggered event) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (!event.isAttack() || player == null || client.getConnection() == null || player.isSpectator()
                || !(player.getMainHandItem().getItem() instanceof SpearItem)) return;
        event.setCanceled(true);
        // NeoForge also fires this input event every tick while attack is held over a block.
        boolean ready = !attackHeld && SpearCombat.beginJab(player);
        attackHeld = true;
        event.setSwingHand(ready);
        if (ready) {
            client.getConnection().send(new ServerboundSetCarriedItemPacket(player.getInventory().selected));
            PacketDistributor.sendToServer(SpearJabPayload.INSTANCE);
        }
    }
}
