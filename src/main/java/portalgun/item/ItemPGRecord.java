package portalgun.item;

import net.minecraft.item.ItemRecord;
import net.minecraft.util.SoundEvent;
import portalgun.PortalGunMod;

public class ItemPGRecord extends ItemRecord {
    public ItemPGRecord(String key, SoundEvent sound) {
        super("portalgun." + key, sound);
        setRegistryName(PortalGunMod.MODID, "record_" + key);
        setTranslationKey(PortalGunMod.MODID + ".record_" + key);
        setCreativeTab(PortalGunMod.TAB);
    }
}
