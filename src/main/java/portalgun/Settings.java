package portalgun;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;

/**
 * Config. Key names are the ones used by the original 1.3.2 mod ("PortalGun.cfg"); only the keys that the
 * currently ported features need are present. Numeric block ids of the original are replaced by registry names
 * ("minecraft:stone" or "minecraft:wool:5" for a specific metadata value).
 */
public class Settings {
    public static Configuration config;

    public static int seeThroughPortals = 1;
    public static int seeThroughPortalsDelay = 25;
    public static int canShootPortalsThroughGlass = 1;
    public static int portalWhitelist = 0;
    public static int enableSounds = 1;
    public static int customBaconGunColour = 0;
    public static int autoMergeGuns = 1;
    public static int canResetKeyBeUsed = 1;
    public static int portalgunFuel = 0;
    public static int fizzlerMode = 1;
    public static int fizzlerPowered = 0;
    public static int dungeonLoot = 1;

    /** Black/whitelist of blocks a portal can be placed on. Entries: "modid:name" or "modid:name:meta". */
    public static List<String> portalBlockList = new ArrayList<String>();

    /** Portal colours. Key = owner + colour (1 = blue, 2 = orange), value = 0xRRGGBB. */
    public static final Map<String, Integer> cHex = new HashMap<String, Integer>();

    static {
        cHex.put("def1", 361215);
        cHex.put("def2", 16756742);
        cHex.put("coopA1", 5482192);
        cHex.put("coopA2", 4064209);
        cHex.put("coopB1", 16373344);
        cHex.put("coopB2", 8394260);
    }

    public static void load(File file) {
        config = new Configuration(file);
        config.load();
        String c = "general";
        seeThroughPortals = config.getInt("seeThroughPortals", c, 1, 0, 2,
                "0 = portals are solid coloured, 1 = see through portals, 2 = see through portals with fast refresh");
        seeThroughPortalsDelay = config.getInt("seeThroughPortalsDelay", c, 25, 0, 1000,
                "Delay (in milliseconds) between the updates of each portal's see through image, one portal at a time. Lower = more resource heavy!");
        canShootPortalsThroughGlass = config.getBoolean("canShootPortalsThroughGlass", c, true, "Can you shoot portals through glass?") ? 1 : 0;
        portalWhitelist = config.getBoolean("portalWhitelist", c, false, "Is the portal placement list a whitelist instead of a blacklist?") ? 1 : 0;
        enableSounds = config.getBoolean("enableSounds", c, true, "Enable mod sounds?") ? 1 : 0;
        customBaconGunColour = config.getBoolean("customBaconGunColour", c, false, "Does the bacon gun's portals have a custom colour?") ? 1 : 0;
        autoMergeGuns = config.getBoolean("autoMergeGuns", c, true, "Automatically merge a blue half gun and an orange half gun in the inventory?") ? 1 : 0;
        canResetKeyBeUsed = config.getBoolean("canResetKeyBeUsed", c, true, "Can the reset portals key be used?") ? 1 : 0;
        portalgunFuel = config.getBoolean("portalgunFuel", c, false, "Does the portal gun need ender pearl dust to fire?") ? 1 : 0;
        fizzlerMode = config.getInt("fizzlerMode", c, 1, 1, 6,
                "1 = Portals only, 2 = Portals and inventory (excluding weighted cubes and radios), 3 = Portals, inventory and living entities, "
                        + "4 = Portals and living entities, 5 = Living entities only, 6 = Entire inventory");
        fizzlerPowered = config.getBoolean("fizzlerPowered", c, false, "Do fizzlers need redstone power to be active?") ? 1 : 0;
        dungeonLoot = config.getBoolean("dungeonLoot", c, true, "Add portal guns and spawners to dungeon loot?") ? 1 : 0;
        String[] list = config.getStringList("portalListIDs", c, new String[0],
                "Portal placement black/whitelist. Entries: modid:name or modid:name:meta");
        portalBlockList = new ArrayList<String>();
        for (String s : list) {
            if (s != null && !s.trim().isEmpty()) {
                portalBlockList.add(s.trim());
            }
        }
        if (config.hasChanged()) {
            config.save();
        }
    }

    public static int getCHex(String key) {
        Integer v = cHex.get(key);
        return v == null ? 0 : v.intValue();
    }

    /** Does the portal block list contain this blockstate? (metadata-less entries match every state of the block) */
    public static boolean isInPortalList(IBlockState state) {
        Block block = state.getBlock();
        ResourceLocation name = block.getRegistryName();
        if (name == null) {
            return false;
        }
        int meta = block.getMetaFromState(state);
        String base = name.toString();
        for (String entry : portalBlockList) {
            if (entry.equalsIgnoreCase(base)) {
                return true;
            }
            if (entry.toLowerCase().startsWith(base.toLowerCase() + ":")) {
                try {
                    if (Integer.parseInt(entry.substring(base.length() + 1)) == meta) {
                        return true;
                    }
                } catch (NumberFormatException ignored) {
                    // malformed entry
                }
            }
        }
        return false;
    }
}
