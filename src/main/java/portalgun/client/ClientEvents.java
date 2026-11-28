package portalgun.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelBakery;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import portalgun.ModBlocks;
import portalgun.ModItems;
import portalgun.PortalGun;
import portalgun.PortalGunMod;
import portalgun.net.PacketShoot;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, value = Side.CLIENT)
public class ClientEvents {
    private static final String CAT = "key.categories.portalgun";
    // defaults like the original: -100 = left mouse, -99 = right mouse
    public static final KeyBinding SHOOT_BLUE = new KeyBinding("key.portalgun.blue", -100, CAT);
    public static final KeyBinding SHOOT_ORANGE = new KeyBinding("key.portalgun.orange", -99, CAT);
    public static final KeyBinding RESET = new KeyBinding("key.portalgun.reset", Keyboard.KEY_R, CAT);
    private static boolean blueDown;
    private static boolean orangeDown;
    private static boolean resetDown;

    public static void initKeys() {
        ClientRegistry.registerKeyBinding(SHOOT_BLUE);
        ClientRegistry.registerKeyBinding(SHOOT_ORANGE);
        ClientRegistry.registerKeyBinding(RESET);
    }

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        for (int m = 0; m <= 4; m++) {
            int icon = Math.min(m, 3);
            ModelResourceLocation b = new ModelResourceLocation("portalgun:pgb_" + icon, "inventory");
            ModelResourceLocation o = new ModelResourceLocation("portalgun:pgo_" + icon, "inventory");
            ModelBakery.registerItemVariants(ModItems.PORTAL_GUN_BLUE, b);
            ModelBakery.registerItemVariants(ModItems.PORTAL_GUN_ORANGE, o);
            ModelLoader.setCustomModelResourceLocation(ModItems.PORTAL_GUN_BLUE, m, b);
            ModelLoader.setCustomModelResourceLocation(ModItems.PORTAL_GUN_ORANGE, m, o);
        }
        register(ModItems.LFB_SINGLE);
        register(ModItems.LONG_FALL_BOOTS);
        register(ModItems.RECORD_STILL_ALIVE);
        register(ModItems.RECORD_RADIO_LOOP);
        register(ModItems.RECORD_WANT_YOU_GONE);
        register(Item.getItemFromBlock(ModBlocks.FIZZLER));
        register(Item.getItemFromBlock(ModBlocks.AERIAL_FAITH_PLATE));
    }

    private static void register(Item item) {
        ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }

    /** Same edge detection as the original TickHandlerClient: one shot per key press while a gun is held. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        boolean blue = SHOOT_BLUE.isKeyDown();
        boolean orange = SHOOT_ORANGE.isKeyDown();
        boolean reset = RESET.isKeyDown();
        if (mc.player != null && mc.currentScreen == null && PortalGun.isPortalGun(mc.player.getHeldItemMainhand())) {
            if (blue && !blueDown) {
                PortalGunMod.network.sendToServer(new PacketShoot(1));
            }
            if (orange && !orangeDown) {
                PortalGunMod.network.sendToServer(new PacketShoot(2));
            }
            if (reset && !resetDown) {
                PortalGunMod.network.sendToServer(new PacketShoot(3));
            }
        }
        blueDown = blue;
        orangeDown = orange;
        resetDown = reset;
    }

    /** The gun never mines. */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (PortalGun.isPortalGun(event.getItemStack())) {
            event.setCanceled(true);
        }
    }
}
