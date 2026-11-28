package portalgun.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import portalgun.PortalGunMod;
import portalgun.entity.EntityPortal;

/** Draws the portal as a glowing flat oval on the wall. (The original's see-through rendering is not ported.) */
@SideOnly(Side.CLIENT)
public class RenderPortal extends Render<EntityPortal> {
    private static final ResourceLocation BLUE = new ResourceLocation(PortalGunMod.MODID, "textures/entity/portal_blue.png");
    private static final ResourceLocation ORANGE = new ResourceLocation(PortalGunMod.MODID, "textures/entity/portal_orange.png");

    public RenderPortal(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityPortal entity) {
        return entity.getColor() == 0 ? BLUE : ORANGE;
    }

    @Override
    public void doRender(EntityPortal entity, double x, double y, double z, float entityYaw, float partialTicks) {
        Vec3d n = entity.normalVec();
        Vec3d u = entity.upVec();
        Vec3d r = entity.rightVec();
        double hw = 0.5D;
        double hh = 1.0D;
        double off = 0.02D;

        double[] blc = corner(n, u, r, -hw, -hh, off);
        double[] brc = corner(n, u, r, hw, -hh, off);
        double[] trc = corner(n, u, r, hw, hh, off);
        double[] tlc = corner(n, u, r, -hw, hh, off);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(-1.0F, -10.0F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.bindTexture(getEntityTexture(entity));

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(7, DefaultVertexFormats.POSITION_TEX); // 7 = GL_QUADS
        buf.pos(blc[0], blc[1], blc[2]).tex(0.0D, 1.0D).endVertex();
        buf.pos(brc[0], brc[1], brc[2]).tex(1.0D, 1.0D).endVertex();
        buf.pos(trc[0], trc[1], trc[2]).tex(1.0D, 0.0D).endVertex();
        buf.pos(tlc[0], tlc[1], tlc[2]).tex(0.0D, 0.0D).endVertex();
        tess.draw();

        GlStateManager.doPolygonOffset(0.0F, 0.0F);
        GlStateManager.disablePolygonOffset();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    private static double[] corner(Vec3d n, Vec3d u, Vec3d r, double a, double b, double off) {
        return new double[] {
                r.x * a + u.x * b + n.x * off,
                r.y * a + u.y * b + n.y * off,
                r.z * a + u.z * b + n.z * off};
    }
}
