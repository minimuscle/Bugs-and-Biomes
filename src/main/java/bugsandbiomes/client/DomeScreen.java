package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.screen.DomeScreenHandler;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.mojang.math.Axis;

public final class DomeScreen extends AbstractContainerScreen<DomeScreenHandler> {
    private static final ResourceLocation TEXTURE = BugsAndBiomes.id("textures/gui/dome.png");
    private DomeDisplay display;

    public DomeScreen(DomeScreenHandler handler, Inventory container, Component title) {
        super(handler, container, title);
    }

    @Override
    protected void init() {
        super.init();
        display = new DomeDisplay(minecraft.getEntityModels()::bakeLayer);
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        context.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        ItemStack bug = menu.getSlot(0).getItem();
        if (!bug.isEmpty()) {
            context.flush();
            PoseStack matrices = context.pose();
            matrices.pushPose();
            matrices.translate(leftPos + 135, topPos + 60, 50);
            matrices.scale(66, -66, 66);
            matrices.mulPose(Axis.XP.rotationDegrees(40));
            matrices.mulPose(Axis.YP.rotationDegrees(8));
            // Keep depth testing enabled so the wing markings draw over the solid wing geometry.
            RenderSystem.enableDepthTest();
            Lighting.setupForEntityInInventory();
            display.render(bug, matrices, context.bufferSource(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    DomeDisplay.View.PREVIEW);
            context.flush();
            matrices.popPose();
            Lighting.setupFor3DItems();
        }
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        renderTooltip(context, mouseX, mouseY);
    }
}
