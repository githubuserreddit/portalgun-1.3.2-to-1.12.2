package portalgun;

import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import portalgun.item.ItemLongFallBoots;

@Mod.EventBusSubscriber(modid = PortalGunMod.MODID)
public class CommonEvents {

    /** Long Fall Boots remove fall damage. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        ItemStack boots = event.getEntityLiving().getItemStackFromSlot(EntityEquipmentSlot.FEET);
        if (!boots.isEmpty() && boots.getItem() instanceof ItemLongFallBoots) {
            event.setDamageMultiplier(0.0F);
        }
    }
}
