package portalgun;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

/** Sound events. Every name here has a matching entry in assets/portalgun/sounds.json. */
public class ModSounds {
    public static final List<SoundEvent> ALL = new ArrayList<SoundEvent>();

    public static final SoundEvent FIRE_BLUE = make("gun.fire_blue");
    public static final SoundEvent FIRE_RED = make("gun.fire_red");
    public static final SoundEvent OPEN_BLUE = make("portal.open_blue");
    public static final SoundEvent OPEN_RED = make("portal.open_red");
    public static final SoundEvent INVALID = make("portal.invalid");
    public static final SoundEvent FIZZLE = make("portal.fizzle");
    public static final SoundEvent ENTER = make("portal.enter");
    public static final SoundEvent EXIT = make("portal.exit");
    public static final SoundEvent AFP_LAUNCH = make("afp.launch");
    public static final SoundEvent FIZZLER_ZAP = make("fizzler.zap");
    public static final SoundEvent RECORD_STILL_ALIVE = make("record.stillalive");
    public static final SoundEvent RECORD_RADIO_LOOP = make("record.radioloop");
    public static final SoundEvent RECORD_WANT_YOU_GONE = make("record.wantyougone");

    private static SoundEvent make(String name) {
        ResourceLocation rl = new ResourceLocation(PortalGunMod.MODID, name);
        SoundEvent event = new SoundEvent(rl);
        event.setRegistryName(rl);
        ALL.add(event);
        return event;
    }
}
