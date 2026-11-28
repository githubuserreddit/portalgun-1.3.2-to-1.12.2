package portalgun.client;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import portalgun.ModBlocks;
import portalgun.ModItems;
import portalgun.PortalGunMod;
import portalgun.item.ItemPortalGun;
import portalgun.net.PacketShoot;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID, value = Side.CLIENT)
public class ClientEvents {

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        register(ModItems.PORTAL_GUN);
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

    /** Left click in the air with the gun: blue portal. */
    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (event.getItemStack().getItem() instanceof ItemPortalGun) {
            PortalGunMod.network.sendToServer(new PacketShoot(0));
        }
    }

    /** Left click on a block with the gun: blue portal, and never mine the block. */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getWorld().isRemote && event.getItemStack().getItem() instanceof ItemPortalGun) {
            event.setCanceled(true);
            PortalGunMod.network.sendToServer(new PacketShoot(0));
        }
    }
}
