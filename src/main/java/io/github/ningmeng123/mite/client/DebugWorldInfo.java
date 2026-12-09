package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.network.WeatherForecastPayload;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** World rows on the compact F3 overlay. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT)
public final class DebugWorldInfo {
    private DebugWorldInfo() {}

    public static void draw(Minecraft client, GuiGraphics graphics, long dayTime) {
        int y = 42;
        var camera = client.getCameraEntity();
        if (camera != null && !client.showOnlyReducedInfo()) {
            var pos = camera.blockPosition();
            graphics.drawString(client.font, "X: " + pos.getX() + " Y: " + pos.getY() + " Z: " + pos.getZ(),
                    2, y, 0xE0E0E0, true);
            y += 10;
        }
        var packet = WeatherForecastPayload.latest();
        if (client.level.dimension() != Level.OVERWORLD || packet == null) return;
        var forecast = packet.forecast();
        if (forecast.thunderEnd() != 0) {
            graphics.drawString(client.font, weatherDuration("thunder", forecast.thunderEnd(), dayTime, packet.clockRunning()),
                    2, y, 0xE0E0E0, true);
            y += 10;
        }
        if (forecast.rainEnd() != 0 && forecast.rainEnd() != forecast.thunderEnd()) {
            graphics.drawString(client.font, weatherDuration("rain", forecast.rainEnd(), dayTime, packet.clockRunning()),
                    2, y, 0xE0E0E0, true);
            y += 10;
        }
        String tomorrow = forecast.tomorrow().name().toLowerCase(Locale.ROOT);
        graphics.drawString(client.font, Component.translatable("gui.mite.weather.tomorrow." + tomorrow),
                2, y, 0xE0E0E0, true);
    }

    private static Component weatherDuration(String kind, long end, long now, boolean clockRunning) {
        var weather = Component.translatable("gui.mite.weather." + kind);
        if (end < 0 || !clockRunning) return Component.translatable("gui.mite.weather.ongoing", weather);
        long seconds = Math.max(0, (end - now + 19) / 20);
        return Component.translatable("gui.mite.weather.remaining", weather, seconds / 60, seconds % 60);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        WeatherForecastPayload.clearClientState();
    }
}
