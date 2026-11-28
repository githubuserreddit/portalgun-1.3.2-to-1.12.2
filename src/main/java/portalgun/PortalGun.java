package portalgun;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import portalgun.entity.EntityPortalBall;
import portalgun.item.ItemPortalGun;
import portalgun.tileentity.TileEntityPortalMod;

/** Shared helpers / state. Mirrors the static helpers of the original PortalGun class. */
public class PortalGun {
    public static final List<TileEntityPortalMod> portalsListServer = new ArrayList<TileEntityPortalMod>();
    public static final List<TileEntityPortalMod> portalsListClient = new ArrayList<TileEntityPortalMod>();

    public static List<TileEntityPortalMod> getPortalsList(World world) {
        return world != null && world.isRemote ? portalsListClient : portalsListServer;
    }

    public static void addPortalToList(TileEntityPortalMod tep) {
        if (tep.top) {
            return;
        }
        List<TileEntityPortalMod> list = getPortalsList(tep.getWorld());
        if (!list.contains(tep)) {
            list.add(tep);
        }
    }

    public static void removePortalFromList(TileEntityPortalMod tep) {
        getPortalsList(tep.getWorld()).remove(tep);
    }

    /** Drops portals of unloaded / removed tile entities from both lists. */
    public static void cleanLists() {
        cleanList(portalsListServer);
        cleanList(portalsListClient);
    }

    private static void cleanList(List<TileEntityPortalMod> list) {
        for (Iterator<TileEntityPortalMod> it = list.iterator(); it.hasNext(); ) {
            TileEntityPortalMod t = it.next();
            if (t.isInvalid() || t.getWorld() == null) {
                it.remove();
            }
        }
    }

    public static void clearAll() {
        portalsListServer.clear();
        portalsListClient.clear();
    }

    // ------------------------------------------------------------------ gun helpers

    /** Original getOwnerName(ItemStack): damage 0 = "def", 1 = "coopA", 2 = "coopB", 3 = the holder's name (bacon gun). */
    public static String getOwnerName(ItemStack is, EntityPlayer holder) {
        if (is == null || is.isEmpty()) {
            return "def";
        }
        int d = is.getItemDamage();
        if (d == 1) {
            return "coopA";
        }
        if (d == 2) {
            return "coopB";
        }
        if (d == 3 && holder != null) {
            return holder.getName();
        }
        return "def";
    }

    public static String getOwnerName(EntityPlayer player) {
        return getOwnerName(player.getHeldItemMainhand(), player);
    }

    public static boolean isPortalGun(ItemStack is) {
        return is != null && !is.isEmpty() && is.getItem() instanceof ItemPortalGun;
    }

    public static int getCHex(String ownerAndColour) {
        Integer v = Settings.cHex.get(ownerAndColour);
        if (v == null) {
            // players use the bacon colours, unless the player set their own
            v = Settings.cHex.get(ownerAndColour.endsWith("2") ? "coopB2" : "coopB1");
        }
        return v == null ? 0 : v.intValue();
    }

    // ------------------------------------------------------------------ shooting (server)

    /**
     * Port of MapPacketHandler case 0: the player pressed the blue (colour 1) or orange (colour 2) button.
     */
    public static void shoot(EntityPlayerMP player, int colour) {
        ItemStack is = player.getHeldItemMainhand();
        if (!isPortalGun(is) || (colour != 1 && colour != 2)) {
            return;
        }
        int dmg = is.getItemDamage();
        boolean blue = ((ItemPortalGun) is.getItem()).isBlue();
        if (dmg > 4) {
            return;
        }
        if (dmg == 4 && ((colour == 1 && !blue) || (colour == 2 && blue))) {
            return; // a half gun only fires its own colour
        }
        World world = player.world;
        EntityPortalBall ball = new EntityPortalBall(world, player, colour, getOwnerName(player));
        world.spawnEntity(ball);
        if (dmg != 4) {
            // the gun swaps between its blue and orange form depending on the last shot
            if (colour == 1 && !blue) {
                player.inventory.setInventorySlotContents(player.inventory.currentItem, new ItemStack(ModItems.PORTAL_GUN_BLUE, 1, dmg));
            } else if (colour == 2 && blue) {
                player.inventory.setInventorySlotContents(player.inventory.currentItem, new ItemStack(ModItems.PORTAL_GUN_ORANGE, 1, dmg));
            }
        }
        ModSounds.play(world, player, colour == 1 ? "pg.wpn_portal_gun_fire_b" : "pg.wpn_portal_gun_fire_r", 0.3F, 1.0F);
    }

    /** Port of MapPacketHandler case 1: remove every portal of the held gun's owner. */
    public static void resetPortals(EntityPlayerMP player) {
        ItemStack is = player.getHeldItemMainhand();
        if (!isPortalGun(is) || is.getItemDamage() == 4) {
            return;
        }
        String owner = getOwnerName(player);
        int dim = player.world.provider.getDimension();
        boolean any = false;
        for (int i = portalsListServer.size() - 1; i >= 0; i--) {
            if (i >= portalsListServer.size()) {
                continue;
            }
            TileEntityPortalMod tep = portalsListServer.get(i);
            if (tep.getWorld() == null || tep.getWorld().isRemote || tep.getWorld().provider.getDimension() != dim
                    || !tep.owner.equalsIgnoreCase(owner)) {
                continue;
            }
            tep.remove();
            portalsListServer.remove(tep);
            any = true;
        }
        if (any) {
            ModSounds.play(player.world, player, "pg.wpn_portal_reset_", 0.3F, 1.0F);
        }
    }

    // ------------------------------------------------------------------ velocity

    // The server does not simulate player motion, so the movement of the last tick is tracked instead.
    private static final Map<UUID, double[]> PLAYER_VEL = new HashMap<UUID, double[]>();
    private static final Map<UUID, double[]> PLAYER_LAST = new HashMap<UUID, double[]>();

    /** Call once per server tick for every player (start of the player tick). */
    public static void tickPlayer(EntityPlayerMP p) {
        UUID id = p.getUniqueID();
        double[] last = PLAYER_LAST.get(id);
        if (last != null) {
            PLAYER_VEL.put(id, new double[] {p.posX - last[0], p.posY - last[1], p.posZ - last[2]});
        }
        PLAYER_LAST.put(id, new double[] {p.posX, p.posY, p.posZ});
    }

    public static void setVelocity(EntityPlayer p, double vx, double vy, double vz) {
        PLAYER_VEL.put(p.getUniqueID(), new double[] {vx, vy, vz});
        PLAYER_LAST.put(p.getUniqueID(), new double[] {p.posX, p.posY, p.posZ});
    }

    public static void forgetPlayer(EntityPlayer p) {
        PLAYER_VEL.remove(p.getUniqueID());
        PLAYER_LAST.remove(p.getUniqueID());
        LAST_EXIT.remove(p.getUniqueID());
    }

    // Speed a player left a floor portal with, and when. See TileEntityPortalMod (floor -> floor).
    private static final Map<UUID, double[]> LAST_EXIT = new HashMap<UUID, double[]>();

    /** Speed (blocks/tick, upwards) the player last left a floor portal with, if that was recent; else 0. */
    public static double recallExitSpeed(EntityPlayer p, long worldTime) {
        double[] e = LAST_EXIT.get(p.getUniqueID());
        return e != null && worldTime - e[1] < 100.0D ? e[0] : 0.0D;
    }

    public static void rememberExitSpeed(EntityPlayer p, double speed, long worldTime) {
        LAST_EXIT.put(p.getUniqueID(), new double[] {speed, worldTime});
    }

    public static double[] getVelocity(Entity e) {
        if (e instanceof EntityPlayer) {
            double[] v = PLAYER_VEL.get(e.getUniqueID());
            return v != null ? new double[] {v[0], v[1], v[2]} : new double[] {0.0D, 0.0D, 0.0D};
        }
        return new double[] {e.motionX, e.motionY, e.motionZ};
    }

    // ------------------------------------------------------------------ misc

    /** Old (1.3.2) entity "yOffset": posY used to be the eye position for players. Converts between the two conventions. */
    public static double yOffset(Entity e) {
        if (e instanceof EntityPlayer) {
            return 1.62D;
        }
        if (e instanceof EntityItem) {
            return e.height / 2.0F;
        }
        return 0.0D;
    }

    /** Original forceJump(EntityLiving): push a mob off the floor so it leaves a floor portal. */
    public static void forceJump(EntityLivingBase e) {
        if (e.motionY < 0.42D) {
            e.motionY = 0.42D;
        }
        e.onGround = false;
        e.velocityChanged = true;
    }

    /** Removes all portals of an owner in the given world. Returns how many halves were removed. */
    public static int removeOwnedPortals(World world, String owner) {
        int n = 0;
        int dim = world.provider.getDimension();
        for (int i = portalsListServer.size() - 1; i >= 0; i--) {
            if (i >= portalsListServer.size()) {
                continue;
            }
            TileEntityPortalMod tep = portalsListServer.get(i);
            if (tep.getWorld() == null || tep.getWorld().provider.getDimension() != dim || !tep.owner.equalsIgnoreCase(owner)) {
                continue;
            }
            tep.remove();
            portalsListServer.remove(tep);
            n++;
        }
        return n;
    }

    /** Fizzler: removes the portals of every gun the player carries (modes 2-4 and 6 also eat inventory in the original; not ported yet). */
    public static int fizzlePlayer(EntityPlayer player) {
        int n = 0;
        java.util.Set<String> owners = new java.util.HashSet<String>();
        for (ItemStack is : player.inventory.mainInventory) {
            if (isPortalGun(is)) {
                owners.add(getOwnerName(is, player));
            }
        }
        for (String o : owners) {
            n += removeOwnedPortals(player.world, o);
        }
        return n;
    }
}
