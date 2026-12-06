package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Five seconds counted from the first visible gameplay frame. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public final class NewWorldDifficultyOverlay {
    private static final Component TITLE = Component.translatable("message.mite.new_world_difficulty.title");
    private static final Component BODY = Component.translatable("message.mite.new_world_difficulty.body");
    private static long expiresAt;
    private static boolean pending;

    private NewWorldDifficultyOverlay() {}

    public static void show() { pending = true; }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = false;
        expiresAt = 0;
    }

    @EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Layers {
        @SubscribeEvent
        public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Mite.MOD_ID, "new_world_difficulty"),
                    NewWorldDifficultyOverlay::render);
        }
    }

    private static void render(GuiGraphics graphics, DeltaTracker ticks) {
        if (!pending && expiresAt == 0) return;
        var client = Minecraft.getInstance();
        if (client.player == null || client.screen != null || client.getOverlay() != null || client.options.hideGui) return;
        long now = Util.getMillis();
        if (pending) {
            pending = false;
            expiresAt = now + 5_000;
        }
        if (now >= expiresAt) {
            expiresAt = 0;
            return;
        }
        var font = client.font;
        int width = Math.min(280, graphics.guiWidth() - 24);
        var lines = font.split(BODY, width - 20);
        int height = 20 + (lines.size() + 1) * font.lineHeight;
        int center = graphics.guiWidth() / 2;
        int top = (graphics.guiHeight() - height) / 2;
        graphics.fill(center - width / 2, top, center + width / 2, top + height, 0xE0101010);
        graphics.drawCenteredString(font, TITLE, center, top + 7, 0xFFE9B95B);
        int y = top + 13 + font.lineHeight;
        for (var line : lines) {
            graphics.drawCenteredString(font, line, center, y, 0xFFFFFFFF);
            y += font.lineHeight;
        }
    }
}
