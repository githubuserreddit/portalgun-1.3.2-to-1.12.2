package portalgun;

import net.minecraft.world.World;

public class CommonProxy {
    public void preInit() {
    }

    /** Client only: coloured dots for a portal ball that hit something it cannot place a portal on. */
    public void spawnPortalParticle(World world, double x, double y, double z, int colour) {
    }

    /** Client only: a portal just got linked (used for the static see-through mode). */
    public void onPortalLinked(portalgun.tileentity.TileEntityPortalMod tep) {
    }
}
