package portalgun.item;

import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraftforge.common.util.EnumHelper;
import portalgun.PortalGunMod;

public class ItemLongFallBoots extends ItemArmor {
    public static final ItemArmor.ArmorMaterial MATERIAL = EnumHelper.addArmorMaterial(
            "PORTALGUN_LFB", PortalGunMod.MODID + ":lfb", 40, new int[] {2, 0, 0, 0}, 12,
            SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0.0F);

    public ItemLongFallBoots() {
        super(MATERIAL, 0, EntityEquipmentSlot.FEET);
        setRegistryName(PortalGunMod.MODID, "long_fall_boots");
        setUnlocalizedName(PortalGunMod.MODID + ".long_fall_boots");
        setCreativeTab(PortalGunMod.TAB);
    }
}
