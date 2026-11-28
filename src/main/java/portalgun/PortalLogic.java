package portalgun;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import portalgun.entity.EntityPortal;

public class PortalLogic {
    public static final double RANGE = 128.0D;
    private static final double MAX_SPEED = 2.5D;

    // ================================================================ shooting

    /** color: 0 = blue, 1 = orange. Server side only. */
    public static void shoot(EntityPlayer player, int color) {
        World world = player.world;
        if (world.isRemote) {
            return;
        }
        if (player.getCooldownTracker().hasCooldown(ModItems.PORTAL_GUN)) {
            return;
        }
        player.getCooldownTracker().setCooldown(ModItems.PORTAL_GUN, 8);
        world.playSound(null, player.posX, player.posY, player.posZ,
                color == 0 ? ModSounds.FIRE_BLUE : ModSounds.FIRE_RED, SoundCategory.PLAYERS, 0.6F, 1.0F);

        Vec3d eye = new Vec3d(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3d look = player.getLookVec();
        Vec3d end = eye.addVector(look.x * RANGE, look.y * RANGE, look.z * RANGE);
        RayTraceResult hit = world.rayTraceBlocks(eye, end, false, true, false);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || hit.sideHit == null) {
            invalid(player);
            return;
        }

        EnumFacing n = hit.sideHit;
        BlockPos front = hit.getBlockPos().offset(n);
        Vec3d hv = hit.hitVec;
        EnumFacing up;
        BlockPos c0;
        BlockPos c1;
        if (n.getAxis().isHorizontal()) {
            // wall portal: two cells stacked vertically, centred on the hit point
            up = EnumFacing.UP;
            double f = hv.y - front.getY();
            c0 = f >= 0.5D ? front : front.down();
            c1 = c0.up();
        } else {
            // floor / ceiling portal: two cells along the direction the player is facing
            up = player.getHorizontalFacing();
            double frac;
            if (up.getAxis() == EnumFacing.Axis.X) {
                frac = hv.x - front.getX();
            } else {
                frac = hv.z - front.getZ();
            }
            if (up.getAxisDirection() == EnumFacing.AxisDirection.NEGATIVE) {
                frac = 1.0D - frac;
            }
            if (frac >= 0.5D) {
                c0 = front;
                c1 = front.offset(up);
            } else {
                c0 = front.offset(up.getOpposite());
                c1 = front;
            }
        }

        // both front cells must be open, both back blocks must be solid on the portal face
        EnumFacing back = n.getOpposite();
        BlockPos[] cells = new BlockPos[] {c0, c1};
        for (BlockPos p : cells) {
            if (!world.isBlockLoaded(p) || !isOpen(world, p)) {
                invalid(player);
                return;
            }
            BlockPos bp = p.offset(back);
            IBlockState bs = world.getBlockState(bp);
            if (bs.getBlockFaceShape(world, bp, n) != BlockFaceShape.SOLID) {
                invalid(player);
                return;
            }
        }

        Vec3d nv = EntityPortal.vec(n);
        double cx = (c0.getX() + c1.getX()) / 2.0D + 0.5D - nv.x * 0.5D;
        double cy = (c0.getY() + c1.getY()) / 2.0D + 0.5D - nv.y * 0.5D;
        double cz = (c0.getZ() + c1.getZ()) / 2.0D + 0.5D - nv.z * 0.5D;

        UUID owner = player.getUniqueID();
        List<EntityPortal> replaced = new ArrayList<EntityPortal>();
        for (Entity ent : new ArrayList<Entity>(world.loadedEntityList)) {
            if (!(ent instanceof EntityPortal) || ent.isDead) {
                continue;
            }
            EntityPortal o = (EntityPortal) ent;
            boolean mine = o.getOwnerId().equals(owner);
            if (mine && o.getColor() == color) {
                replaced.add(o);
                continue;
            }
            if (o.getFacing() == n) {
                double dx = o.posX - cx;
                double dy = o.posY - cy;
                double dz = o.posZ - cz;
                double dn = dx * nv.x + dy * nv.y + dz * nv.z;
                double inPlane2 = dx * dx + dy * dy + dz * dz - dn * dn;
                if (Math.abs(dn) < 0.1D && inPlane2 < 1.5D * 1.5D) {
                    invalid(player);
                    return;
                }
            }
        }
        for (EntityPortal old : replaced) {
            old.setDead();
        }

        EntityPortal portal = new EntityPortal(world);
        portal.setPortalData(owner, color, n, up);
        portal.setPosition(cx, cy, cz);
        world.spawnEntity(portal);
        world.playSound(null, cx, cy, cz, color == 0 ? ModSounds.OPEN_BLUE : ModSounds.OPEN_RED, SoundCategory.PLAYERS, 0.7F, 1.0F);
    }

    private static void invalid(EntityPlayer player) {
        player.world.playSound(null, player.posX, player.posY, player.posZ, ModSounds.INVALID, SoundCategory.PLAYERS, 0.5F, 1.0F);
    }

    private static boolean isOpen(World world, BlockPos p) {
        IBlockState s = world.getBlockState(p);
        if (s.getMaterial().isLiquid()) {
            return false;
        }
        AxisAlignedBB bb = s.getCollisionBoundingBox(world, p);
        return bb == null || bb == Block.NULL_AABB;
    }

    /** Removes every portal belonging to the given owner in this world. Returns how many were removed. */
    public static int removeOwnedPortals(World world, UUID owner) {
        int count = 0;
        for (Entity ent : new ArrayList<Entity>(world.loadedEntityList)) {
            if (ent instanceof EntityPortal && !ent.isDead && ((EntityPortal) ent).getOwnerId().equals(owner)) {
                ent.setDead();
                count++;
            }
        }
        return count;
    }

    // ================================================================ teleporting

    private static Vec3d lookVec(float yaw, float pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    /**
     * Maps a vector expressed in portal A's frame to portal B's frame: a 180 degree turn about the up axis,
     * i.e. (right, up, normal) of A becomes (-right, up, -normal) of B.
     */
    public static Vec3d mapVector(Vec3d v, Vec3d rA, Vec3d uA, Vec3d nA, Vec3d rB, Vec3d uB, Vec3d nB) {
        return rB.scale(-v.dotProduct(rA)).add(uB.scale(v.dotProduct(uA))).add(nB.scale(-v.dotProduct(nA)));
    }

    /** Moves the entity from portal A to portal B keeping its relative position, velocity and view direction. */
    public static void teleport(Entity e, EntityPortal from, EntityPortal to) {
        World world = e.world;
        Vec3d nA = from.normalVec();
        Vec3d uA = from.upVec();
        Vec3d rA = from.rightVec();
        Vec3d nB = to.normalVec();
        Vec3d uB = to.upVec();
        Vec3d rB = to.rightVec();

        // velocity: server side player motion is unreliable, so use the movement of the last tick for players
        Vec3d vel;
        if (e instanceof EntityPlayer) {
            vel = new Vec3d(e.posX - e.prevPosX, e.posY - e.prevPosY, e.posZ - e.prevPosZ);
        } else {
            vel = new Vec3d(e.motionX, e.motionY, e.motionZ);
        }

        AxisAlignedBB bb = e.getEntityBoundingBox();
        Vec3d rel = new Vec3d((bb.minX + bb.maxX) * 0.5D - from.posX,
                (bb.minY + bb.maxY) * 0.5D - from.posY,
                (bb.minZ + bb.maxZ) * 0.5D - from.posZ);
        double w = e.width;
        double h = e.height;

        double a = -rel.dotProduct(rA);
        double b = rel.dotProduct(uA);
        double halfR = w / 2.0D;
        double halfU = Math.abs(uB.y) > 0.5D ? h / 2.0D : w / 2.0D;
        double maxA = Math.max(0.0D, 0.5D - halfR);
        double maxB = Math.max(0.0D, 1.0D - halfU);
        a = MathHelper.clamp(a, -maxA, maxA);
        b = MathHelper.clamp(b, -maxB, maxB);
        double halfN = Math.abs(nB.y) > 0.5D ? h / 2.0D : w / 2.0D;
        double clear = halfN + 0.03D;

        // new centre of the entity's bounding box
        double cx = to.posX + rB.x * a + uB.x * b + nB.x * clear;
        double cy = to.posY + rB.y * a + uB.y * b + nB.y * clear;
        double cz = to.posZ + rB.z * a + uB.z * b + nB.z * clear;
        double px = cx;
        double py = cy - h / 2.0D; // posY is the bottom of the bounding box
        double pz = cz;

        // velocity
        Vec3d v2 = mapVector(vel, rA, uA, nA, rB, uB, nB);
        double out = v2.dotProduct(nB);
        double minOut = nB.y > 0.5D ? 0.3D : (nB.y < -0.5D ? 0.1D : 0.25D);
        if (out < minOut) {
            v2 = v2.add(nB.scale(minOut - out));
        }
        double speedSq = v2.dotProduct(v2);
        if (speedSq > MAX_SPEED * MAX_SPEED) {
            v2 = v2.scale(MAX_SPEED / Math.sqrt(speedSq));
        }

        // view direction
        Vec3d look = lookVec(e.rotationYaw, e.rotationPitch);
        Vec3d l2 = mapVector(look, rA, uA, nA, rB, uB, nB);
        float yaw = e.rotationYaw;
        if (l2.x * l2.x + l2.z * l2.z > 1.0E-6D) {
            yaw = (float) Math.toDegrees(Math.atan2(-l2.x, l2.z));
        }
        float pitch = (float) Math.toDegrees(-Math.asin(MathHelper.clamp(l2.y, -1.0D, 1.0D)));

        SoundEvent enter = ModSounds.ENTER;
        SoundEvent exit = ModSounds.EXIT;
        world.playSound(null, e.posX, e.posY, e.posZ, enter, SoundCategory.PLAYERS, 0.6F, 1.0F);

        if (e instanceof EntityPlayerMP) {
            EntityPlayerMP pl = (EntityPlayerMP) e;
            pl.connection.setPlayerLocation(px, py, pz, yaw, pitch);
            pl.motionX = v2.x;
            pl.motionY = v2.y;
            pl.motionZ = v2.z;
            pl.fallDistance = 0.0F;
            pl.connection.sendPacket(new SPacketEntityVelocity(pl.getEntityId(), v2.x, v2.y, v2.z));
        } else {
            e.setLocationAndAngles(px, py, pz, yaw, pitch);
            e.motionX = v2.x;
            e.motionY = v2.y;
            e.motionZ = v2.z;
            e.fallDistance = 0.0F;
            e.velocityChanged = true;
            if (e instanceof EntityLivingBase) {
                EntityLivingBase living = (EntityLivingBase) e;
                living.rotationYawHead = yaw;
                living.prevRotationYawHead = yaw;
                living.renderYawOffset = yaw;
                living.prevRenderYawOffset = yaw;
            }
            if (e instanceof EntityLiving) {
                ((EntityLiving) e).getNavigator().clearPath();
            }
        }
        world.playSound(null, px, py, pz, exit, SoundCategory.PLAYERS, 0.6F, 1.0F);
    }
}
