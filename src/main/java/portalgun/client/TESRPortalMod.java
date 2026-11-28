package portalgun.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import portalgun.PortalGunMod;
import portalgun.tileentity.TileEntityPortalMod;

/**
 * Draws one half of a portal using the original texture atlas (tiles 1/2 = unlinked top/bottom, 3/4 = linked top/bottom),
 * tinted with the owner's colour. Same transforms as the original TileRendererPortalMod.
 * (The see-through stencil rendering is not ported yet; a linked portal is drawn as a dark swirl.)
 */
public class TESRPortalMod extends TileEntitySpecialRenderer<TileEntityPortalMod> {
    private static final ResourceLocation ATLAS = new ResourceLocation(PortalGunMod.MODID, "textures/misc/blocks_atlas.png");

    @Override
    public void render(TileEntityPortalMod tep, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        if (!tep.setup) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5D, y + 0.5D, z + 0.5D);
        GlStateManager.rotate(90.0F * (tep.type - 1), 0.0F, -1.0F, 0.0F);
        int rot = tep.set == 0 ? 1 : (tep.set == 1 ? -1 : 0);
        GlStateManager.rotate(90.0F * rot, 1.0F, 0.0F, 0.0F);

        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        this.bindTexture(ATLAS);

        int ll = tep.renderColour();
        float k = 0.5F * 1.7F;
        float r = Math.min(1.0F, (ll >> 16 & 0xFF) / 255.0F * k);
        float g = Math.min(1.0F, (ll >> 8 & 0xFF) / 255.0F * k);
        float b = Math.min(1.0F, (ll & 0xFF) / 255.0F * k);

        if (tep.set == 0) {
            GlStateManager.rotate(-90.0F * (tep.type - 1), 0.0F, 0.0F, 1.0F);
            if (tep.type == 2 || tep.type == 4) {
                GlStateManager.rotate(90.0F * (tep.type - 1), 0.0F, 0.0F, -1.0F);
            } else {
                GlStateManager.rotate(90.0F * (tep.type + 1), 0.0F, 0.0F, -1.0F);
            }
        }

        boolean linked = tep.getLink() != null;
        int tile = linked ? (tep.top ? 3 : 4) : (tep.top ? 1 : 2);
        double u0 = ((tile & 0xF) << 4) / 256.0D;
        double u1 = (((tile & 0xF) << 4) + 15.99D) / 256.0D;
        double v0 = (tile & 0xF0) / 256.0D;
        double v1 = ((tile & 0xF0) + 15.99D) / 256.0D;

        GlStateManager.scale(1.0D, 1.0D, 0.995D);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder buf = t.getBuffer();
        buf.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
        buf.pos(-0.5D, 0.5D, -0.495D).tex(u0, v0).color(r, g, b, 0.98F).endVertex();
        buf.pos(-0.5D, -0.5D, -0.495D).tex(u0, v1).color(r, g, b, 0.98F).endVertex();
        buf.pos(0.5D, -0.5D, -0.495D).tex(u1, v1).color(r, g, b, 0.98F).endVertex();
        buf.pos(0.5D, 0.5D, -0.495D).tex(u1, v0).color(r, g, b, 0.98F).endVertex();
        t.draw();

        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }
}
