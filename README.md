# Portal Gun - Forge 1.12.2 port (work in progress)

Single-jar Forge 1.12.2 port of the Portal Gun mod (originally 1.3.2). Built with RetroFuturaGradle 2.0.2 / Gradle 9.2.1.

## Build
Push to GitHub. The `Build` workflow produces `portalgun-1.0.0.jar` (Actions -> run -> Artifacts).
Push a tag (e.g. `v1.0.0`) to also attach the jar to a GitHub Release.
Local: `gradle build` with JDK 21 running Gradle (JDK 8 is auto-provisioned).

## Ported
- Portal Gun: left click = blue, right click = orange. Portals on walls, floors, ceilings; entities, items and
  players teleport with momentum and view rotation preserved. One blue + one orange per player.
- Material Emancipation Grid (fizzler), Aerial Faith Plate, Long Fall Boots (no fall damage)
- 3 music discs (Still Alive, Radio Loop, Want You Gone)
- ALL sounds from the sound pack (323 events, `pg.*`), usable via `/playsound portalgun:pg.turret.shoot1 @p`.
  The radio `.wav` loops were converted to `.ogg` (1.12.2 only supports ogg).
- Clear stuck portals: `/kill @e[type=portalgun:portal]`

## Not ported yet
Turrets, high energy pellets, thermal beams, checkpoints, radio, pedestal, weighted cubes, spawners, ender dust fuel,
portal-ball projectile, see-through portal rendering, moon portals, config file, key bindings, cross-dimension portals.
Recipes are new (original ingredients could not be recovered).
