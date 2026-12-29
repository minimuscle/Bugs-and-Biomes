package bugsandbiomes.client;

import bugsandbiomes.Breeding;
import bugsandbiomes.screen.TerrariumMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;

import java.util.Locale;

public final class TerrariumScreen extends AbstractContainerScreen<TerrariumMenu> {
    private static final int INK = 0xff383838;

    public TerrariumScreen(TerrariumMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 226;
        inventoryLabelY = 133;
    }

    private void bevel(GuiGraphics graphics, int x, int y, int width, int height, int light, int dark, int middle) {
        graphics.fill(x, y, x + width, y + height, light);
        graphics.fill(x + 1, y + 1, x + width, y + height, dark);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, middle);
    }

    @Override protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        graphics.fill(0, 0, imageWidth, imageHeight, 0xff161616);
        bevel(graphics, 1, 1, imageWidth - 2, imageHeight - 2, -1, 0xff555555, 0xffc6c6c6);
        bevel(graphics, 2, 2, imageWidth - 4, imageHeight - 4, -1, 0xff555555, 0xffc6c6c6);
        for (var slot : menu.slots) bevel(graphics, slot.x - 1, slot.y - 1, 18, 18, INK, -1, 0xff8b8b8b);
        bevel(graphics, 7, 84, 162, 21, 0xff8b8b8b, -1, 0xffbcbcbc);
        graphics.pose().popPose();
    }

    private void center(GuiGraphics graphics, String text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        center(graphics, "Parents", 88, 18, INK);
        center(graphics, "Food", 27, 49, INK);
        center(graphics, "Offspring", 149, 49, INK);
        var species = menu.species();
        var support = menu.support();
        boolean boosted = species != null && support == Breeding.of(species).preferredBlock().asItem();
        int speed = boosted ? 2 : 1;
        int duration = species == null ? 0 : Breeding.duration(species);
        int filled = duration == 0 ? 0 : Math.min(64, 64 * menu.progress() / duration);
        bevel(graphics, 48, 59, 67, 10, INK, -1, 0xff999999);
        graphics.fill(49, 60, 49 + filled, 68, 0xff61a339);
        graphics.fill(49, 60, 49 + filled, 62, 0xff8dcc52);
        for (int i = 0; i < 10; i++) {
            graphics.fill(115 + i, 54 + i, 116 + i, 74 - i, INK);
            if (i < 9) graphics.fill(115 + i, 55 + i, 116 + i, 73 - i, 0xff999999);
        }
        String status;
        boolean wrongFood = menu.wrongFood();
        if (wrongFood) status = "Wrong food";
        else if (menu.getSlot(3).hasItem()) status = "Output full";
        else if (!menu.getSlot(0).hasItem() || !menu.getSlot(1).hasItem()) status = "Add a pair";
        else if (menu.powered()) status = "Paused";
        else if (!menu.getSlot(2).hasItem()) status = "Add food";
        else {
            int seconds = (int) Math.ceil((duration - menu.progress()) / (20.0 * speed));
            status = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
        }
        center(graphics, status, 88, 74, wrongFood ? 0xff992017 : INK);
        if (support != Items.AIR) graphics.renderItem(support.getDefaultInstance(), 11, 86);
        String name = support == Items.AIR ? "No base" : support.getDescription().getString();
        graphics.drawString(font, font.plainSubstrByWidth(name, 85), 31, 91, boosted ? 0xff275e21 : INK, false);
        graphics.drawString(font, speed + "× speed", 121, 91, boosted ? 0xff275e21 : INK, false);
        if (species == null) {
            center(graphics, "Add a parent to see research", 88, 114, INK);
        } else {
            var rule = Breeding.of(species);
            researchRow(graphics, "Food", menu.knowsFood() ? rule.foodName() : "Examine to reveal", 108, menu.knowsFood());
            researchRow(graphics, "Best block", menu.knowsBase() ? rule.preferredBlock().getName().getString()
                    : "Dissect to reveal", 120, menu.knowsBase());
        }
    }

    private void researchRow(GuiGraphics graphics, String label, String value, int y, boolean known) {
        graphics.drawString(font, label, 9, y, INK, false);
        float scale = Math.min(1f, 101f / Math.max(1, font.width(value)));
        graphics.pose().pushPose();
        graphics.pose().translate(66, y + 4 * (1 - scale), 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, value, 0, 0, known ? 0xff245828 : 0xff555555, false);
        graphics.pose().popPose();
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        renderTooltip(graphics, mouseX, mouseY);
        var species = menu.species();
        if (species == null) return;
        if (isHovering(7, 84, 162, 21, mouseX, mouseY) || isHovering(7, 119, 162, 11, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.literal(menu.knowsBase()
                    ? "2× speed on " + Breeding.of(species).preferredBlock().getName().getString()
                    : "Fully dissect this species to reveal its preferred block."), mouseX, mouseY);
        } else if (isHovering(7, 107, 162, 11, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.literal(menu.knowsFood()
                    ? Breeding.of(species).foodName() + " · " + Breeding.duration(species) / 1200 + " min at 1× speed"
                    : "Fully examine this species to reveal its food and duration."), mouseX, mouseY);
        }
    }
}
