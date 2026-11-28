package portalgun;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import portalgun.entity.EntityPortalBall;
import portalgun.net.PacketShoot;
import portalgun.tileentity.TileEntityPortalMod;

@Mod(modid = PortalGunMod.MODID, name = PortalGunMod.NAME, version = PortalGunMod.VERSION, acceptedMinecraftVersions = "[1.12.2]")
public class PortalGunMod {
    public static final String MODID = "portalgun";
    public static final String NAME = "Portal Gun";
    public static final String VERSION = "1.3.2.2-1.12.2";

    @Mod.Instance(MODID)
    public static PortalGunMod instance;

    @SidedProxy(clientSide = "portalgun.client.ClientProxy", serverSide = "portalgun.CommonProxy")
    public static CommonProxy proxy;

    public static SimpleNetworkWrapper network;

    public static final CreativeTabs TAB = new CreativeTabs("portalgun") {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(ModItems.PORTAL_GUN_BLUE, 1, 0);
        }
    };

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Settings.load(event.getSuggestedConfigurationFile());
        network = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
        network.registerMessage(PacketShoot.Handler.class, PacketShoot.class, 0, Side.SERVER);
        GameRegistry.registerTileEntity(TileEntityPortalMod.class, new ResourceLocation(MODID, "portal_tile_entity"));
        EntityRegistry.registerModEntity(new ResourceLocation(MODID, "portal_entityball"), EntityPortalBall.class, "portal_entityball", 82, instance, 160, 1, true);
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // a portal gun melts down into a half gun (original furnace recipes)
        GameRegistry.addSmelting(new ItemStack(ModItems.PORTAL_GUN_BLUE, 1, 0), new ItemStack(ModItems.PORTAL_GUN_BLUE, 1, 4), 0.0F);
        GameRegistry.addSmelting(new ItemStack(ModItems.PORTAL_GUN_ORANGE, 1, 0), new ItemStack(ModItems.PORTAL_GUN_ORANGE, 1, 4), 0.0F);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        PortalGun.clearAll();
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        PortalGun.clearAll();
    }
}
