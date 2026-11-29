package portalgun.tileentity;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityPainting;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import portalgun.ModBlocks;
import portalgun.ModSounds;
import portalgun.PortalGun;
import portalgun.Settings;
import portalgun.entity.EntityPortalBall;

/**
 * One half (1 block) of a portal. Port of the original TileEntityPortalMod.
 * <ul>
 * <li>set: 0 = ceiling portal, 1 = floor portal, 2 = wall portal</li>
 * <li>type: 1..4, the direction the portal faces (see {@link #setupType})</li>
 * <li>colour: 1 = blue, 2 = orange</li>
 * <li>top: this is the upper (or, for floor/ceiling portals, the far) half. Only the bottom half is linked and listed.</li>
 * </ul>
 * Moon portals, spawners (portal spawner item) and the see-through render texture are not ported yet.
 */
public class TileEntityPortalMod extends TileEntity implements ITickable {
    public int set = 1;
    public int type = 1;
    public int colour = 1;
    public int sideOn = 1;
    public int cHex = 361215;
    public boolean top = false;
    public boolean setup = false;
    public boolean firstUpdate = true;
    public boolean portalling = false;
    private boolean wasLinked = false;
    public String owner = "def";

    public NBTTagCompound nbt = null;
    public List<Entity> portalledEntities = new ArrayList<Entity>();
    public List<Entity> playerEntsPortalled = new ArrayList<Entity>();
    public TileEntityPortalMod tepPair = null;
    public TileEntityPortalMod tepLink = null;

    // last known coordinates of pair / link (used on the client where the references are resolved lazily)
    private BlockPos pairPos = null;
    private BlockPos linkPos = null;

    // ================================================================ setup / link / remove

    public void setupType(int pset, int side, int yawDir, int clr, boolean isTop, TileEntityPortalMod tep, String Owner) {
        this.set = pset;
        this.colour = clr;
        this.top = isTop;
        this.sideOn = side;
        this.owner = Owner;
        this.cHex = PortalGun.getCHex(Owner + clr);
        this.tepPair = tep;
        this.pairPos = tep.getPos();
        if (side <= 1) {
            if (yawDir == 0) {
                this.type = 4;
            } else if (yawDir == 1) {
                this.type = 3;
            } else if (yawDir == 2) {
                this.type = 2;
            } else if (yawDir == 3) {
                this.type = 1;
            }
        } else if (side == 2) {
            this.type = 3;
        } else if (side == 3) {
            this.type = 1;
        } else if (side == 4) {
            this.type = 2;
        } else if (side == 5) {
            this.type = 4;
        }
        if (!this.top) {
            PortalGun.addPortalToList(this);
        }
        this.setup = true;
    }

    public void findLink() {
        if (this.top) {
            if (this.tepPair != null && !this.tepPair.top && this.tepPair.tepLink == null) {
                this.tepPair.findLink();
            }
            return;
        }
        List<TileEntityPortalMod> list = PortalGun.getPortalsList(this.world);
        for (int i = list.size() - 1; i >= 0; --i) {
            if (i >= list.size()) {
                continue;
            }
            TileEntityPortalMod tep = list.get(i);
            if (tep.isInvalid() || tep.world == null || this.world == null
                    || !tep.owner.equalsIgnoreCase(this.owner)
                    || tep.world.provider.getDimension() != this.world.provider.getDimension()) {
                continue;
            }
            if (tep.colour == this.colour) {
                if (tep == this || tep == this.tepPair) {
                    continue;
                }
                tep.remove(); // there can only be one portal of each colour per owner
                continue;
            }
            if (tep.tepLink != null && tep.tepLink != this) {
                tep.tepLink.remove();
            }
            if (!tep.setup) {
                continue;
            }
            this.tepLink = tep;
            tep.tepLink = this;
            this.linkPos = tep.getPos();
            tep.linkPos = this.getPos();
            if (!this.world.isRemote) {
                tep.sync();
                if (tep.tepPair != null) {
                    tep.tepPair.sync();
                }
            }
        }
        if (!this.world.isRemote) {
            this.sync();
            if (this.tepPair != null) {
                this.tepPair.sync();
            }
        }
    }

    /** Removes this portal (both halves) and breaks the link. */
    public void remove() {
        this.removal();
        this.setup = false;
        if (this.world != null) {
            this.world.setBlockToAir(this.pos);
        }
        if (this.tepPair != null && this.world != null && this.world.getBlockState(this.tepPair.getPos()).getBlock() == ModBlocks.PORTAL_MOD) {
            TileEntity te = this.world.getTileEntity(this.tepPair.getPos());
            if (te instanceof TileEntityPortalMod) {
                TileEntityPortalMod tep = (TileEntityPortalMod) te;
                if (tep.tepPair == this) {
                    tep.setup = false;
                    this.world.setBlockToAir(this.tepPair.getPos());
                }
            }
        }
    }

    /** Called while the portal goes away: unlink, fizzle sound, delist. */
    public void removal() {
        TileEntityPortalMod tep;
        if (this.top && this.tepPair != null && this.tepPair.tepLink != null) {
            tep = this.tepPair.tepLink;
        } else {
            tep = this.tepLink;
        }
        if (tep != null && ((!this.top && tep.tepLink == this) || (this.top && this.tepPair != null && tep.tepLink == this.tepPair))) {
            tep.tepLink = null;
            tep.linkPos = null;
            if (tep.world != null) {
                tep.world.notifyNeighborsOfStateChange(tep.getPos(), ModBlocks.PORTAL_MOD, false);
                if (tep.tepPair != null) {
                    tep.world.notifyNeighborsOfStateChange(tep.tepPair.getPos(), ModBlocks.PORTAL_MOD, false);
                }
                if (!tep.world.isRemote) {
                    tep.sync();
                    if (tep.tepPair != null) {
                        tep.tepPair.sync();
                    }
                }
            }
            if (this.top && this.tepPair != null) {
                this.tepPair.tepLink = null;
                this.tepPair.linkPos = null;
            } else {
                this.tepLink = null;
                this.linkPos = null;
            }
        }
        if (this.world != null) {
            if (!this.world.isRemote) {
                ModSounds.play(this.world, this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D, "pg.portal_fizzle_", 0.15F, 1.0F);
            }
            if (!this.top) {
                PortalGun.removePortalFromList(this);
            }
        }
    }

    public TileEntityPortalMod getLink() {
        if (this.top && this.tepPair != null && !this.tepPair.top) {
            return this.tepPair.getLink();
        }
        return this.tepLink;
    }

    // ================================================================ geometry

    /** Region in which entities are checked for entering this half of the portal. Port of getBB(). */
    public AxisAlignedBB getPortalBB() {
        int x = this.pos.getX();
        int y = this.pos.getY();
        int z = this.pos.getZ();
        if (this.set == 0) {
            return new AxisAlignedBB(x, y - 4, z, x + 1, y + 1, z + 1);
        }
        if (this.set == 1) {
            return new AxisAlignedBB(x, y, z, x + 1, y + 5, z + 1);
        }
        if (this.type == 1) {
            return new AxisAlignedBB(x, y, z, x + 1, y + 1, z + 5);
        }
        if (this.type == 2) {
            return new AxisAlignedBB(x - 4, y, z, x + 1, y + 1, z + 1);
        }
        if (this.type == 3) {
            return new AxisAlignedBB(x, y, z - 4, x + 1, y + 1, z + 1);
        }
        return new AxisAlignedBB(x, y, z, x + 5, y + 1, z + 1);
    }

    public float getRotationYawIn() {
        if (this.type == 1) {
            return 180.0F;
        }
        if (this.type == 2) {
            return 270.0F;
        }
        if (this.type == 3) {
            return 0.0F;
        }
        if (this.type == 4) {
            return 90.0F;
        }
        return 0.0F;
    }

    public double getXCenter() {
        if (this.set == 2) {
            if (this.type == 2) {
                return 0.95D;
            }
            if (this.type == 4) {
                return 0.05D;
            }
        }
        return 0.5D;
    }

    public double getYCenter() {
        if (this.set == 0) {
            return 0.95D;
        }
        if (this.set == 1) {
            return 0.05D;
        }
        return 0.5D;
    }

    public double getZCenter() {
        if (this.set == 2) {
            if (this.type == 1) {
                return 0.05D;
            }
            if (this.type == 3) {
                return 0.95D;
            }
        }
        return 0.5D;
    }

    /** Is there a clear line from the entity's eyes to the middle of this portal (or does it end at the portal's own block)? */
    public boolean canEntityBeSeen2(Entity entity) {
        net.minecraft.util.math.Vec3d from = new net.minecraft.util.math.Vec3d(entity.posX, entity.posY + entity.getEyeHeight(), entity.posZ);
        net.minecraft.util.math.Vec3d to = new net.minecraft.util.math.Vec3d(
                (this.tepPair == null ? this.pos.getX() : (this.pos.getX() + this.tepPair.pos.getX()) / 2) + this.getXCenter(),
                (this.tepPair == null ? this.pos.getY() : (this.pos.getY() + this.tepPair.pos.getY()) / 2) + this.getYCenter(),
                (this.tepPair == null ? this.pos.getZ() : (this.pos.getZ() + this.tepPair.pos.getZ()) / 2) + this.getZCenter());
        net.minecraft.util.math.RayTraceResult mop = this.world.rayTraceBlocks(from, to);
        return mop == null || (mop.entityHit == null
                && this.world.getBlockState(mop.getBlockPos().offset(mop.sideHit)).getBlock() == ModBlocks.PORTAL_MOD);
    }

    public int renderColour() {
        return this.cHex;
    }

    // ================================================================ tick

    @Override
    public void update() {
        if (this.world == null) {
            return;
        }
        if (!this.setup && !this.world.isRemote) {
            this.remove();
            return;
        }
        if (this.firstUpdate) {
            this.firstUpdate = false;
            if (this.nbt != null && !this.world.isRemote) {
                if (!restoreReferences()) {
                    this.firstUpdate = true; // partner chunk not loaded yet, try again next tick
                    return;
                }
            }
            if (!this.top && this.setup) {
                PortalGun.addPortalToList(this);
            }
        }
        if (this.world.isRemote) {
            resolveClientReferences();
            if (this.setup && !this.top) {
                boolean linked = this.tepLink != null && this.tepLink.setup;
                if (linked != this.wasLinked) {
                    this.wasLinked = linked;
                    if (linked) {
                        portalgun.PortalGunMod.proxy.onPortalLinked(this);
                        portalgun.PortalGunMod.proxy.onPortalLinked(this.tepLink);
                    }
                }
            }
            return;
        }

        if (this.setup) {
            if (this.tepLink != null && (this.tepLink.isInvalid() || !this.tepLink.setup)) {
                this.tepLink = null;
                this.linkPos = null;
            }
            List<Entity> list = this.world.getEntitiesWithinAABBExcludingEntity(null, this.getPortalBB());
            if (list.size() > 0) {
                // entities that just came through this portal are skipped until they have left its volume
                List<Entity> remaining = new ArrayList<Entity>();
                for (int l1 = list.size() - 1; l1 >= 0; --l1) {
                    for (int i1 = 0; i1 < this.playerEntsPortalled.size(); ++i1) {
                        if (list.get(l1) != this.playerEntsPortalled.get(i1) || remaining.contains(list.get(l1))) {
                            continue;
                        }
                        remaining.add(list.get(l1));
                        list.remove(l1);
                        break;
                    }
                }
                this.playerEntsPortalled.clear();
                this.playerEntsPortalled.addAll(remaining);
                for (int l1 = 0; l1 < list.size(); ++l1) {
                    this.portalEntity(list.get(l1));
                }
            } else {
                this.playerEntsPortalled.clear();
            }
        } else if (PortalGun.getPortalsList(this.world).contains(this)) {
            PortalGun.removePortalFromList(this);
        }

        // once a portalled entity stops rising (or dies) its fall distance restarts from zero
        for (int i = this.portalledEntities.size() - 1; i >= 0; --i) {
            Entity ent = this.portalledEntities.get(i);
            if (ent != null && !(ent.motionY <= 0.0D) && !ent.isDead) {
                continue;
            }
            if (ent != null) {
                ent.fallDistance = 0.0F;
            }
            this.portalledEntities.remove(i);
        }
    }

    /** Re-creates pair and link from the saved coordinates. Returns false when a partner chunk is not loaded yet. */
    private boolean restoreReferences() {
        if (this.nbt.hasKey("tepPairX")) {
            BlockPos pp = new BlockPos(this.nbt.getInteger("tepPairX"), this.nbt.getInteger("tepPairY"), this.nbt.getInteger("tepPairZ"));
            if (!this.world.isBlockLoaded(pp)) {
                return false;
            }
            TileEntity te = this.world.getTileEntity(pp);
            if (te instanceof TileEntityPortalMod) {
                this.tepPair = (TileEntityPortalMod) te;
                this.tepPair.tepPair = this;
                this.pairPos = pp;
            } else {
                this.remove();
                return true;
            }
        } else if (this.setup) {
            this.remove();
            return true;
        }
        if (this.nbt.hasKey("tepLinkX")) {
            BlockPos lp = new BlockPos(this.nbt.getInteger("tepLinkX"), this.nbt.getInteger("tepLinkY"), this.nbt.getInteger("tepLinkZ"));
            TileEntity te1 = this.world.isBlockLoaded(lp) ? this.world.getTileEntity(lp) : null;
            if (te1 instanceof TileEntityPortalMod) {
                TileEntityPortalMod tep = (TileEntityPortalMod) te1;
                if (tep.owner.equalsIgnoreCase(this.owner) && tep.setup) {
                    this.tepLink = tep;
                    this.tepLink.tepLink = this;
                    this.linkPos = lp;
                } else {
                    this.findLink();
                }
            } else if (!this.top) {
                this.findLink();
            }
        } else if (!this.top && this.setup) {
            this.findLink();
        }
        return true;
    }

    private void resolveClientReferences() {
        if (this.pairPos != null && (this.tepPair == null || this.tepPair.isInvalid())) {
            TileEntity te = this.world.getTileEntity(this.pairPos);
            this.tepPair = te instanceof TileEntityPortalMod ? (TileEntityPortalMod) te : null;
        }
        if (this.linkPos != null) {
            if (this.tepLink == null || this.tepLink.isInvalid()) {
                TileEntity te = this.world.getTileEntity(this.linkPos);
                this.tepLink = te instanceof TileEntityPortalMod ? (TileEntityPortalMod) te : null;
            }
        } else {
            this.tepLink = null;
        }
    }

    // ================================================================ teleporting

    private static void setPosition(Entity entity, double x, double oldStyleY, double z) {
        double y = oldStyleY - PortalGun.yOffset(entity);
        entity.prevPosX = entity.lastTickPosX = entity.posX = x;
        entity.prevPosY = entity.lastTickPosY = entity.posY = y;
        entity.prevPosZ = entity.lastTickPosZ = entity.posZ = z;
        entity.setPosition(x, y, z);
    }

    private static void setRotation(Entity entity, float yaw, float pitch) {
        entity.prevRotationYaw = yaw % 360.0F;
        entity.prevRotationPitch = pitch % 360.0F;
        entity.rotationYaw = yaw % 360.0F;
        entity.rotationPitch = pitch % 360.0F;
        if (entity instanceof EntityLivingBase && !(entity instanceof EntityPlayer)) {
            EntityLivingBase l = (EntityLivingBase) entity;
            l.rotationYawHead = l.prevRotationYawHead = yaw % 360.0F;
            l.renderYawOffset = l.prevRenderYawOffset = yaw % 360.0F;
        }
    }

    private static double oldY(Entity e) {
        return e.posY + PortalGun.yOffset(e);
    }

    public void portalEntity(Entity entity) {
        if (this.world.isRemote || entity.isDead || entity instanceof EntityPortalBall || entity instanceof EntityPainting
                || entity instanceof EntityItemFrame || entity.isRiding()) {
            return;
        }
        if ((!this.top && this.tepLink == null) || (this.top && this.tepPair != null && this.tepPair.tepLink == null)
                || (this.top && this.tepPair == null)) {
            return;
        }
        double[] vel = PortalGun.getVelocity(entity);
        double moX = vel[0];
        double moY = vel[1];
        double moZ = vel[2];
        if (!this.isSuitable(entity, moX, moY, moZ)) {
            return;
        }

        TileEntityPortalMod tep;
        if (this.top) {
            if (this.tepPair == null || this.tepPair.tepLink == null || this.tepPair.tepLink.tepPair == null) {
                return;
            }
            tep = this.tepPair.tepLink.tepPair;
        } else {
            if (this.tepLink == null) {
                return;
            }
            tep = this.tepLink;
        }
        if (this.tepPair != null && this.tepPair.portalling) {
            return;
        }
        if (!tep.setup || !tep.owner.equalsIgnoreCase(this.owner) || tep.isInvalid()) {
            this.findLink();
            return;
        }
        this.portalling = true;
        ModSounds.play(this.world, entity, "pg.portal_enter_", 0.1F, 1.0F);

        entity.motionX = moX;
        entity.motionY = moY;
        entity.motionZ = moZ;
        int typeDiff = tep.type - this.type;
        float yaw = entity.rotationYaw;
        float pitch = entity.rotationPitch;
        boolean living = entity instanceof EntityLivingBase;

        if (this.set <= 1) {
            if (tep.set <= 1) {
                setRotation(entity, yaw + typeDiff * 90.0F, pitch);
            }
            if (this.set == 0) {
                if (tep.set == 0) {
                    entity.motionY *= -1.0D;
                    setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + (oldY(entity) - this.pos.getY() - 0.2D), tep.pos.getZ() + 0.5D);
                    mapHorizontal(entity, typeDiff, moX, moZ);
                } else if (tep.set == 1) {
                    setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + (oldY(entity) - this.pos.getY() + 0.1D), tep.pos.getZ() + 0.5D);
                    mapHorizontal(entity, typeDiff, moX, moZ);
                    if (entity.motionY <= 0.1D) {
                        if (living) {
                            PortalGun.forceJump((EntityLivingBase) entity);
                        } else {
                            entity.motionY += 0.11D;
                        }
                    }
                } else {
                    if (this.top) {
                        if (this.tepPair == null || this.tepPair.tepLink == null) {
                            this.portalling = false;
                            return;
                        }
                        tep = this.tepPair.tepLink;
                    }
                    setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + 0.1D + PortalGun.yOffset(entity), tep.pos.getZ() + 0.5D);
                    entity.motionX = 0.0D;
                    entity.motionZ = 0.0D;
                    if (entity.motionY < 0.17D) {
                        entity.motionY = 0.17D;
                    }
                    exitWall(entity, tep.type, 1.0D);
                }
            } else if (this.set == 1) {
                if (tep.set == 0) {
                    setPosition(entity, tep.pos.getX() + 0.5D,
                            tep.pos.getY() + (1.0D - (entity.getEntityBoundingBox().maxY - oldY(entity)) - 0.1D), tep.pos.getZ() + 0.5D);
                    mapHorizontal(entity, typeDiff, moX, moZ);
                } else if (tep.set == 1) {
                    setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + (oldY(entity) - this.pos.getY() + 0.1D), tep.pos.getZ() + 0.5D);
                    mapHorizontal(entity, typeDiff, moX, moZ);
                    entity.motionY *= -1.0D;
                    if (entity instanceof EntityPlayer) {
                        // The original read a player's vertical speed from the server entity, which lags behind the real fall
                        // speed, and its exit boost fed on its own previous exit: bouncing between two floor portals kept
                        // adding speed. The measured speed here is exact, so remember the last exit speed to get that back.
                        double mem = PortalGun.recallExitSpeed((EntityPlayer) entity, this.world.getTotalWorldTime());
                        if (entity.motionY < mem) {
                            entity.motionY = mem;
                        }
                    }
                    if (living) {
                        entity.motionY = entity.motionY < 0.7D ? entity.motionY - entity.motionY / 20.0D : entity.motionY + entity.motionY / 12.0D;
                    } else {
                        entity.motionY += entity.motionY / 3.0D;
                    }
                    if (entity.motionY <= 0.1D || entity.onGround) {
                        if (living) {
                            PortalGun.forceJump((EntityLivingBase) entity);
                        } else {
                            entity.motionY += 0.2D;
                        }
                    }
                    if (entity instanceof EntityPlayer) {
                        PortalGun.rememberExitSpeed((EntityPlayer) entity, Math.min(entity.motionY, 3.9D), this.world.getTotalWorldTime());
                    }
                } else {
                    if (this.top) {
                        if (this.tepPair == null || this.tepPair.tepLink == null) {
                            this.portalling = false;
                            return;
                        }
                        tep = this.tepPair.tepLink;
                    }
                    setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + PortalGun.yOffset(entity) + 0.05D, tep.pos.getZ() + 0.5D);
                    entity.motionX = 0.0D;
                    entity.motionZ = 0.0D;
                    if (entity.motionY > -0.17D) {
                        entity.motionY = -0.17D;
                    }
                    entity.motionY *= 1.2D;
                    exitWall(entity, tep.type, -1.0D);
                }
            }
        } else if (tep.set <= 1) {
            if (living) {
                if (!entity.onGround) {
                    moX *= 0.587167162D;
                    moZ *= 0.587167162D;
                }
                moX *= 4.0D;
                moZ *= 4.0D;
            }
            setRotation(entity, entity.rotationYaw + typeDiff * 90.0F, entity.rotationPitch);
            if (tep.set == 0) {
                if (this.top) {
                    setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + (oldY(entity) - this.pos.getY()), tep.pos.getZ() + 0.5D);
                } else {
                    setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + (oldY(entity) - this.pos.getY() - PortalGun.yOffset(entity)), tep.pos.getZ() + 0.5D);
                }
                if (this.type == 1) {
                    entity.motionY = moZ;
                } else if (this.type == 2) {
                    entity.motionY = -moX;
                } else if (this.type == 3) {
                    entity.motionY = -moZ;
                } else if (this.type == 4) {
                    entity.motionY = moX;
                }
                entity.motionX = 0.0D;
                entity.motionZ = 0.0D;
            } else {
                setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + 0.1D + PortalGun.yOffset(entity), tep.pos.getZ() + 0.5D);
                if (this.type == 1) {
                    entity.motionY = -moZ;
                } else if (this.type == 2) {
                    entity.motionY = moX;
                } else if (this.type == 3) {
                    entity.motionY = moZ;
                } else if (this.type == 4) {
                    entity.motionY = -moX;
                }
                if (entity.motionY <= 0.2D) {
                    if (living) {
                        PortalGun.forceJump((EntityLivingBase) entity);
                    } else {
                        entity.motionY += 0.1D;
                    }
                }
                entity.motionX = 0.0D;
                entity.motionZ = 0.0D;
            }
        } else if (tep.set == 2) {
            float rotYaw = -180.0F + typeDiff * 90.0F;
            setRotation(entity, entity.rotationYaw + rotYaw, entity.rotationPitch);
            setPosition(entity, tep.pos.getX() + 0.5D, tep.pos.getY() + (oldY(entity) - this.pos.getY() + 0.01D), tep.pos.getZ() + 0.5D);
            if (typeDiff == -3 || typeDiff == 1) {
                entity.motionX = moZ;
                entity.motionZ = -moX;
            } else if (typeDiff == -1 || typeDiff == 3) {
                entity.motionX = -moZ;
                entity.motionZ = moX;
            } else if (typeDiff == 0) {
                entity.motionX = -moX;
                entity.motionZ = -moZ;
            }
        }

        if (entity instanceof EntityArrow) {
            EntityArrow arrow = (EntityArrow) entity;
            try {
                ReflectionHelper.setPrivateValue(EntityArrow.class, arrow, Boolean.FALSE, "inGround", "field_70254_i");
            } catch (Exception e) {
                // arrows simply keep their state if the field cannot be reached
            }
            arrow.arrowShake = 0;
        } else if (entity.motionY >= 0.0D) {
            tep.portalledEntities.add(entity);
        }

        if (entity instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) entity;
            player.fallDistance = 0.0F;
            player.connection.setPlayerLocation(player.posX, player.posY, player.posZ, player.rotationYaw, player.rotationPitch);
            player.connection.sendPacket(new SPacketEntityVelocity(player.getEntityId(), player.motionX, player.motionY, player.motionZ));
            PortalGun.setVelocity(player, player.motionX, player.motionY, player.motionZ);
            if (!this.playerEntsPortalled.contains(player)) {
                this.playerEntsPortalled.add(player);
            }
        } else {
            entity.velocityChanged = true;
            if (entity instanceof EntityLiving) {
                ((EntityLiving) entity).getNavigator().clearPath();
            }
        }
        this.portalling = false;
        ModSounds.play(this.world, entity, "pg.portal_exit_", 0.1F, 1.0F);
    }

    /** Horizontal velocity mapping between floor/ceiling portals depending on the difference of their types. */
    private static void mapHorizontal(Entity entity, int typeDiff, double moX, double moZ) {
        if (typeDiff == -3 || typeDiff == 1) {
            entity.motionX = -moZ;
            entity.motionZ = moX;
        } else if (typeDiff == -2 || typeDiff == 2) {
            entity.motionX = -moX;
            entity.motionZ = -moZ;
        } else if (typeDiff == -1 || typeDiff == 3) {
            entity.motionX = moZ;
            entity.motionZ = -moX;
        } else {
            entity.motionX = moX;
            entity.motionZ = moZ;
        }
    }

    /** Leaving a wall portal that was entered from a floor (sign -1) or ceiling (sign +1) portal. */
    private static void exitWall(Entity entity, int exitType, double sign) {
        float yaw;
        double s = entity.motionY;
        if (exitType == 1) {
            entity.motionZ = sign > 0 ? s : -s;
            yaw = 0.0F;
        } else if (exitType == 2) {
            entity.motionX = sign > 0 ? -s : s;
            yaw = 90.0F;
        } else if (exitType == 3) {
            entity.motionZ = sign > 0 ? -s : s;
            yaw = 180.0F;
        } else {
            entity.motionX = sign > 0 ? s : -s;
            yaw = 270.0F;
        }
        setRotation(entity, yaw, entity.rotationPitch);
        entity.fallDistance = 0.0F;
        entity.motionY = 0.0D;
    }

    /** Is the entity about to pass through this half of the portal? Port of isSuitable(). */
    public boolean isSuitable(Entity entity, double mx, double my, double mz) {
        AxisAlignedBB bb = entity.getEntityBoundingBox();
        AxisAlignedBB box = this.getPortalBB();
        double distX = (bb.minX + bb.maxX) / 2.0D - (this.pos.getX() + 0.5D);
        double distZ = (bb.minZ + bb.maxZ) / 2.0D - (this.pos.getZ() + 0.5D);
        double centerX = Math.abs(distX);
        double centerZ = Math.abs(distZ);
        double centerXZ = (centerX + centerZ) / 2.0D;
        boolean player = entity instanceof EntityPlayer;
        if (this.set == 0) {
            if (centerXZ < 0.45D && box.maxY - bb.maxY == 0.0D) {
                return true;
            }
            if (!(centerXZ < 0.45D)) {
                return false;
            }
            double d = player ? my * 2.0D : my;
            return d > box.maxY - bb.maxY && my > 0.0D;
        }
        if (this.set == 1) {
            if (centerXZ < 0.45D && bb.minY - this.pos.getY() == 0.0D) {
                return true;
            }
            if (!(centerXZ < 0.45D)) {
                return false;
            }
            double d = player ? my * 2.0D : my;
            return d < this.pos.getY() - bb.minY && my < 0.0D;
        }
        if (this.set != 2) {
            return false;
        }
        double k = player ? 3.0D : 2.0D;
        boolean approach;
        if (this.type == 1) {
            approach = centerX < 0.45D && (this.pos.getZ() - bb.minZ == 0.0D || k * mz < this.pos.getZ() - bb.minZ);
        } else if (this.type == 2) {
            approach = centerZ < 0.45D && (box.maxX - bb.maxX == 0.0D || k * mx > box.maxX - bb.maxX);
        } else if (this.type == 3) {
            approach = centerX < 0.45D && (box.maxZ - bb.maxZ == 0.0D || k * mz > box.maxZ - bb.maxZ);
        } else {
            approach = centerZ < 0.45D && (this.pos.getX() - bb.minX == 0.0D || k * mx < this.pos.getX() - bb.minX);
        }
        if (!approach) {
            return false;
        }
        return (this.top && bb.maxY - box.maxY < 0.15D) || (!this.top && bb.minY - box.minY > -0.15D);
    }

    // ================================================================ client helpers

    @SideOnly(Side.CLIENT)
    public boolean isLinked() {
        return this.getLink() != null;
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(this.pos);
    }

    // ================================================================ sync / nbt

    /** Sends the current state to the clients tracking this block. */
    public void sync() {
        if (this.world != null && !this.world.isRemote) {
            this.markDirty();
            net.minecraft.block.state.IBlockState s = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, s, s, 3);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (this.world != null && !this.top) {
            PortalGun.removePortalFromList(this);
        }
    }

    @Override
    public void onChunkUnload() {
        if (this.world != null) {
            PortalGun.getPortalsList(this.world).remove(this);
        }
    }

    @Nullable
    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 0, this.getUpdateTag());
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return this.writeToNBT(new NBTTagCompound());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        this.readFromNBT(pkt.getNbtCompound());
        if (this.world != null && this.world.isRemote) {
            if (this.setup && !this.top) {
                PortalGun.addPortalToList(this);
            } else {
                PortalGun.removePortalFromList(this);
            }
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("set", this.set);
        tag.setInteger("type", this.type);
        tag.setInteger("colour", this.colour);
        tag.setInteger("sideOn", this.sideOn);
        tag.setInteger("cHex", this.cHex);
        tag.setBoolean("setup", this.setup);
        tag.setBoolean("top", this.top);
        tag.setString("owner", this.owner);
        if (this.tepPair != null) {
            tag.setInteger("tepPairX", this.tepPair.getPos().getX());
            tag.setInteger("tepPairY", this.tepPair.getPos().getY());
            tag.setInteger("tepPairZ", this.tepPair.getPos().getZ());
        } else if (this.pairPos != null) {
            tag.setInteger("tepPairX", this.pairPos.getX());
            tag.setInteger("tepPairY", this.pairPos.getY());
            tag.setInteger("tepPairZ", this.pairPos.getZ());
        }
        if (this.tepLink != null) {
            tag.setInteger("tepLinkX", this.tepLink.getPos().getX());
            tag.setInteger("tepLinkY", this.tepLink.getPos().getY());
            tag.setInteger("tepLinkZ", this.tepLink.getPos().getZ());
        }
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.set = tag.getInteger("set");
        this.type = tag.getInteger("type");
        this.colour = tag.getInteger("colour");
        this.sideOn = tag.getInteger("sideOn");
        this.cHex = tag.getInteger("cHex");
        this.setup = tag.getBoolean("setup");
        this.top = tag.getBoolean("top");
        this.owner = tag.getString("owner");
        if (this.owner.equalsIgnoreCase("")) {
            this.owner = "def";
        }
        this.pairPos = tag.hasKey("tepPairX")
                ? new BlockPos(tag.getInteger("tepPairX"), tag.getInteger("tepPairY"), tag.getInteger("tepPairZ")) : null;
        this.linkPos = tag.hasKey("tepLinkX")
                ? new BlockPos(tag.getInteger("tepLinkX"), tag.getInteger("tepLinkY"), tag.getInteger("tepLinkZ")) : null;
        this.nbt = tag;
        if (this.world != null && this.world.isRemote) {
            // keep references fresh when the server resends the state
            this.tepPair = null;
            this.tepLink = null;
        }
    }
}
