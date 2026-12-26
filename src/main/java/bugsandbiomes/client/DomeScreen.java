package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.screen.DomeScreenHandler;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public final class DomeScreen extends HandledScreen<DomeScreenHandler> {
    private static final Identifier TEXTURE = BugsAndBiomes.id("textures/gui/dome.png");
    private DomeDisplay display;

    public DomeScreen(DomeScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        display = new DomeDisplay(client.getEntityModelLoader()::getModelPart);
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        context.drawTexture(TEXTURE, x, y, 0, 0, backgroundWidth, backgroundHeight);
        ItemStack bug = handler.getSlot(0).getStack();
        if (!bug.isEmpty()) {
            context.draw();
            MatrixStack matrices = context.getMatrices();
            matrices.push();
            matrices.translate(x + 135, y + 60, 50);
            matrices.scale(66, -66, 66);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(40));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(8));
            // Keep depth testing enabled so the wing markings draw over the solid wing geometry.
            RenderSystem.enableDepthTest();
            DiffuseLighting.method_34742();
            display.render(bug, matrices, context.getVertexConsumers(),
                    LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV,
                    DomeDisplay.View.PREVIEW);
            context.getVertexConsumers().draw();
            matrices.pop();
            DiffuseLighting.enableGuiDepthLighting();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        super.render(context, mouseX, mouseY, delta);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
