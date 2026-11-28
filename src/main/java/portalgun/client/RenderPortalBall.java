package portalgun.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import portalgun.PortalGunMod;
import portalgun.entity.EntityPortalBall;

/** A coloured, camera-facing quad. Port of RenderPortalBall. */
public class RenderPortalBall extends Render<EntityPortalBall> {
    private static final ResourceLocation TEX = new ResourceLocation(PortalGunMod.MODID, "textures/entity/portalball.png");

    public RenderPortalBall(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityPortalBall entity) {
        return TEX;
    }

    @Override
    public void doRender(EntityPortalBall ball, double x, double y, double z, float yaw, float partialTicks) {
        int c = ball.getRendColour();
        float k = 0.5F * 1.8F;
        float r = Math.min(1.0F, (c >> 16 & 0xFF) / 255.0F * k);
        float g = Math.min(1.0F, (c >> 8 & 0xFF) / 255.0F * k);
        float b = Math.min(1.0F, (c & 0xFF) / 255.0F * k);
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y, (float) z);
        GlStateManager.scale(0.5F, 0.5F, 0.5F);
        GlStateManager.rotate(180.0F - this.renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(-this.renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        this.bindTexture(TEX);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder buf = t.getBuffer();
        buf.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
        buf.pos(-0.5D, -0.5D, 0.0D).tex(0.0D, 1.0D).color(r, g, b, 1.0F).endVertex();
        buf.pos(0.5D, -0.5D, 0.0D).tex(1.0D, 1.0D).color(r, g, b, 1.0F).endVertex();
        buf.pos(0.5D, 0.5D, 0.0D).tex(1.0D, 0.0D).color(r, g, b, 1.0F).endVertex();
        buf.pos(-0.5D, 0.5D, 0.0D).tex(0.0D, 0.0D).color(r, g, b, 1.0F).endVertex();
        t.draw();
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }
}
