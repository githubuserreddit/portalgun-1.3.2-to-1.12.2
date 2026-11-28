# Portal Gun - Forge 1.12.2 port of iChun's Portal Gun 1.3.2.2

Phase 1: the portal core is rewritten from the decompiled 1.3.2 classes (block based portals instead of free entities).
Build: push to GitHub, the `Build` workflow produces the jar (JDK 21 for Gradle, JDK 8 toolchain).

## Faithfully ported (from the decompile)
- Portals are two portal blocks with a TileEntity (set 0/1/2 = ceiling/floor/wall, type 1-4, top/bottom half, owner, colour),
  paired and linked per owner exactly like `TileEntityPortalMod` (findLink, remove, removal, isSuitable, all set/type teleport cases).
- Portal ball projectile: 5 blocks/tick in 5 steps, glass / iron bars pass-through, fizzler, water/lava, `spawnBlock` placement order
  (wall: hit cell is the top and extends down, else up; floor/ceiling: direction from the shooter's yaw, flips if blocked).
- Portal block placement rules (black/whitelist, glowstone, leaves, liquids), neighbour-update removal.
- Two gun items (blue / orange) with damage 0-4: default, co-op A, co-op B, bacon (player colours), half gun. Item swaps blue/orange
  after each shot, half guns only fire their colour, blue+orange half gun auto merge, furnace melts a gun into a half gun.
- Original recipes recovered from `CommonProxy` (gun, boots, dye / pork chop variants).
- Original textures (atlas, item icons, portal ball) and original portal colours.
- Keys like the original: left mouse = blue, right mouse = orange, R = reset portals (rebindable).
- Config `config/portalgun.cfg`.

## Still to port (in the decompile, not yet done)
see-through portal rendering (stencil / FBO), zoom + HUD overlays, portal spawner + redstone, moon portals, grab / EntityBlock,
Aerial Faith Plate (real version), Fizzler (real version, modes), turrets, high energy pellets + launcher/catcher, cubes + deployer,
radio, checkpoint, pedestal (APG), ender dust fuel, dungeon loot, /portalgun command, chunk loading of portals.
The previous placeholder Fizzler / Aerial Faith Plate are kept until they are replaced.
