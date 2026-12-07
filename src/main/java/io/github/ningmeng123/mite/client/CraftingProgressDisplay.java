package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.crafting.TimedCraftingRules;
import io.github.ningmeng123.mite.network.CraftingProgressPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jetbrains.annotations.Nullable;

/** Interpolates one server update interval using the client's fractional game tick. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public record CraftingProgressDisplay(AbstractContainerMenu menu, CraftingProgressPayload state, double receivedTick, double startProgress) {
    @Nullable private static CraftingProgressDisplay current;

    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        current = null;
    }

    public static void receive(CraftingProgressPayload update) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        var menu = client.player.containerMenu;
        if (menu.containerId != update.containerId()) return;
        if (!update.active() || update.period() <= 0) {
            current = null;
            return;
        }
        double tick = clientTick();
        double start = update.progress();
        if (current != null && current.menu == menu && current.state.period() == update.period()
                && !update.hungry() && !current.state.hungry() && update.progress() > current.state.progress()) {
            start = Math.clamp(current.progressAt(tick), start - 1, start + 1);
        }
        current = new CraftingProgressDisplay(menu, update, tick, start);
    }

    @Nullable static CraftingProgressDisplay forMenu(AbstractContainerMenu menu) {
        return current != null && current.menu == menu && clientTick() - current.receivedTick <= 40 ? current : null;
    }

    private static double clientTick() {
        var client = Minecraft.getInstance();
        return client.level.getGameTime() + (double) client.getTimer().getGameTimeDeltaPartialTick(false);
    }

    double fraction() {
        return progressAt(clientTick()) / state.period();
    }

    private double progressAt(double tick) {
        return TimedCraftingRules.displayedProgress(state.progress(), state.period(), state.hungry(), startProgress, tick - receivedTick);
    }
}
