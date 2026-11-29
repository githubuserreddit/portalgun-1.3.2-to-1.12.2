package portalgun.client;

import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import portalgun.CommonProxy;
import portalgun.entity.EntityPortalBall;
import portalgun.tileentity.TileEntityPortalMod;

public class ClientProxy extends CommonProxy {
    @Override
    public void onPortalLinked(TileEntityPortalMod tep) {
        PortalView.markDirty(tep);
    }

    @Override
    public void spawnPortalParticle(net.minecraft.world.World world, double x, double y, double z, int colour) {
        net.minecraft.client.Minecraft.getMinecraft().effectRenderer.addEffect(new ParticlePortal(world, x, y, z, colour));
    }

    @Override
    public void preInit() {
        RenderingRegistry.registerEntityRenderingHandler(EntityPortalBall.class, RenderPortalBall::new);
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityPortalMod.class, new TESRPortalMod());
        ClientEvents.initKeys();
    }
}
