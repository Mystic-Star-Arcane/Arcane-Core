# Armory Expansion: disable Ender IO material integration

These three files are the deployed configuration snapshots for
`D:/new/.minecraft/versions/Mystic Star_Arcane/config/armoryexpansion/conarm`.

The 2026-11-20 19:20:18 startup failed when Armory Expansion registered
`magnetic1_armor` on `conductive_iron` a second time. At the user's request,
Ender IO material integration is disabled for all ten matching identifiers:

- `construction_alloy`
- `electrical_steel`
- `dark_steel`
- `redstone_alloy`
- `energetic_alloy`
- `pulsating_iron`
- `soularium`
- `end_steel`
- `conductive_iron`
- `vibrant_alloy`

The local trait entries for all ten materials and the generated construction
alloy armor statistics were removed. `conarm-config.json` retains explicit
disabled entries for all ten: material, fluid, traits, armor and tool options
are false. All other entries retain their previous values.

Deletion alone would not persist: Armory Expansion 2.0.0-alpha reads local JSON,
then loads the bundled `assets/armoryexpansion/data/conarm/conarm-traits.json`,
and writes the merged data back. Its IntegrationConfig keeps local entries
before bundled defaults; explicit disabled entries prevent both automatic
material conversion and trait registration. Bundled trait descriptions can
therefore reappear in JSON after startup while remaining disabled.

Original deployed files, verified by SHA-256, are backed up under
`build/deployment-backups/armory-eio-20261120-192538/`.
Restore those three files with Minecraft closed to undo this configuration
change. This concerns Armory Expansion's material integration and does not
unregister existing items owned by other mods.
