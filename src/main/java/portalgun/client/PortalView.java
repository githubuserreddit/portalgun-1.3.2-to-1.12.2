package portalgun.client;

import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import portalgun.PortalGun;
import portalgun.PortalGunMod;
import portalgun.Settings;
import portalgun.tileentity.TileEntityPortalMod;

/**
 * See-through portals, done the way the original did it (TileRendererPortalMod.updateTexture + TickHandlerClient.preRenderTick):
 * <ul>
 * <li>every owner+colour has one offscreen texture (1024x2048) that holds "what you see through that portal"</li>
 * <li>before the normal frame, at most one portal per {@code seeThroughPortalsDelay} ms is refreshed, in list order</li>
 * <li>the world is rendered from a fake camera standing in the linked portal, looking in the direction you look at the portal
 * (yaw limited to 35 degrees, pitch to 17), through an oval stencil mask, with a separate RenderGlobal</li>
 * <li>mode 2 = static image: rendered once when the portals link, looking straight out of the portal</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, value = Side.CLIENT)
public class PortalView {
    /** Texture/stencil area of the original: 683 x 2048 camera, the oval is masked in a 683 x 1355 viewport. */
    public static final int VIEW_W = 683;
    public static final int VIEW_H = 2048;
    public static final int MASK_H = 1355;
    public static final double U_MAX = VIEW_W / 1024.0D;

    public static int renderLevel;

    private static boolean active;
    private static TileEntityPortalMod viewSource;
    private static float camRoll;
    private static float camBase;

    private static final Map<String, TextureRender> TX = new HashMap<String, TextureRender>();
    private static final Set<TileEntityPortalMod> DIRTY = new HashSet<TileEntityPortalMod>();
    private static long lastRender;
    private static int txUpdateIndex;
    private static boolean failed;

    private static WorldClient lastWorld;
    private static PortalRenderGlobal portalGlobal;
    private static WorldClient portalGlobalWorld;
    private static EntityOtherPlayerMP dummy;
    private static WorldClient dummyWorld;

    // ================================================================ texture holder

    public static class TextureRender {
        public final Framebuffer fb;

        public TextureRender() {
            this.fb = new Framebuffer(1024, 2048, true);
            this.fb.enableStencil();
            this.fb.setFramebufferFilter(GL11.GL_LINEAR);
        }

        public int texture() {
            return this.fb.framebufferTexture;
        }
    }

    /** True for the portal (either half) the current picture is being taken from. */
    public static boolean isViewSource(TileEntityPortalMod tep) {
        return viewSource != null && (tep == viewSource || tep == viewSource.tepPair);
    }

    private static String key(TileEntityPortalMod tep) {
        return tep.owner + tep.colour;
    }

    /** The texture for this portal, if one was made already. */
    @Nullable
    public static TextureRender getTx(TileEntityPortalMod tep) {
        return TX.get(key(tep));
    }

    @Nullable
    private static TextureRender getOrCreateTx(TileEntityPortalMod tep) {
        if (failed) {
            return null;
        }
        TextureRender tx = TX.get(key(tep));
        if (tx == null) {
            try {
                if (!OpenGlHelper.isFramebufferEnabled()) {
                    throw new IllegalStateException("framebuffers not supported");
                }
                tx = new TextureRender();
                TX.put(key(tep), tx);
            } catch (Throwable t) {
                // the original disabled see through portals for cards that cannot do it
                failed = true;
                Settings.seeThroughPortals = 0;
                System.err.println("[portalgun] see through portals disabled: " + t);
                return null;
            }
        }
        return tx;
    }

    /** Mode 2: a portal got linked, take its picture. */
    public static void markDirty(TileEntityPortalMod tep) {
        if (Settings.seeThroughPortals == 2 && tep != null) {
            DIRTY.add(tep.top && tep.tepPair != null ? tep.tepPair : tep);
        }
    }

    // ================================================================ visibility (TileEntityPortalMod.canSee)

    public static double getAngle(TileEntityPortalMod tep, Entity ent) {
        Vec3d look = ent.getLook(1.0F);
        double dx = tep.getPos().getX() + tep.getXCenter() - ent.posX;
        double dy = tep.getPos().getY() + tep.getYCenter() - ent.posY - ent.getEyeHeight();
        double dz = tep.getPos().getZ() + tep.getZCenter() - ent.posZ;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double dot = dx / len * look.x + dy / len * look.y + dz / len * look.z;
        return Math.acos(Math.max(-1.0D, Math.min(1.0D, dot)));
    }

    /** In front of the viewer and within 65 blocks (or standing inside it). */
    public static boolean canSee(TileEntityPortalMod tep, @Nullable Entity ent) {
        if (ent == null) {
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        double dist = ent.getDistance(tep.getPos().getX() + 0.5D, tep.getPos().getY() + 0.5D, tep.getPos().getZ() + 0.5D);
        int third = mc.gameSettings.thirdPersonView;
        return (getAngle(tep, ent) < 1.5707963267948966D && third == 0 && dist < 65.0D) || (third > 0 && dist < 65.0D) || dist <= 0.3D;
    }

    // ================================================================ camera maths (TileRendererPortalMod helpers)

    private static int xRot(TileEntityPortalMod tep) {
        return tep.set == 0 ? 1 : (tep.set == 1 ? -1 : 0);
    }

    private static int yRot(TileEntityPortalMod tep) {
        return tep.type - 1;
    }

    private static Vec3d offsetVec(TileEntityPortalMod tep) {
        double y = tep.set == 0 ? -1.0D : 1.0D;
        Vec3d v = new Vec3d(0.0D, y, -0.5D);
        v = v.rotatePitch(-1.57075F * xRot(tep));
        v = v.rotateYaw(-1.57075F * yRot(tep));
        return v;
    }

    private static Vec3d focalVec(TileEntityPortalMod tep) {
        Vec3d o = offsetVec(tep);
        return new Vec3d(tep.getPos().getX() + 0.5D + o.x, tep.getPos().getY() + 0.5D + o.y, tep.getPos().getZ() + 0.5D + o.z);
    }

    private static Vec3d normalisedViewVec(TileEntityPortalMod tep, EntityPlayer viewer, float pt) {
        Vec3d f = focalVec(tep);
        // interpolated like the real camera, so the picture moves smoothly instead of in 20 Hz steps
        double vx = viewer.prevPosX + (viewer.posX - viewer.prevPosX) * pt;
        double vy = viewer.prevPosY + (viewer.posY - viewer.prevPosY) * pt;
        double vz = viewer.prevPosZ + (viewer.posZ - viewer.prevPosZ) * pt;
        return new Vec3d(f.x - vx, f.y - (vy + viewer.getEyeHeight()), f.z - vz).normalize();
    }

    private static Vec3d reverseRotateVec(TileEntityPortalMod tep, Vec3d v) {
        v = v.rotateYaw(1.57075F * yRot(tep));
        v = v.rotatePitch(1.57075F * xRot(tep));
        return v;
    }

    private static Vec3d rotatedViewVec(TileEntityPortalMod tep, Vec3d v) {
        v = v.rotatePitch(1.57075F * xRot(tep));
        v = v.rotateYaw(-1.57075F * (yRot(tep) + 2));
        return v;
    }

    private static class Cam {
        double x;
        double eyeY;
        double z;
        float yaw;
        float pitch;
        float roll;
        float base;
    }

    private static Cam computeCamera(TileEntityPortalMod lookin, TileEntityPortalMod lookout, EntityPlayer player, boolean overrideSee, float pt) {
        Vec3d focal = focalVec(lookout);
        Vec3d look = rotatedViewVec(lookout, reverseRotateVec(lookin, normalisedViewVec(lookin, player, pt)));
        float yaw = (float) (Math.atan2(look.z, look.x) - 1.57D) * 57.29578F;
        float pitch = (float) Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * -57.29578F;
        float straightyaw = yRot(lookout) * 90;
        yaw %= 360.0F;
        int roll = 0;
        float base = 0.0F;
        double fy = focal.y;
        if (lookout.set == 1) {
            base = -90.0F; // looking straight up out of the floor (original debugViewDirection 5)
            roll = lookout.type - 1;
            fy -= 2.0D;
            yaw = (float) Math.atan2(-look.x, look.y) * 57.29578F;
            pitch = (float) Math.atan2(look.z, look.y) * 57.29578F;
            straightyaw = 0.0F;
        }
        if (lookout.set == 0) {
            base = 90.0F; // looking straight down out of the ceiling (original debugViewDirection 6)
            roll = lookout.type - 1;
            fy -= 1.0D;
            yaw = (float) Math.atan2(-look.x, look.y) * 57.29578F - 180.0F;
            pitch = (float) Math.atan2(look.z, look.y) * 57.29578F + 184.0F;
            if (pitch > 180.0F) {
                pitch -= 360.0F;
            }
            pitch = -15.0F;
            straightyaw = 0.0F;
        }
        if (straightyaw - yaw > 180.0F) {
            yaw += 360.0F;
        }
        float deviation = yaw - straightyaw;
        if (overrideSee) {
            yaw = straightyaw;
        }
        if (Math.abs(deviation) > 35.0F) {
            yaw = straightyaw + Math.signum(deviation) * 35.0F;
        }
        if (Math.abs(pitch) > 17.0F) {
            pitch = Math.signum(pitch) * 17.0F;
        }
        Cam c = new Cam();
        c.x = focal.x;
        c.z = focal.z;
        // the original placed the fake player's feet 1.62 below its eyes; eyes end up at fy + 1.62 for floor/ceiling, fy for walls
        c.eyeY = lookout.set == 2 ? fy : fy + 1.62D;
        c.yaw = yaw;
        c.pitch = pitch;
        c.roll = roll * -90;
        c.base = base;
        return c;
    }

    // ================================================================ the actual render

    /** Port of TileRendererPortalMod.updateTexture. Returns true when the texture was refreshed. */
    public static boolean updateTexture(float partialTicks, @Nullable TextureRender tex, @Nullable TileEntityPortalMod lookin,
                                        @Nullable TileEntityPortalMod lookout, boolean overrideSee) {
        Minecraft mc = Minecraft.getMinecraft();
        if (tex == null || lookin == null || lookout == null || mc.player == null || mc.world == null || lookin.isInvalid()
                || lookout.isInvalid() || !lookin.setup || !lookout.setup) {
            return false;
        }
        if (!overrideSee && !canSee(lookin, mc.player)) {
            return false;
        }
        RenderGlobal rg = getGlobal(mc);
        EntityOtherPlayerMP cam = getDummy(mc);
        if (rg == null || cam == null) {
            return false;
        }
        EntityPlayerSP player = mc.player;
        Cam c = computeCamera(lookin, lookout, player, overrideSee, partialTicks);

        ++renderLevel;
        Entity oldView = mc.getRenderViewEntity();
        boolean hideGui = mc.gameSettings.hideGUI;
        int third = mc.gameSettings.thirdPersonView;
        boolean debug = mc.gameSettings.showDebugInfo;
        int w = mc.displayWidth;
        int h = mc.displayHeight;
        RenderGlobal oldGlobal = mc.renderGlobal;
        net.minecraft.util.math.RayTraceResult oldMouse = mc.objectMouseOver;
        Entity oldPointed = mc.pointedEntity;
        double py = player.posY;
        double ppy = player.prevPosY;
        double lpy = player.lastTickPosY;
        boolean shifted = Settings.seeThroughPortals == 2;
        try {
            tex.fb.bindFramebuffer(false);
            GlStateManager.depthMask(true);
            GlStateManager.colorMask(true, true, true, true);
            GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
            GlStateManager.clearDepth(1.0D);
            GL11.glStencilMask(0xFF);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_STENCIL_BUFFER_BIT);
            drawOvalMask();

            cam.setLocationAndAngles(c.x, c.eyeY - cam.getEyeHeight(), c.z, c.yaw, c.pitch);
            cam.rotationYawHead = c.yaw;
            cam.prevRotationYawHead = c.yaw;
            cam.renderYawOffset = c.yaw;
            cam.prevRenderYawOffset = c.yaw;
            if (shifted) {
                // static image: move the real player out of the picture
                player.posY += 64.0D;
                player.prevPosY += 64.0D;
                player.lastTickPosY += 64.0D;
            }
            mc.displayWidth = VIEW_W;
            mc.displayHeight = VIEW_H;
            mc.renderGlobal = rg;
            mc.gameSettings.hideGUI = true;
            mc.gameSettings.thirdPersonView = 0;
            mc.gameSettings.showDebugInfo = false;
            mc.setRenderViewEntity(cam);
            viewSource = lookout;
            camRoll = c.roll;
            camBase = c.base;
            active = true;
            mc.entityRenderer.renderWorld(partialTicks, System.nanoTime() + 10000000L);
        } catch (Throwable t) {
            // never take the game down because of a see through picture: switch the feature off like the original did
            failed = true;
            Settings.seeThroughPortals = 0;
            System.err.println("[portalgun] see through portals disabled after an error while rendering a portal view:");
            t.printStackTrace();
            return false;
        } finally {
            active = false;
            viewSource = null;
            mc.setRenderViewEntity(oldView != null ? oldView : player);
            mc.renderGlobal = oldGlobal;
            mc.displayWidth = w;
            mc.displayHeight = h;
            mc.gameSettings.hideGUI = hideGui;
            mc.gameSettings.thirdPersonView = third;
            mc.gameSettings.showDebugInfo = debug;
            mc.objectMouseOver = oldMouse;
            mc.pointedEntity = oldPointed;
            if (shifted) {
                player.posY = py;
                player.prevPosY = ppy;
                player.lastTickPosY = lpy;
            }
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            mc.getFramebuffer().bindFramebuffer(true);
            --renderLevel;
        }
        return true;
    }

    /** Writes 1 into the stencil buffer inside an oval, then lets only those pixels through. */
    private static void drawOvalMask() {
        GL11.glEnable(GL11.GL_STENCIL_TEST);
        GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 1);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
        GlStateManager.viewport(0, 0, VIEW_W, MASK_H);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.scale(0.9D, 0.9D, 0.9D);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(0.0F, 0.0F);
        for (int i = 0; i <= 50; ++i) {
            double angle = Math.PI * 2.0D * i / 50.0D;
            GL11.glVertex2f((float) Math.cos(angle), (float) Math.sin(angle));
        }
        GL11.glEnd();
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GL11.glStencilFunc(GL11.GL_EQUAL, 1, 1);
        GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // ================================================================ camera hooks while a portal view is being drawn

    @SubscribeEvent
    public static void onCameraSetup(EntityViewRenderEvent.CameraSetup event) {
        if (!active) {
            return;
        }
        // the world pass is 683 x 2048 while the oval was masked in 683 x 1355 (that is what gives the original its look)
        GlStateManager.viewport(0, 0, VIEW_W, VIEW_H);
        if (camBase != 0.0F) {
            GlStateManager.rotate(camBase, 1.0F, 0.0F, 0.0F);
        }
        event.setRoll(camRoll);
    }

    @SubscribeEvent
    public static void onFov(EntityViewRenderEvent.FOVModifier event) {
        if (active) {
            event.setFOV(138.0F); // original: 70 + 1.7 * 40
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (active) {
            event.setCanceled(true);
        }
    }

    // ================================================================ scheduling (TickHandlerClient.preRenderTick)

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != lastWorld) {
            lastWorld = mc.world;
            PortalGun.portalsListClient.clear();
            DIRTY.clear();
            txUpdateIndex = 0;
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || failed || Settings.seeThroughPortals == 0) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || mc.isGamePaused() || renderLevel > 0) {
            return;
        }
        float pt = event.renderTickTime;
        List<TileEntityPortalMod> list = PortalGun.portalsListClient;
        if (Settings.seeThroughPortals == 1) {
            if (System.currentTimeMillis() - lastRender > Settings.seeThroughPortalsDelay) {
                lastRender = System.currentTimeMillis();
                if (txUpdateIndex >= list.size()) {
                    txUpdateIndex = 0;
                }
                // each texture (owner + colour) must only ever be written from ONE portal, otherwise two sources overwrite each other
                Map<String, TileEntityPortalMod> canonical = new HashMap<String, TileEntityPortalMod>();
                for (TileEntityPortalMod t : list) {
                    if (!t.isInvalid() && t.setup && !t.top && t.getLink() != null && !canonical.containsKey(key(t))) {
                        canonical.put(key(t), t);
                    }
                }
                for (int i = 0; i < list.size(); ++i) {
                    if (txUpdateIndex >= list.size()) {
                        txUpdateIndex = 0;
                    }
                    TileEntityPortalMod tep = list.get(txUpdateIndex);
                    ++txUpdateIndex;
                    if (tep.isInvalid() || tep.getLink() == null || canonical.get(key(tep)) != tep) {
                        continue;
                    }
                    if (updateTexture(pt, getOrCreateTx(tep), tep, tep.tepLink != null ? tep.tepLink : tep.getLink(), false)) {
                        break;
                    }
                }
            }
        } else {
            // static image: one picture per frame for portals that just linked
            Iterator<TileEntityPortalMod> it = DIRTY.iterator();
            while (it.hasNext()) {
                TileEntityPortalMod tep = it.next();
                it.remove();
                TileEntityPortalMod out = tep.getLink();
                if (tep.isInvalid() || out == null || !tep.setup) {
                    continue;
                }
                if (updateTexture(pt, getOrCreateTx(tep), tep, out, true)) {
                    break;
                }
            }
        }
    }

    // ================================================================ separate world renderer + fake camera

    /** The original GlobalRendererProxy: a second RenderGlobal that stays silent. */
    private static class PortalRenderGlobal extends RenderGlobal {
        PortalRenderGlobal(Minecraft mc) {
            super(mc);
        }

        @Override
        public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) {
        }

        @Override
        public void playRecord(SoundEvent sound, BlockPos pos) {
        }

        @Override
        public void playSoundToAllNearExcept(@Nullable EntityPlayer player, SoundEvent sound, SoundCategory category, double x, double y,
                                             double z, float volume, float pitch) {
        }

        @Override
        public void broadcastSound(int soundID, BlockPos pos, int data) {
        }

        @Override
        public void spawnParticle(int id, boolean ignoreRange, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed,
                                  int... parameters) {
        }

        @Override
        public void spawnParticle(int id, boolean ignoreRange, boolean minimiseParticleLevel, double x, double y, double z, double xSpeed,
                                  double ySpeed, double zSpeed, int... parameters) {
        }

        @Override
        public void sendBlockBreakProgress(int breakerId, BlockPos pos, int progress) {
        }
    }

    @Nullable
    private static RenderGlobal getGlobal(Minecraft mc) {
        if (mc.world == null) {
            return null;
        }
        if (portalGlobal == null) {
            portalGlobal = new PortalRenderGlobal(mc);
        }
        if (portalGlobalWorld != mc.world) {
            portalGlobal.setWorldAndLoadRenderers(mc.world);
            portalGlobalWorld = mc.world;
        }
        return portalGlobal;
    }

    @Nullable
    private static EntityOtherPlayerMP getDummy(Minecraft mc) {
        if (mc.world == null) {
            return null;
        }
        if (dummy == null || dummyWorld != mc.world) {
            dummy = new EntityOtherPlayerMP(mc.world, new GameProfile(UUID.randomUUID(), "PortalCamera"));
            dummyWorld = mc.world;
        }
        return dummy;
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (event.getWorld().isRemote && portalGlobal != null && portalGlobalWorld == event.getWorld()) {
            event.getWorld().removeEventListener(portalGlobal);
            portalGlobalWorld = null;
            dummy = null;
            dummyWorld = null;
        }
    }
}
