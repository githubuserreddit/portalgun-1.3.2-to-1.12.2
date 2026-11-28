package portalgun.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;
import portalgun.ModSounds;
import portalgun.PortalLogic;

/**
 * A single portal (1 wide, 2 tall) lying flat on a block face.
 * The entity position is the centre of the portal, exactly on the wall plane.
 * facing = the wall normal (points out of the wall, into the room), up = the portal's long axis.
 * right = up x facing. Frames are always right handed: (right, up, facing).
 */
public class EntityPortal extends Entity {
    private static final DataParameter<Integer> COLOR = EntityDataManager.<Integer>createKey(EntityPortal.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> FACING = EntityDataManager.<Integer>createKey(EntityPortal.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> UP = EntityDataManager.<Integer>createKey(EntityPortal.class, DataSerializers.VARINT);

    /** entity uuid -> uuid of the portal it just came out of. Prevents instantly walking back in. Server thread only. */
    private static final Map<UUID, UUID> LOCKS = new HashMap<UUID, UUID>();

    private UUID ownerId = new UUID(0L, 0L);

    public EntityPortal(World world) {
        super(world);
        this.setSize(2.0F, 2.0F);
        this.noClip = true;
        this.ignoreFrustumCheck = true;
    }

    @Override
    protected void entityInit() {
        this.dataManager.register(COLOR, Integer.valueOf(0));
        this.dataManager.register(FACING, Integer.valueOf(EnumFacing.NORTH.getIndex()));
        this.dataManager.register(UP, Integer.valueOf(EnumFacing.UP.getIndex()));
    }

    // ---------------------------------------------------------------- data

    public void setPortalData(UUID owner, int color, EnumFacing facing, EnumFacing up) {
        this.ownerId = owner;
        this.dataManager.set(COLOR, Integer.valueOf(color));
        this.dataManager.set(FACING, Integer.valueOf(facing.getIndex()));
        this.dataManager.set(UP, Integer.valueOf(up.getIndex()));
    }

    public UUID getOwnerId() {
        return this.ownerId;
    }

    public int getColor() {
        return this.dataManager.get(COLOR).intValue();
    }

    public EnumFacing getFacing() {
        return EnumFacing.getFront(this.dataManager.get(FACING).intValue());
    }

    public EnumFacing getUp() {
        return EnumFacing.getFront(this.dataManager.get(UP).intValue());
    }

    public static Vec3d vec(EnumFacing f) {
        Vec3i v = f.getDirectionVec();
        return new Vec3d(v.getX(), v.getY(), v.getZ());
    }

    public Vec3d normalVec() {
        return vec(getFacing());
    }

    public Vec3d upVec() {
        return vec(getUp());
    }

    public Vec3d rightVec() {
        return upVec().crossProduct(normalVec());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound c) {
        UUID owner = c.hasUniqueId("PortalOwner") ? c.getUniqueId("PortalOwner") : new UUID(0L, 0L);
        setPortalData(owner, c.getInteger("PortalColor"),
                EnumFacing.getFront(c.getInteger("PortalFacing")),
                EnumFacing.getFront(c.getInteger("PortalUp")));
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound c) {
        c.setUniqueId("PortalOwner", this.ownerId);
        c.setInteger("PortalColor", getColor());
        c.setInteger("PortalFacing", getFacing().getIndex());
        c.setInteger("PortalUp", getUp().getIndex());
    }

    // ---------------------------------------------------------------- misc entity behaviour

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source == DamageSource.OUT_OF_WORLD) {
            this.setDead(); // allows /kill
            return true;
        }
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    // ---------------------------------------------------------------- server logic

    @Override
    public void onUpdate() {
        if (this.world.isRemote) {
            return;
        }
        if (this.world.getTotalWorldTime() % 20L == 0L && !isSupported()) {
            fizzle();
            return;
        }
        teleportNearbyEntities();
    }

    public void fizzle() {
        this.world.playSound(null, this.posX, this.posY, this.posZ, ModSounds.FIZZLE, SoundCategory.PLAYERS, 0.5F, 1.0F);
        this.setDead();
    }

    /** True while both blocks behind the portal are still solid on the face the portal sits on. */
    private boolean isSupported() {
        Vec3d n = normalVec();
        Vec3d u = upVec();
        EnumFacing face = getFacing();
        for (int s = -1; s <= 1; s += 2) {
            double x = this.posX + u.x * 0.5 * s - n.x * 0.5;
            double y = this.posY + u.y * 0.5 * s - n.y * 0.5;
            double z = this.posZ + u.z * 0.5 * s - n.z * 0.5;
            BlockPos bp = new BlockPos(x, y, z);
            if (!this.world.isBlockLoaded(bp)) {
                continue;
            }
            IBlockState state = this.world.getBlockState(bp);
            if (state.getBlockFaceShape(this.world, bp, face) != BlockFaceShape.SOLID) {
                return false;
            }
        }
        return true;
    }

    private AxisAlignedBB zoneBox() {
        Vec3d n = normalVec();
        Vec3d u = upVec();
        Vec3d r = rightVec();
        Vec3d c = new Vec3d(this.posX, this.posY, this.posZ);
        Vec3d p1 = c.subtract(r.scale(0.9)).subtract(u.scale(1.4));
        Vec3d p2 = c.add(r.scale(0.9)).add(u.scale(1.4)).add(n.scale(1.5));
        return new AxisAlignedBB(p1.x, p1.y, p1.z, p2.x, p2.y, p2.z);
    }

    /** Is the entity pressed against (or inside) the portal opening? */
    private boolean isTouching(Entity e) {
        AxisAlignedBB bb = e.getEntityBoundingBox();
        double dmin; // distance from the wall plane to the nearest face of the entity, measured along the normal
        switch (getFacing()) {
            case UP:
                dmin = bb.minY - this.posY;
                break;
            case DOWN:
                dmin = this.posY - bb.maxY;
                break;
            case NORTH:
                dmin = this.posZ - bb.maxZ;
                break;
            case SOUTH:
                dmin = bb.minZ - this.posZ;
                break;
            case WEST:
                dmin = this.posX - bb.maxX;
                break;
            default: // EAST
                dmin = bb.minX - this.posX;
                break;
        }
        if (dmin < -0.3D || dmin > 0.12D) {
            return false;
        }
        Vec3d rel = new Vec3d((bb.minX + bb.maxX) * 0.5D - this.posX,
                (bb.minY + bb.maxY) * 0.5D - this.posY,
                (bb.minZ + bb.maxZ) * 0.5D - this.posZ);
        double a = rel.dotProduct(rightVec());
        double b = rel.dotProduct(upVec());
        return Math.abs(a) <= 0.65D && Math.abs(b) <= 1.2D;
    }

    private EntityPortal findPartner() {
        for (Entity ent : this.world.loadedEntityList) {
            if (ent instanceof EntityPortal && ent != this && !ent.isDead) {
                EntityPortal p = (EntityPortal) ent;
                if (p.getColor() != getColor() && p.ownerId.equals(this.ownerId)) {
                    return p;
                }
            }
        }
        return null;
    }

    private void teleportNearbyEntities() {
        List<Entity> list = this.world.getEntitiesWithinAABB(Entity.class, zoneBox());
        Set<UUID> touching = new HashSet<UUID>();
        EntityPortal partner = null;
        boolean partnerSearched = false;

        for (Entity e : list) {
            if (e instanceof EntityPortal || e.isDead || e.isRiding() || !e.getPassengers().isEmpty()) {
                continue;
            }
            if (e instanceof EntityPlayer && ((EntityPlayer) e).isSpectator()) {
                continue;
            }
            if (!isTouching(e)) {
                continue;
            }
            touching.add(e.getUniqueID());
            UUID lock = LOCKS.get(e.getUniqueID());
            if (lock != null && lock.equals(this.getUniqueID())) {
                continue; // just came out of this portal, wait until it has left
            }
            if (!partnerSearched) {
                partner = findPartner();
                partnerSearched = true;
            }
            if (partner == null) {
                continue;
            }
            PortalLogic.teleport(e, this, partner);
            LOCKS.put(e.getUniqueID(), partner.getUniqueID());
        }

        // release locks for entities that have left this portal's opening
        Iterator<Map.Entry<UUID, UUID>> it = LOCKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UUID> en = it.next();
            if (en.getValue().equals(this.getUniqueID()) && !touching.contains(en.getKey())) {
                it.remove();
            }
        }
        if (LOCKS.size() > 4096) {
            LOCKS.clear();
        }
    }
}
