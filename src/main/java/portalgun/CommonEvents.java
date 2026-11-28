package portalgun;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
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

    /** Nobody melees with a portal gun (original EventHandler). */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (PortalGun.isPortalGun(event.getEntityPlayer().getHeldItemMainhand())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START || event.player.world.isRemote || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP p = (EntityPlayerMP) event.player;
        PortalGun.tickPlayer(p);
        if (Settings.autoMergeGuns == 1 && p.ticksExisted % 20 == 0) {
            mergeHalfGuns(p);
        }
    }

    /** A blue and an orange half gun in the inventory are merged into a whole gun (TickHandlerServer). */
    private static void mergeHalfGuns(EntityPlayerMP p) {
        int blue = -1;
        int orange = -1;
        for (int i = 0; i < p.inventory.mainInventory.size(); i++) {
            ItemStack is = p.inventory.mainInventory.get(i);
            if (is.isEmpty() || !(is.getItem() instanceof portalgun.item.ItemPortalGun) || is.getItemDamage() != 4) {
                continue;
            }
            if (((portalgun.item.ItemPortalGun) is.getItem()).isBlue()) {
                if (blue == -1) {
                    blue = i;
                }
            } else if (orange == -1) {
                orange = i;
            }
        }
        if (blue != -1 && orange != -1) {
            p.inventory.mainInventory.set(Math.min(blue, orange), new ItemStack(ModItems.PORTAL_GUN_BLUE, 1, 0));
            p.inventory.mainInventory.set(Math.max(blue, orange), ItemStack.EMPTY);
            p.inventoryContainer.detectAndSendChanges();
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PortalGun.forgetPlayer(event.player);
    }
}
