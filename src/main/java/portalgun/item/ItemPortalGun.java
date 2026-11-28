package portalgun.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import portalgun.PortalGunMod;
import portalgun.PortalLogic;

/** Dual portal gun. Left click = blue portal (sent by the client as a packet), right click = orange portal. */
public class ItemPortalGun extends Item {

    public ItemPortalGun() {
        setRegistryName(PortalGunMod.MODID, "portal_gun");
        setUnlocalizedName(PortalGunMod.MODID + ".portal_gun");
        setCreativeTab(PortalGunMod.TAB);
        setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (hand == EnumHand.MAIN_HAND && !world.isRemote) {
            PortalLogic.shoot(player, 1);
        }
        return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public boolean onBlockStartBreak(ItemStack itemstack, BlockPos pos, EntityPlayer player) {
        return true; // the gun never breaks blocks
    }

    @Override
    public boolean canDestroyBlockInCreative(World world, BlockPos pos, ItemStack stack, EntityPlayer player) {
        return false;
    }

    @Override
    public boolean isFull3D() {
        return true;
    }
}
