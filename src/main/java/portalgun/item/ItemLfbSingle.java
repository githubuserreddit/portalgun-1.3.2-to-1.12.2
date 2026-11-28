package portalgun.item;

import net.minecraft.item.Item;
import portalgun.PortalGunMod;

/** A single Long Fall Boot (original ItemPlaceholder). Two of them craft the armor. */
public class ItemLfbSingle extends Item {
    public ItemLfbSingle() {
        setRegistryName(PortalGunMod.MODID, "lfb_single");
        setTranslationKey(PortalGunMod.MODID + ".lfb_single");
        setCreativeTab(PortalGunMod.TAB);
    }
}
