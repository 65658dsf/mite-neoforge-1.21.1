package io.github.ningmeng123.mite.client;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.crafting.FletchingMenu;
import io.github.ningmeng123.mite.network.CraftingProgressPayload;
import io.github.ningmeng123.mite.registry.MiteFletchingTables;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** A compact bench with labelled input wells and a separate arrow result. @author NingMeng123 */
@EventBusSubscriber(modid = Mite.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class FletchingScreen extends AbstractContainerScreen<FletchingMenu> {
    private static final int TEXT = 0xFF49372A;

    public FletchingScreen(FletchingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 181;
        inventoryLabelY = 89;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(MiteFletchingTables.MENU.get(), FletchingScreen::new);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF382B23);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF9F805F);
        graphics.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xFFE4D6BE);
        graphics.fill(x + 8, y + 19, x + 168, y + 84, 0xFFC1A688);
        graphics.fill(x + 9, y + 20, x + 167, y + 83, 0xFFD7C4A8);

        for (int i = FletchingMenu.HEAD_SLOT; i < menu.slots.size(); i++) {
            var slot = menu.getSlot(i);
            drawWell(graphics, x + slot.x - 1, y + slot.y - 1, 18, 0xFFAE9A83);
        }
        var result = menu.getSlot(FletchingMenu.RESULT_SLOT);
        drawWell(graphics, x + result.x - 5, y + result.y - 5, 26, 0xFF9A927D);
        drawArrow(graphics, x + 99, y + 48);

        var progress = progress();
        if (progress != null) {
            int filled = Math.clamp((int)(48L * progress.progress() / progress.period()), 0, 48);
            graphics.fill(x + 113, y + 66, x + 163, y + 70, 0xFF75614E);
            graphics.fill(x + 114, y + 67, x + 114 + filled, y + 69, progress.hungry() ? 0xFFE9A564 : 0xFFC9DD94);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        drawIngredientLabel(graphics, FletchingMenu.HEAD_SLOT, "head");
        drawIngredientLabel(graphics, FletchingMenu.SHAFT_SLOT, "shaft");
        drawIngredientLabel(graphics, FletchingMenu.FEATHER_SLOT, "feather");
        var progress = progress();
        if (progress != null) {
            int percent = Math.clamp((int)(100L * progress.progress() / progress.period()), 0, 100);
            Component label = progress.hungry() ? Component.translatable("screen.mite.fletching.hungry")
                    : Component.literal(percent + "%");
            graphics.drawCenteredString(font, label, 138, 73, TEXT);
        }
    }

    private void drawIngredientLabel(GuiGraphics graphics, int slot, String name) {
        var input = menu.getSlot(slot);
        graphics.drawString(font, Component.translatable("screen.mite.fletching." + name), input.x + 22, input.y + 4, TEXT, false);
    }

    private CraftingProgressPayload progress() {
        var progress = CraftingProgressPayload.latest();
        return progress != null && progress.containerId() == menu.containerId && progress.active() && progress.period() > 0
                && System.nanoTime() - CraftingProgressPayload.receivedAt() <= 2_000_000_000L ? progress : null;
    }

    private static void drawWell(GuiGraphics graphics, int x, int y, int size, int background) {
        graphics.fill(x, y, x + size, y + size, 0xFF776451);
        graphics.fill(x + 1, y + 1, x + size, y + size, 0xFFF5E8D1);
        graphics.fill(x + 1, y + 1, x + size - 1, y + size - 1, background);
    }

    private static void drawArrow(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y - 1, x + 14, y + 2, 0xFF876D55);
        for (int point = 0; point < 6; point++) {
            graphics.fill(x + 12 + point, y - 5 + point, x + 13 + point, y + 6 - point, 0xFF876D55);
        }
    }
}
