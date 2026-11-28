package portalgun.item;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayer;
import portalgun.PortalGunMod;

/**
 * The portal gun. There are two items like in the original: the "blue" one and the "orange" one, which is simply the same gun
 * after its last shot was orange. Damage: 0 = default colours, 1 = co-op A, 2 = co-op B, 3 = bacon gun (player colours),
 * 4 = half gun (fires only the colour of its item).
 */
public class ItemPortalGun extends Item {
    private final boolean blue;

    public ItemPortalGun(boolean blue) {
        this.blue = blue;
        setRegistryName(PortalGunMod.MODID, blue ? "portal_gun_blue" : "portal_gun_orange");
        setTranslationKey(PortalGunMod.MODID + ".portal_gun");
        setMaxStackSize(1);
        setHasSubtypes(true);
        setMaxDamage(0);
        if (blue) {
            setCreativeTab(PortalGunMod.TAB);
        }
    }

    public boolean isBlue() {
        return this.blue;
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (this.blue && this.isInCreativeTab(tab)) {
            for (int i = 0; i < 4; i++) {
                items.add(new ItemStack(this, 1, i));
            }
        }
    }

    @Override
    public boolean onBlockStartBreak(ItemStack itemstack, BlockPos pos, EntityPlayer player) {
        return true;
    }

    @Override
    public boolean canDestroyBlockInCreative(net.minecraft.world.World world, BlockPos pos, ItemStack stack, EntityPlayer player) {
        return false;
    }

    /** The gun swaps between its blue and orange item while shooting; that must not replay the equip animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        if (!slotChanged && oldStack.getItem() instanceof ItemPortalGun && newStack.getItem() instanceof ItemPortalGun) {
            return oldStack.getItemDamage() != newStack.getItemDamage();
        }
        return super.shouldCauseReequipAnimation(oldStack, newStack, slotChanged);
    }

    @Override
    public boolean isFull3D() {
        return true;
    }
}
