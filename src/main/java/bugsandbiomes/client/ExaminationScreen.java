package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Research;
import bugsandbiomes.Dissection;
import net.minecraft.world.item.ItemStack;
import bugsandbiomes.item.BugItem;
import bugsandbiomes.item.ResearchTool;
import bugsandbiomes.screen.ExaminationMenu;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ExaminationScreen extends AbstractContainerScreen<ExaminationMenu> {
    private static final String[] MODES = {"Manual", "Assisted", "Automatic"};
    private static final int INK = 0x373332;
    private DomeDisplay display;
    private int mode, tool, region;
    private boolean flipped;
    private ItemStack lastSpecimen = ItemStack.EMPTY;
    private long readyUntil;
    private boolean waitingForRequirements;
    private ItemStack confirmation = ItemStack.EMPTY;

    private boolean confirming() {
        return !confirmation.isEmpty() && ItemStack.matches(confirmation, menu.input());
    }

    public ExaminationScreen(ExaminationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 248;
        imageHeight = 236;
    }

    @Override protected void init() {
        super.init();
        display = new DomeDisplay(minecraft.getEntityModels()::bakeLayer);
    }

    private void bevel(GuiGraphics graphics, int x, int y, int width, int height, int colour, boolean inset) {
        graphics.fill(x, y, x + width, y + height, inset ? 0xff494949 : 0xffffffff);
        graphics.fill(x + 1, y + 1, x + width, y + height, inset ? 0xffffffff : 0xff505050);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, colour);
    }

    private void text(GuiGraphics graphics, String value, int x, int y, int width, int colour) {
        String visible = font.width(value) <= width ? value : font.plainSubstrByWidth(value, width - font.width("...")) + "...";
        graphics.drawString(font, visible, x + (width - font.width(visible)) / 2, y, colour, false);
    }

    private int nextMode() {
        int next = (mode + 1) % MODES.length;
        return menu.level() >= Research.REQUIRED_LEVEL[next] ? next : 0;
    }

    private boolean yieldRevealed() {
        // The dissection menu sets this bit only after all four examinations.
        return menu.dissection && (menu.flags() & Research.OBSERVED) != 0;
    }

    private int yieldCount() {
        return yieldRevealed() ? Dissection.outputs(menu.profile().id()) : 2;
    }

    private int yieldX(int slot) { return (yieldCount() == 3 ? 184 : 193) + slot * 19; }

    private void drawMode(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean enabled = menu.runningMode() == 0 && nextMode() != mode;
        boolean hover = enabled && isHovering(182, 37, 58, 20, mouseX, mouseY);
        bevel(graphics, 182, 37, 58, 20, hover ? 0xffb8df85 : enabled ? 0xff91c761 : 0xffcecece, false);
        text(graphics, MODES[mode], 183, 43, 56, INK);
        if (menu.dissection && !menu.specimen().isEmpty()) {
            text(graphics, yieldCount() == 3 ? "3rd: 25%" : "Yield", 181, 66, 60, INK);
            for (int slot = 0; slot < yieldCount(); slot++) {
                int x = yieldX(slot);
                if (yieldRevealed()) graphics.renderItem(menu.reward(slot), x, 80);
                else text(graphics, "?", x, 84, 16, INK);
            }
            return;
        }
        String[] help = switch (mode) {
            case 0 -> new String[]{"Choose a", "tool and", "body part"};
            case 1 -> new String[]{"Choose a", "body part"};
            default -> new String[]{"Processes", "each bug", "in order"};
        };
        for (int line = 0; line < help.length; line++)
            text(graphics, help[line], 181, 66 + 11 * line, 60, INK);
    }

    @Override protected void renderBg(GuiGraphics graphics, float delta, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        graphics.fill(0, 0, imageWidth, imageHeight, 0xff141414);
        bevel(graphics, 1, 1, 246, 234, 0xffc6c6c6, false);
        graphics.blit(BugsAndBiomes.id("textures/gui/guide_emblem.png"), 7, 4, 0, 0, 13, 13, 13, 13);
        graphics.drawString(font, title, 23, 7, INK, false);
        boolean empty = menu.specimen().isEmpty();
        text(graphics, "Research Lv. " + menu.level(), 152, 4, 88, INK);
        graphics.fill(152, 14, 240, 17, 0xff565656);
        graphics.fill(152, 14, 152 + Math.min(88, 88 * menu.points() / Research.GOAL), 17, 0xff64b833);
        bevel(graphics, 5, 20, 35, 115, 0xffbcbcbc, true);
        bevel(graphics, 41, 20, 137, 115, menu.dissection ? 0xff184856 : 0xfff5e3bb, true);
        int trayInk = menu.dissection ? 0xffe3f7ed : INK;
        bevel(graphics, 179, 20, 64, 115, 0xffbcbcbc, true);
        text(graphics, "Tools", 7, 24, 31, INK);
        text(graphics, "Mode", 181, 24, 60, INK);
        if (menu.runningMode() != 0) mode = menu.runningMode() - 1;
        else if (menu.level() < Research.REQUIRED_LEVEL[mode]) mode = 0;
        for (int i = 0; i < 4; i++) {
            int y = 34 + i * 24;
            if (i == tool && mode != Research.AUTOMATIC) graphics.fill(12, y - 1, 34, y + 21, 0xff438920);
            if (!menu.getSlot(i).hasItem()) {
                graphics.blit(BugsAndBiomes.id("textures/item/copper_" + (menu.dissection ? Dissection.TOOLS[i] : ResearchTool.TYPES[i]) + ".png"),
                        15, y + 2, 0, 0, 16, 16, 16, 16);
                graphics.fill(15, y + 2, 31, y + 18, 0xaa999999);
            }
        }
        drawMode(graphics, mouseX, mouseY);
        graphics.drawString(font, playerInventoryTitle, 44, 142, INK, false);
        text(graphics, "Out", 210, 143, 28, INK);
        for (var slot : menu.slots) {
            if (slot.index < 4 && !slot.hasItem()) {
                graphics.renderOutline(slot.x - 1, slot.y - 1, 18, 18, 0xff646464);
            } else bevel(graphics, slot.x - 1, slot.y - 1, 18, 18, 0xff8b8b8b, true);
        }
        var warning = menu.warning(mode, region);
        String issue = problem(warning);
        boolean running = menu.runningMode() > 0;
        long now = net.minecraft.Util.getMillis();
        if (!ItemStack.matches(lastSpecimen, menu.specimen())) {
            lastSpecimen = menu.specimen().copy();
            waitingForRequirements = !empty;
        }
        if (running || confirming()) waitingForRequirements = false;
        if (waitingForRequirements && issue == null) {
            readyUntil = now + 2000;
            waitingForRequirements = false;
        }
        if (empty || running || issue != null || confirming()) readyUntil = 0;
        if (empty) {
            text(graphics, "Insert a specimen", 48, 63, 123, trayInk);
            text(graphics, menu.dissection ? "Complete all four" : "Observe first with", 47, 80, 125, menu.dissection ? trayInk : 0x76502d);
            text(graphics, menu.dissection ? "examinations first" : "spyglass or goggles", 47, 91, 125, menu.dissection ? trayInk : 0x76502d);
        } else {
            if (warning != null) {
                graphics.renderOutline(43, 21, 22, 22, 0xff871e1a);
                graphics.renderOutline(44, 22, 20, 20, 0xffe33b30);
            }
            var lines = font.split(menu.specimen().getHoverName(), 91);
            for (int line = 0; line < Math.min(2, lines.size()); line++) {
                var name = lines.get(line);
                graphics.drawString(font, name, 65 + (91 - font.width(name)) / 2,
                        (lines.size() == 1 ? 28 : 23) + line * 9, trayInk, false);
            }
            bevel(graphics, 158, 24, 16, 14, 0xffdfc797, false);
            text(graphics, "↻", 158, 27, 16, INK);
            preview(graphics);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 110);
            if (menu.dissection) anatomy(graphics);
            int hover = regionAt(mouseX - leftPos, mouseY - topPos);
            int focus = hover < 0 ? region : hover;
            for (int i = 0; i < 4; i++) {
                int x = focusX(i), y = focusY(i);
                if (i == focus) {
                    for (int dx : new int[]{-1, 1}) for (int dy : new int[]{-1, 1}) {
                        int cornerX = x + 11 * dx, cornerY = y + 9 * dy;
                        graphics.fill(cornerX, cornerY, cornerX - dx * 6, cornerY - dy * 2, 0xffffbd16);
                        graphics.fill(cornerX, cornerY, cornerX - dx * 2, cornerY - dy * 6, 0xffffbd16);
                    }
                } else if (menu.level() >= 1) graphics.renderOutline(x - 2, y - 2, 5, 5, 0xfffce7a8);
                graphics.fill(138 + i * 9, 121, 145 + i * 9, 128, (menu.flags() & 1 << i) == 0 ? 0xff654b35 : 0xff53882b);
            }
            text(graphics, menu.profile().field(focus, menu.dissection), 45, 121, 90, trayInk);
            if (warning != null) {
                banner(graphics, warning.title(), warning.instruction(), true, 255);
            } else if (now < readyUntil) {
                banner(graphics, menu.dissection ? "Ready to dissect" : "Ready to examine",
                        menu.dissection ? "4/4 features examined" : "Observation complete",
                        false, (int) Math.min(255, (readyUntil - now) * 255 / 450));
            }
            graphics.pose().popPose();
        }
        if (running || !confirming() || issue != null) confirmation = ItemStack.EMPTY;
        bevel(graphics, 183, 113, 56, 17, running || confirming() ? 0xffe1ac86 : issue == null ? 0xffe2e2e2 : 0xff999999, false);
        text(graphics, running ? "Stop" : confirming() ? "Confirm" : menu.dissection ? "Dissect" : "Examine", 185, 118, 52, INK);
        graphics.fill(184, 108, 184 + menu.progress() * 54 / 100, 111, 0xff488722);
        String hint = issue;
        if (menu.dissection && hint == null)
            hint = mode == Research.AUTOMATIC ? "Consumes queue" :
                    Dissection.prepared(menu.input()) ? "Prepared specimen" : "Consumes 1 bug";
        if (warning == null && hint != null) text(graphics, hint, 99, 142, 107, confirming() ? 0x882b16 : INK);
        graphics.pose().popPose();
    }

    private void banner(GuiGraphics graphics, String title, String instruction, boolean locked, int opacity) {
        if (opacity < 5) return;
        int alpha = opacity << 24;
        int white = alpha | 0xfff8e9;
        graphics.fill(43, 104, 176, 133, alpha | (locked ? 0x601911 : 0x304e22));
        graphics.fill(44, 105, 175, 132, alpha | (locked ? 0x992e26 : 0x416b31));
        graphics.fill(45, 105, 174, 106, alpha | (locked ? 0xe16e59 : 0x88b865));
        if (locked) {
            graphics.renderOutline(49, 112, 7, 7, white);
            graphics.fill(47, 117, 58, 125, white);
            graphics.fill(52, 119, 53, 123, 0xff832d24);
        } else {
            for (int i = 0; i < 9; i++) {
                int top = 121 - Math.abs(i - 2);
                graphics.fill(48 + i, top, 50 + i, top + 2, white);
            }
        }
        text(graphics, title, 59, 109, 115, white);
        text(graphics, instruction, 59, 121, 115, alpha | (locked ? 0xffded2 : 0xe1f8d6));
    }

    private void preview(GuiGraphics graphics) {
        if (!(menu.specimen().getItem() instanceof BugItem bug)) return;
        var pose = graphics.pose();
        graphics.flush();
        pose.pushPose();
        pose.translate(109, menu.butterfly() ? 82 : 88, 60);
        float size = !menu.profile().original() ? 76 : menu.butterfly() ? 102 : bug.bugType() == BugsAndBiomes.LADYBUG.get() ? 92 : 68;
        pose.scale(size, size, size);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        if (flipped) pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.translate(0, -21f / 16, 0);
        Lighting.setupForEntityInInventory();
        display.examine(bug, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        graphics.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }

    private void anatomy(GuiGraphics graphics) {
        for (int index = 0; index < 4; index++) {
            if ((menu.flags() & 1 << index) == 0) continue;
            int x = focusX(index), y = focusY(index);
            int direction = flipped ? -1 : 1;
            for (int step = -3; step <= 3; step++) {
                int offset = switch (index) {
                    case 0 -> step % 2;
                    case 1 -> step % 2 * 2;
                    case 2 -> Math.abs(step);
                    default -> 0;
                };
                int left = x + direction * offset, top = y + step * 2;
                int width = index == 1 || step == 0 ? 3 : 1;
                graphics.fill(left - width, top, left + width + 1, top + 2,
                        index == 0 || index == 2 ? 0xfff3be71 : 0xff97efdb);
                if (index == 3 && step % 2 == 0)
                    graphics.fill(x - 4, top, x + 5, top + 1, 0xffe3ffef);
            }
        }
    }

    private int focusX(int index) {
        int offset = menu.butterfly() ? switch (index) { case 0 -> -26; case 1 -> 37; case 2 -> 0; default -> 20; }
                : switch (index) { case 0 -> -7; case 1 -> 0; case 2 -> -19; default -> 8; };
        if (menu.dissection) offset = switch (index) {
            case 1 -> menu.butterfly() ? 28 : 13;
            case 2 -> -16;
            default -> 0;
        };
        return 109 + (flipped ? -offset : offset);
    }

    private int focusY(int index) {
        if (menu.dissection) return switch (index) {
            case 0 -> 93;
            case 1 -> 75;
            case 2 -> 85;
            default -> 69;
        };
        return menu.butterfly() ? switch (index) { case 0 -> 68; case 1 -> 65; case 2 -> 84; default -> 96; }
                : switch (index) { case 0 -> 90; case 1 -> 66; case 2 -> 83; default -> 100; };
    }

    private int regionAt(double x, double y) {
        int nearest = -1;
        double distance = 19;
        for (int i = 0; i < 4; i++) {
            double delta = Math.hypot(x - focusX(i), y - focusY(i));
            if (delta < distance) { nearest = i; distance = delta; }
        }
        return nearest;
    }

    private String problem(ExaminationMenu.Warning warning) {
        if (warning != null) return warning.instruction();
        if (menu.specimen().isEmpty()) return !menu.dissection && mode == Research.AUTOMATIC ? null : "Insert a specimen";
        if (menu.flags() == Research.COMPLETE && mode != Research.AUTOMATIC) return "Fully examined";
        if (mode != Research.AUTOMATIC && (menu.flags() & 1 << region) != 0) return "Already recorded";
        if (mode == 0 && region != tool) return menu.level() >= 2 ? "Use " + menu.toolName(region) : "Try another tool";
        return null;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        int localX = (int) x - leftPos, localY = (int) y - topPos;
        if (button != 0 || localX < 182 || localX >= 240 || localY < 113 || localY >= 130)
            confirmation = ItemStack.EMPTY;
        if (button == 0) {
            if (localX >= 182 && localX < 240) {
                if (localY >= 113 && localY < 130) {
                    if (menu.runningMode() > 0) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 64);
                    else if (problem(menu.warning(mode, region)) == null) {
                        int command = mode * 16 + region * 4 + tool;
                        boolean stage = menu.needsConfirm(mode) && !confirming();
                        confirmation = stage ? menu.input().copy() : ItemStack.EMPTY;
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, stage ? command + 65 : command);
                    }
                    return true;
                }
                if (menu.runningMode() == 0 && localY >= 37 && localY < 57) {
                    mode = nextMode();
                    if (mode == 1) tool = region;
                    return true;
                }
            }
            if (localX >= 158 && localX < 174 && localY >= 24 && localY < 38) {
                flipped = !flipped;
                return true;
            }
            if (localX >= 42 && localX < 177 && localY >= 42 && localY < 119) {
                int focus = regionAt(localX, localY);
                if (focus >= 0) {
                    region = focus;
                    if (mode == 1) tool = region;
                }
                return true;
            }
            for (int i = 0; i < 4; i++) {
                if (isHovering(15, 36 + i * 24, 16, 16, x, y) && menu.getCarried().isEmpty()
                        && menu.getSlot(i).hasItem() && !hasShiftDown() && mode == 0) {
                    tool = i;
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        renderTooltip(graphics, mouseX, mouseY);
        if (menu.runningMode() == 0 && isHovering(183, 113, 56, 17, mouseX, mouseY)) {
            var warning = menu.warning(mode, region);
            String issue = problem(warning);
            if (issue != null) {
                graphics.renderTooltip(font, Component.literal(warning == null ? issue :
                        warning.title() + " - " + warning.instruction()), mouseX, mouseY);
                return;
            }
        }
        if (menu.dissection && !menu.specimen().isEmpty()) {
            for (int slot = 0; slot < yieldCount(); slot++)
                if (yieldRevealed() && isHovering(yieldX(slot), 80, 16, 16, mouseX, mouseY))
                    graphics.renderTooltip(font, menu.reward(slot), mouseX, mouseY);
            if (menu.runningMode() == 0 && menu.needsConfirm(mode) && isHovering(183, 113, 56, 17, mouseX, mouseY))
                graphics.renderTooltip(font, Component.literal(mode == Research.AUTOMATIC
                        ? "Consumes bugs continuously until stopped" : "Permanently consumes this specimen"), mouseX, mouseY);
        }
        if (isHovering(182, 37, 58, 20, mouseX, mouseY)) {
            String hint = menu.runningMode() > 0 ? "Stop to change mode" : mode == nextMode()
                    ? "Assisted unlocks at level 3" : "Switch to " + MODES[nextMode()];
            if (menu.level() >= 3 && menu.level() < 5) hint += " · Automatic at level 5";
            graphics.renderTooltip(font, Component.literal(hint), mouseX, mouseY);
        }
        if (isHovering(152, 4, 88, 14, mouseX, mouseY))
            graphics.renderTooltip(font, Component.literal(menu.points() + " findings across all bugs"), mouseX, mouseY);
        if (isHovering(65, 23, 91, 18, mouseX, mouseY) && !menu.specimen().isEmpty())
            graphics.renderTooltip(font, menu.specimen().getHoverName(), mouseX, mouseY);
        if (!menu.specimen().isEmpty() && isHovering(158, 24, 16, 14, mouseX, mouseY))
            graphics.renderTooltip(font, Component.literal("Turn specimen over"), mouseX, mouseY);
        for (int i = 0; i < 4; i++) {
            if (!menu.getSlot(i).hasItem() && isHovering(15, 36 + i * 24, 16, 16, mouseX, mouseY))
                graphics.renderTooltip(font, Component.literal(menu.toolName(i)), mouseX, mouseY);
        }
    }
}
