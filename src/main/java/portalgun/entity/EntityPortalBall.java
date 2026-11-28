package portalgun.entity;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import portalgun.ModBlocks;
import portalgun.ModSounds;
import portalgun.PortalGun;
import portalgun.Settings;
import portalgun.block.BlockPortalMod;
import portalgun.tileentity.TileEntityPortalMod;

/** The projectile a portal gun fires. Moves 5 blocks per tick in 5 one-block steps. Port of EntityPortalBall. */
public class EntityPortalBall extends Entity {
    private static final DataParameter<Integer> RENDER_COLOUR = EntityDataManager.<Integer>createKey(EntityPortalBall.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> TYPE = EntityDataManager.<Integer>createKey(EntityPortalBall.class, DataSerializers.VARINT);
    private static final DataParameter<String> OWNER = EntityDataManager.<String>createKey(EntityPortalBall.class, DataSerializers.STRING);

    public EntityPortalBall(World world) {
        super(world);
        this.setSize(0.5F, 0.5F);
        this.ignoreFrustumCheck = true;
        this.noClip = true;
    }

    public EntityPortalBall(World world, EntityLivingBase shooter, int type, String owner) {
        this(world);
        this.setType(type);
        this.setOwner(owner);
        this.setRendColour(PortalGun.getCHex(owner + type));
        float yaw = shooter.rotationYaw;
        float pitch = shooter.rotationPitch;
        this.setLocationAndAngles(shooter.posX, shooter.posY + shooter.getEyeHeight() + 0.01D, shooter.posZ, yaw, pitch);
        this.posX -= MathHelper.cos(yaw / 180.0F * (float) Math.PI) * 0.16F;
        this.posZ -= MathHelper.sin(yaw / 180.0F * (float) Math.PI) * 0.16F;
        this.setPosition(this.posX, this.posY, this.posZ);
        this.motionX = -MathHelper.sin(yaw / 180.0F * (float) Math.PI) * MathHelper.cos(pitch / 180.0F * (float) Math.PI);
        this.motionZ = MathHelper.cos(yaw / 180.0F * (float) Math.PI) * MathHelper.cos(pitch / 180.0F * (float) Math.PI);
        this.motionY = -MathHelper.sin(pitch / 180.0F * (float) Math.PI);
        this.setHeading(this.motionX, this.motionY, this.motionZ, 5.0F);
    }

    @Override
    protected void entityInit() {
        this.dataManager.register(RENDER_COLOUR, Integer.valueOf(361215));
        this.dataManager.register(TYPE, Integer.valueOf(1));
        this.dataManager.register(OWNER, "def");
    }

    public int getRendColour() {
        return this.dataManager.get(RENDER_COLOUR).intValue();
    }

    public void setRendColour(int i) {
        this.dataManager.set(RENDER_COLOUR, Integer.valueOf(i));
    }

    public int getType() {
        return this.dataManager.get(TYPE).intValue();
    }

    public void setType(int i) {
        this.dataManager.set(TYPE, Integer.valueOf(i));
    }

    public String getOwner() {
        return this.dataManager.get(OWNER);
    }

    public void setOwner(String s) {
        this.dataManager.set(OWNER, s);
    }

    public void setHeading(double x, double y, double z, float speed) {
        float len = MathHelper.sqrt(x * x + y * y + z * z);
        x = x / len * speed;
        y = y / len * speed;
        z = z / len * speed;
        this.motionX = x;
        this.motionY = y;
        this.motionZ = z;
        float h = MathHelper.sqrt(x * x + z * z);
        this.prevRotationYaw = this.rotationYaw = (float) (Math.atan2(x, z) * 180.0D / Math.PI);
        this.prevRotationPitch = this.rotationPitch = (float) (Math.atan2(y, h) * 180.0D / Math.PI);
    }

    @Override
    public void setVelocity(double x, double y, double z) {
        this.motionX = x;
        this.motionY = y;
        this.motionZ = z;
    }

    // ------------------------------------------------------------------ placing the portal

    private boolean canPlace(BlockPos pos, EnumFacing side) {
        if (!this.world.isBlockLoaded(pos)) {
            return false;
        }
        IBlockState s = this.world.getBlockState(pos);
        Block b = s.getBlock();
        if (b != Blocks.AIR && !b.isReplaceable(this.world, pos)) {
            return false;
        }
        return BlockPortalMod.canPlacePortalOn(this.world, pos, side);
    }

    /** Removes a portal block at pos if it would be replaced by this ball's portal. */
    private void checkForRemovablePortal(BlockPos pos) {
        if (this.world.isRemote) {
            return;
        }
        if (this.world.getBlockState(pos).getBlock() == ModBlocks.PORTAL_MOD) {
            TileEntity te = this.world.getTileEntity(pos);
            if (te instanceof TileEntityPortalMod) {
                TileEntityPortalMod tep = (TileEntityPortalMod) te;
                if (tep.setup && (tep.colour == this.getType() || !tep.owner.equalsIgnoreCase(this.getOwner()))) {
                    tep.remove();
                }
            }
        }
    }

    private TileEntityPortalMod blockFor(BlockPos pos) {
        if (this.world.getBlockState(pos).getBlock() != ModBlocks.PORTAL_MOD) {
            this.world.setBlockState(pos, ModBlocks.PORTAL_MOD.getDefaultState(), 2);
        }
        TileEntity te = this.world.getTileEntity(pos);
        return te instanceof TileEntityPortalMod ? (TileEntityPortalMod) te : null;
    }

    private boolean place(BlockPos bottom, BlockPos topPos, int ptype, int side, int yawDir) {
        // bottom/topPos: the two cells; the "top" flag goes to topPos
        if (this.world.isRemote) {
            return true;
        }
        TileEntityPortalMod a = blockFor(bottom);
        TileEntityPortalMod b = blockFor(topPos);
        if (a == null || b == null) {
            return false;
        }
        a.setupType(ptype, side, yawDir, this.getType(), false, b, this.getOwner());
        b.setupType(ptype, side, yawDir, this.getType(), true, a, this.getOwner());
        a.findLink();
        a.sync();
        b.sync();
        return true;
    }

    /** Port of spawnBlock. pos = block that was hit, side = the face that was hit. */
    public boolean spawnBlock(BlockPos hit, IBlockState hitState, EnumFacing sideFacing) {
        int side = sideFacing.getIndex();
        if (hit.getY() < 0 || (hit.getY() == 0 && side == 0)) {
            this.setDead();
            return false;
        }
        Block hb = hitState.getBlock();
        if (hb == Blocks.VINE || hb == Blocks.TALLGRASS) {
            return false;
        }
        this.setDead();
        int ptype = side == 0 ? 0 : (side == 1 ? 1 : 2);
        BlockPos p = hit.offset(sideFacing);

        if (side <= 1) {
            int yawDir = MathHelper.floor((this.rotationYaw + 180.0F) * 4.0F / 360.0F - 0.5D) & 3;
            BlockPos dir;
            if (yawDir == 0) {
                dir = new BlockPos(-1, 0, 0);
            } else if (yawDir == 1) {
                dir = new BlockPos(0, 0, 1);
            } else if (yawDir == 2) {
                dir = new BlockPos(1, 0, 0);
            } else {
                dir = new BlockPos(0, 0, -1);
            }
            this.checkForRemovablePortal(p);
            if (!canPlace(p, sideFacing)) {
                return false;
            }
            BlockPos q = p.add(dir);
            this.checkForRemovablePortal(q);
            if (canPlace(q, sideFacing)) {
                return place(p, q, ptype, side, yawDir);
            }
            q = p.subtract(dir);
            this.checkForRemovablePortal(q);
            if (canPlace(q, sideFacing)) {
                return place(q, p, ptype, side, yawDir);
            }
            return false;
        }

        this.checkForRemovablePortal(p);
        if (!canPlace(p, sideFacing)) {
            return false;
        }
        BlockPos below = p.down();
        this.checkForRemovablePortal(below);
        if (canPlace(below, sideFacing)) {
            return place(below, p, ptype, side, 0);
        }
        BlockPos above = p.up();
        this.checkForRemovablePortal(above);
        if (canPlace(above, sideFacing)) {
            return place(p, above, ptype, side, 0);
        }
        return false;
    }

    // ------------------------------------------------------------------ flight

    @Override
    public void onUpdate() {
        super.onUpdate();
        double mX = this.motionX / 5.0D;
        double mY = this.motionY / 5.0D;
        double mZ = this.motionZ / 5.0D;
        for (int ii = 0; ii < 5; ++ii) {
            BlockPos here = new BlockPos(this.posX, this.posY, this.posZ);
            if (this.world.isBlockLoaded(here) && this.world.getBlockState(here).getBlock() == ModBlocks.FIZZLER) {
                this.setDead();
                if (this.world.isRemote) {
                    for (int i = 0; i < 35; ++i) {
                        spawnFizzleParticle(this.posX, this.posY, this.posZ);
                    }
                }
                ModSounds.play(this.world, this, "pg.portal_invalid_", 0.4F, 1.0F);
                return;
            }
            Vec3d from = new Vec3d(this.posX, this.posY, this.posZ);
            Vec3d to = new Vec3d(this.posX + mX, this.posY + mY, this.posZ + mZ);
            RayTraceResult hit = this.world.rayTraceBlocks(from, to, false, true, false);
            if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) {
                BlockPos hp = hit.getBlockPos();
                IBlockState hs = this.world.getBlockState(hp);
                Block hb = hs.getBlock();
                boolean glass = hb == Blocks.GLASS || hb == Blocks.STAINED_GLASS || hb == Blocks.GLASS_PANE || hb == Blocks.STAINED_GLASS_PANE;
                if ((glass && Settings.canShootPortalsThroughGlass == 1) || hb == Blocks.IRON_BARS) {
                    this.setPosition(hit.hitVec.x + mX / 4.0D, hit.hitVec.y + mY / 4.0D, hit.hitVec.z + mZ / 4.0D);
                    break;
                }
                if (!this.spawnBlock(hp, hs, hit.sideHit)) {
                    if (this.world.isRemote) {
                        for (int i = 0; i < 35; ++i) {
                            spawnFizzleParticle(hit.hitVec.x, hit.hitVec.y, hit.hitVec.z);
                        }
                    }
                    ModSounds.play(this.world, this, "pg.portal_invalid_", 0.4F, 1.0F);
                    break;
                }
                if (!this.world.isRemote) {
                    ModSounds.play(this.world, this, this.getType() == 1 ? "pg.portal_open_blue_" : "pg.portal_open_red_", 0.3F, 1.0F);
                }
                break;
            }
            this.posX += mX;
            this.posY += mY;
            this.posZ += mZ;
            this.setPosition(this.posX, this.posY, this.posZ);
            if (this.isInWater()) {
                for (int k = 0; k < 4; ++k) {
                    this.world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, this.posX - this.motionX * 0.25D, this.posY - this.motionY * 0.25D,
                            this.posZ - this.motionZ * 0.25D, this.motionX, this.motionY, this.motionZ);
                }
                this.setDead();
                break;
            }
            if (this.world.getBlockState(new BlockPos(this.posX, this.posY, this.posZ)).getMaterial() == Material.LAVA) {
                this.setDead();
                break;
            }
            if (this.posY < -64.0D || this.posY > 600.0D) {
                this.setDead();
                break;
            }
        }
        float h = MathHelper.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
        this.rotationYaw = (float) (Math.atan2(this.motionX, this.motionZ) * 180.0D / Math.PI);
        this.rotationPitch = (float) (Math.atan2(this.motionY, h) * 180.0D / Math.PI);
    }

    private void spawnFizzleParticle(double x, double y, double z) {
        this.world.spawnParticle(EnumParticleTypes.REDSTONE, x + (this.rand.nextDouble() - 0.5D) * 0.3D,
                y + (this.rand.nextDouble() - 0.5D) * 0.3D, z + (this.rand.nextDouble() - 0.5D) * 0.3D, 0.0D, 0.0D, 0.0D);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
    }

    @Override
    public boolean writeToNBTOptional(NBTTagCompound tag) {
        return false; // never saved: a ball only lives for a moment
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public float getEyeHeight() {
        return 0.0F;
    }
}
