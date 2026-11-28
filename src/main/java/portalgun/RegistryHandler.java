package portalgun;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID)
public class RegistryHandler {

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(ModBlocks.PORTAL_MOD);
        event.getRegistry().register(ModBlocks.FIZZLER);
        event.getRegistry().register(ModBlocks.AERIAL_FAITH_PLATE);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(ModItems.PORTAL_GUN_BLUE);
        event.getRegistry().register(ModItems.PORTAL_GUN_ORANGE);
        event.getRegistry().register(ModItems.LFB_SINGLE);
        event.getRegistry().register(ModItems.LONG_FALL_BOOTS);
        event.getRegistry().register(ModItems.RECORD_STILL_ALIVE);
        event.getRegistry().register(ModItems.RECORD_RADIO_LOOP);
        event.getRegistry().register(ModItems.RECORD_WANT_YOU_GONE);
        event.getRegistry().register(new ItemBlock(ModBlocks.FIZZLER).setRegistryName(ModBlocks.FIZZLER.getRegistryName()));
        event.getRegistry().register(new ItemBlock(ModBlocks.AERIAL_FAITH_PLATE).setRegistryName(ModBlocks.AERIAL_FAITH_PLATE.getRegistryName()));
    }

    @SubscribeEvent
    public static void registerSounds(RegistryEvent.Register<SoundEvent> event) {
        for (SoundEvent sound : ModSounds.ALL) {
            event.getRegistry().register(sound);
        }
    }
}
