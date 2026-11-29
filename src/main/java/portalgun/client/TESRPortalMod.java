package portalgun.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import portalgun.PortalGun;
import portalgun.PortalGunMod;
import portalgun.Settings;
import portalgun.tileentity.TileEntityPortalMod;

/**
 * Draws one half of a portal. Port of the original TileRendererPortalMod.render, in the original order:
 * fog coloured oval, the see-through picture, the coloured frame, and the outline that shows hidden portals to their owner.
 * Atlas tiles: 1/2 = unlinked top/bottom, 3/4 = linked top/bottom, 32/33 = outline top/bottom.
 */
public class TESRPortalMod extends TileEntitySpecialRenderer<TileEntityPortalMod> {
    private static final ResourceLocation ATLAS = new ResourceLocation(PortalGunMod.MODID, "textures/misc/blocks_atlas.png");

    private static void quad(BufferBuilder buf, double u0, double u1, double v0, double v1, float r, float g, float b, float a, boolean bothSides) {
        buf.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
        buf.pos(-0.5D, 0.5D, -0.495D).tex(u0, v0).color(r, g, b, a).endVertex();
        buf.pos(-0.5D, -0.5D, -0.495D).tex(u0, v1).color(r, g, b, a).endVertex();
        buf.pos(0.5D, -0.5D, -0.495D).tex(u1, v1).color(r, g, b, a).endVertex();
        buf.pos(0.5D, 0.5D, -0.495D).tex(u1, v0).color(r, g, b, a).endVertex();
        if (bothSides) {
            buf.pos(0.5D, 0.5D, -0.495D).tex(u1, v0).color(r, g, b, a).endVertex();
            buf.pos(0.5D, -0.5D, -0.495D).tex(u1, v1).color(r, g, b, a).endVertex();
            buf.pos(-0.5D, -0.5D, -0.495D).tex(u0, v1).color(r, g, b, a).endVertex();
            buf.pos(-0.5D, 0.5D, -0.495D).tex(u0, v0).color(r, g, b, a).endVertex();
        }
        Tessellator.getInstance().draw();
    }

    @Override
    public void render(TileEntityPortalMod tep, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        if (PortalView.renderLevel > 1) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        Entity living = mc.getRenderViewEntity();
        if (!tep.setup || !PortalView.canSee(tep, living)) {
            return;
        }
        if (PortalView.renderLevel > 0 && PortalView.isViewSource(tep)) {
            return; // the camera stands inside this portal, do not draw it into its own picture
        }
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);

        // see-through image: top half of the picture for the top block, bottom half for the bottom block (swapped for ceilings)
        boolean upper = tep.set == 0 ? !tep.top : tep.top;
        // the oval is masked into the lower two thirds of the texture (683 x 1355 of 683 x 2048), so only 0 - 0.66 is sampled
        double tv0 = upper ? 0.66D : 0.33D;
        double tv1 = upper ? 0.33D : 0.0D;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5D, y + 0.5D, z + 0.5D);
        GlStateManager.rotate(90.0F * (tep.type - 1), 0.0F, -1.0F, 0.0F);
        int rot = tep.set == 0 ? 1 : (tep.set == 1 ? -1 : 0);
        GlStateManager.rotate(90.0F * rot, 1.0F, 0.0F, 0.0F);

        boolean linked = tep.getLink() != null;
        boolean seeThrough = Settings.seeThroughPortals >= 1;

        // 1) fog coloured oval behind the picture (drawn once per portal, by the bottom block)
        if (!tep.top && linked && seeThrough) {
            GlStateManager.pushMatrix();
            GlStateManager.disableTexture2D();
            GlStateManager.disableBlend();
            Vec3d fog = tep.getWorld().getFogColor(partialTicks);
            GlStateManager.color((float) fog.x, (float) fog.y, (float) fog.z, 1.0F);
            GlStateManager.translate(0.0D, 0.5D, 0.0D);
            if (tep.set == 0) {
                GlStateManager.translate(0.0D, -1.0D, 0.0D);
            }
            GlStateManager.scale(0.47D, 0.9D, 1.005D);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GL11.glVertex3d(0.0D, 0.0D, -0.496D);
            for (int i = 0; i <= 50; ++i) {
                double angle = Math.PI * 2.0D * i / 50.0D;
                GL11.glVertex3d(Math.cos(angle), Math.sin(angle), -0.496D);
            }
            GL11.glEnd();
            GlStateManager.popMatrix();
            GlStateManager.enableTexture2D();
        }

        // 2) the see-through picture
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        PortalView.TextureRender tx = PortalView.getTx(tep);
        if (linked && seeThrough && tx != null) {
            GlStateManager.disableBlend();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            GlStateManager.bindTexture(tx.texture());
            quad(buf, 0.0D, PortalView.U_MAX, tv0, tv1, 1.0F, 1.0F, 1.0F, 1.0F, false);
        }

        // 3) the coloured frame
        this.bindTexture(ATLAS);
        int ll = tep.renderColour();
        float k = 0.5F * 1.7F;
        float r = Math.min(1.0F, (ll >> 16 & 0xFF) / 255.0F * k);
        float g = Math.min(1.0F, (ll >> 8 & 0xFF) / 255.0F * k);
        float b = Math.min(1.0F, (ll & 0xFF) / 255.0F * k);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);

        if (tep.set == 0) {
            GlStateManager.rotate(-90.0F * (tep.type - 1), 0.0F, 0.0F, 1.0F);
            if (tep.type == 2 || tep.type == 4) {
                GlStateManager.rotate(90.0F * (tep.type - 1), 0.0F, 0.0F, -1.0F);
            } else {
                GlStateManager.rotate(90.0F * (tep.type + 1), 0.0F, 0.0F, -1.0F);
            }
        }
        int tile = linked ? (tep.top ? 3 : 4) : (tep.top ? 1 : 2);
        double u0 = ((tile & 0xF) << 4) / 256.0D;
        double u1 = (((tile & 0xF) << 4) + 15.99D) / 256.0D;
        double v0 = (tile & 0xF0) / 256.0D;
        double v1 = ((tile & 0xF0) + 15.99D) / 256.0D;
        GlStateManager.scale(1.0D, 1.0D, 0.995D);
        quad(buf, u0, u1, v0, v1, r, g, b, 0.98F, false);

        // 4) outline through walls, only for the owner holding a gun of that owner
        if (PortalView.renderLevel == 0 && mc.player != null) {
            EntityPlayer player = mc.player;
            ItemStack is = player.getHeldItemMainhand();
            if (PortalGun.isPortalGun(is) && tep.owner.equalsIgnoreCase(PortalGun.getOwnerName(is, player)) && !tep.canEntityBeSeen2(player)) {
                GlStateManager.disableDepth();
                int ot = tep.top ? 32 : 33;
                double ou0 = ((ot & 0xF) << 4) / 256.0D;
                double ou1 = (((ot & 0xF) << 4) + 15.99D) / 256.0D;
                double ov0 = (ot & 0xF0) / 256.0D;
                double ov1 = ((ot & 0xF0) + 15.99D) / 256.0D;
                GlStateManager.scale(1.0D, 1.0D, 0.995D);
                quad(buf, ou0, ou1, ov0, ov1, r, g, b, 0.75F, true);
                GlStateManager.enableDepth();
            }
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.5F);
        GlStateManager.popMatrix();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
    }
}
