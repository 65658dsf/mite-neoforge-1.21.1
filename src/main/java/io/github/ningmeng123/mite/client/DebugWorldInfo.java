package io.github.ningmeng123.mite.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** World rows on the compact F3 overlay. @author NingMeng123 */
public final class DebugWorldInfo {
    private DebugWorldInfo() {}

    public static void draw(Minecraft client, GuiGraphics graphics) {
        var camera = client.getCameraEntity();
        if (camera != null && !client.showOnlyReducedInfo()) {
            graphics.drawString(client.font, String.format(Locale.ROOT, "XYZ: %.3f / %.5f / %.3f",
                    camera.getX(), camera.getY(), camera.getZ()), 2, 42, 0xE0E0E0, true);
        }
    }
}
