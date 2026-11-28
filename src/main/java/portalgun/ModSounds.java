package portalgun;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * Sound events. The original played a sound by "prefix" and the engine picked a random numbered file
 * (e.g. "pg.portal_enter_" -> portal_enter_1..3). {@link #play} does the same with the pg.* events in sounds.json.
 */
public class ModSounds {
    public static final List<SoundEvent> ALL = new ArrayList<SoundEvent>();
    private static final Map<String, SoundEvent> BY_NAME = new HashMap<String, SoundEvent>();
    private static final Random RAND = new Random();
    private static final Map<String, Integer> COUNTS = new HashMap<String, Integer>();

    public static final SoundEvent AFP_LAUNCH = make("afp.launch");
    public static final SoundEvent FIZZLER_ZAP = make("fizzler.zap");
    public static final SoundEvent RECORD_STILL_ALIVE = make("record.stillalive");
    public static final SoundEvent RECORD_RADIO_LOOP = make("record.radioloop");
    public static final SoundEvent RECORD_WANT_YOU_GONE = make("record.wantyougone");

    static {
        // prefix, number of variants (files are numbered with two digits in sounds.json)
        variants("pg.portal_enter_", 3);
        variants("pg.portal_exit_", 2);
        variants("pg.portal_fizzle_", 2);
        variants("pg.portal_invalid_", 4);
        variants("pg.portal_open_blue_", 1);
        variants("pg.portal_open_red_", 2);
        variants("pg.wpn_portal_gun_fire_b", 3);
        variants("pg.wpn_portal_gun_fire_r", 3);
        variants("pg.wpn_portal_reset_", 1);
        variants("pg.wpn_portalgun_active_", 1);
        variants("pg.object_use_start_", 1);
        variants("pg.object_use_stop_", 1);
        variants("pg.object_use_failure_", 1);
    }

    private static void variants(String prefix, int n) {
        COUNTS.put(prefix, Integer.valueOf(n));
        for (int i = 1; i <= n; i++) {
            make(prefix + (i < 10 ? "0" : "") + i);
        }
    }

    private static SoundEvent make(String name) {
        ResourceLocation rl = new ResourceLocation(PortalGunMod.MODID, name);
        SoundEvent event = new SoundEvent(rl);
        event.setRegistryName(rl);
        ALL.add(event);
        BY_NAME.put(name, event);
        return event;
    }

    /** Plays a random variant of the given prefix, like the original's world.playSoundAtEntity(ent, "pg.x_", vol, pitch). */
    public static void play(World world, Entity at, String prefix, float volume, float pitch) {
        if (at != null) {
            play(world, at.posX, at.posY, at.posZ, prefix, volume, pitch);
        }
    }

    public static void play(World world, double x, double y, double z, String prefix, float volume, float pitch) {
        if (Settings.enableSounds == 0) {
            return;
        }
        Integer n = COUNTS.get(prefix);
        if (n == null) {
            return;
        }
        int i = 1 + RAND.nextInt(n.intValue());
        SoundEvent ev = BY_NAME.get(prefix + (i < 10 ? "0" : "") + i);
        if (ev != null) {
            world.playSound(null, x, y, z, ev, SoundCategory.NEUTRAL, volume, pitch);
        }
    }
}
