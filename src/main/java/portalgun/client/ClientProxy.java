package portalgun.client;

import net.minecraftforge.fml.client.registry.RenderingRegistry;
import portalgun.CommonProxy;
import portalgun.entity.EntityPortal;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        RenderingRegistry.registerEntityRenderingHandler(EntityPortal.class, RenderPortal::new);
    }
}
