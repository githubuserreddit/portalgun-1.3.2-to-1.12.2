package portalgun;

import portalgun.item.ItemLongFallBoots;
import portalgun.item.ItemPGRecord;
import portalgun.item.ItemPortalGun;

public class ModItems {
    public static final ItemPortalGun PORTAL_GUN_BLUE = new ItemPortalGun(true);
    public static final ItemPortalGun PORTAL_GUN_ORANGE = new ItemPortalGun(false);
    public static final portalgun.item.ItemLfbSingle LFB_SINGLE = new portalgun.item.ItemLfbSingle();
    public static final ItemLongFallBoots LONG_FALL_BOOTS = new ItemLongFallBoots();
    public static final ItemPGRecord RECORD_STILL_ALIVE = new ItemPGRecord("stillalive", ModSounds.RECORD_STILL_ALIVE);
    public static final ItemPGRecord RECORD_RADIO_LOOP = new ItemPGRecord("radioloop", ModSounds.RECORD_RADIO_LOOP);
    public static final ItemPGRecord RECORD_WANT_YOU_GONE = new ItemPGRecord("wantyougone", ModSounds.RECORD_WANT_YOU_GONE);
}
