package portalgun;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.relauncher.Side;
import portalgun.entity.EntityPortal;
import portalgun.net.PacketShoot;

@Mod(modid = PortalGunMod.MODID, name = PortalGunMod.NAME, version = PortalGunMod.VERSION, acceptedMinecraftVersions = "[1.12.2]")
public class PortalGunMod {
    public static final String MODID = "portalgun";
    public static final String NAME = "Portal Gun";
    public static final String VERSION = "1.0.0";

    @Mod.Instance(MODID)
    public static PortalGunMod instance;

    @SidedProxy(clientSide = "portalgun.client.ClientProxy", serverSide = "portalgun.CommonProxy")
    public static CommonProxy proxy;

    public static SimpleNetworkWrapper network;

    public static final CreativeTabs TAB = new CreativeTabs("portalgun") {
        @Override
        public ItemStack getTabIconItem() {
            return new ItemStack(ModItems.PORTAL_GUN);
        }
    };

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        network = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
        network.registerMessage(PacketShoot.Handler.class, PacketShoot.class, 0, Side.SERVER);

        EntityRegistry.registerModEntity(new ResourceLocation(MODID, "portal"), EntityPortal.class, "portal", 0, instance, 80, 3, false);

        proxy.preInit();
    }
}
