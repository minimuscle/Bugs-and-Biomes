package bugsandbiomes.client;

import bugsandbiomes.item.ArmourTrait;
import bugsandbiomes.item.InsectArmour;
import bugsandbiomes.screen.ArmourMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ArmourScreen extends AbstractContainerScreen<ArmourMenu> {
    private Button upgradeTab, traitsTab, apply;
    private final Button[] remove = new Button[4];

    public ArmourScreen(ArmourMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 212;
        inventoryLabelY = 118;
    }

    private void send(int command) {
        if (command < 2) menu.clickMenuButton(minecraft.player, command);
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, command);
    }

    @Override protected void init() {
        super.init();
        upgradeTab = addRenderableWidget(Button.builder(Component.literal("Upgrade"), button -> send(0))
                .bounds(leftPos + 6, topPos + 5, 81, 18).build());
        traitsTab = addRenderableWidget(Button.builder(Component.literal("Traits"), button -> send(1))
                .bounds(leftPos + 89, topPos + 5, 81, 18).build());
        apply = addRenderableWidget(Button.builder(Component.literal("Apply"), button -> {
            var trait = menu.module();
            if (trait != null) send(ArmourMenu.APPLY + trait.ordinal());
        }).bounds(leftPos + 98, topPos + 28, 70, 18).build());
        for (int i = 0; i < remove.length; i++) {
            int row = i;
            remove[i] = addRenderableWidget(Button.builder(Component.literal("−"), button -> {
                var trait = installed(row);
                if (trait != null) send(ArmourMenu.REMOVE + trait.ordinal());
            }).bounds(leftPos + 150, topPos + 62 + 13 * i, 18, 13).build());
        }
    }

    private ArmourTrait installed(int row) {
        for (var trait : ArmourTrait.values())
            if (trait.installed(menu.armour()) && row-- == 0) return trait;
        return null;
    }

    @Override protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        graphics.fill(0, 0, imageWidth, imageHeight, 0xff242424);
        graphics.fill(1, 1, imageWidth - 1, imageHeight - 1, 0xff555555);
        graphics.fill(1, 1, imageWidth - 3, imageHeight - 3, 0xffffffff);
        graphics.fill(3, 3, imageWidth - 3, imageHeight - 3, 0xffc6c6c6);
        for (var slot : menu.slots) {
            if (!slot.isActive()) continue;
            int x = slot.x, y = slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xffffffff);
            graphics.fill(x - 1, y - 1, x + 16, y + 16, 0xff373737);
            graphics.fill(x, y, x + 16, y + 16, 0xff8b8b8b);
        }
        graphics.drawString(font, "+", menu.traits() ? 46 : 38, 33, 0x404040, false);
        if (!menu.traits()) {
            int arrow = menu.getSlot(ArmourMenu.RESULT).hasItem() ? 0xff27703b : 0xff777777;
            graphics.fill(103, 35, 125, 39, arrow);
            for (int i = 0; i < 7; i++) graphics.fill(124+i, 30+i, 125+i, 44-i, arrow);
        }
        graphics.pose().popPose();
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
        if (menu.traits()) {
            var module = menu.module();
            String problem = module == null ? null : module.problem(menu.armour());
            String hint = menu.armour().isEmpty() ? "Insert insect armour" :
                    module == null ? "Insert trait or remove with −" : problem == null ? "Ready to apply" : problem;
            graphics.drawString(font, hint, 8, 51, problem == null ? 0x174939 : 0x922020, false);
            if (menu.armour().getItem() instanceof InsectArmour.Piece piece) {
                for (int i = 0; i < piece.capacity; i++) {
                    var trait = installed(i);
                    int y = 62 + 13 * i;
                    graphics.fill(8, y, 149, y + 12, 0xff393e3b);
                    if (trait == null) graphics.drawString(font, "Empty slot", 12, y + 2, 0xc1c1c1, false);
                    else graphics.drawString(font, trait.label(), 12, y + 2, 0xffffff, false);
                }
            }
            return;
        }
        var step = menu.upgrade();
        if (step == null) {
            graphics.drawString(font, menu.armour().isEmpty() ? Component.translatable("gui.bugsandbiomes.insert_armour")
                    : Component.literal("Maximum tier reached"), 8, 56, 0x404040, false);
            return;
        }
        graphics.drawString(font, step.output().get().getDescription(), 8, 54, 0x174939, false);
        drawCost(graphics, step.first(), 1, 70);
        drawCost(graphics, step.second(), 2, 82);
        graphics.drawString(font, "Installed traits carry over", 8, 100, 0x404040, false);
    }

    private void drawCost(GuiGraphics graphics, InsectArmour.Cost cost, int slot, int y) {
        var stack = menu.getSlot(slot).getItem();
        int count = cost.accepts(stack) ? stack.getCount() : 0;
        var line = Component.literal(count + "/" + cost.count() + "  ").append(cost.item().getDescription());
        graphics.drawString(font, line, 8, y, cost.satisfied(stack) ? 0x16552b : 0x922020, false);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        upgradeTab.active = menu.traits();
        traitsTab.active = !menu.traits();
        apply.visible = menu.traits();
        apply.active = menu.module() != null && menu.module().problem(menu.armour()) == null;
        for (int i = 0; i < remove.length; i++) {
            remove[i].visible = menu.traits() && installed(i) != null;
            remove[i].active = menu.module() == null;
        }
        super.render(graphics, mouseX, mouseY, delta);
        renderTooltip(graphics, mouseX, mouseY);
        if (menu.traits()) {
            for (int i = 0; i < remove.length; i++) {
                var trait = installed(i);
                if (trait != null && isHovering(8, 62 + 13 * i, 160, 12, mouseX, mouseY)) {
                    graphics.renderTooltip(font, mouseX < leftPos + 150 ? trait.effect()
                            : Component.literal(menu.module() == null ? "Remove trait" : "Empty the trait slot first"), mouseX, mouseY);
                }
            }
        }
    }
}
