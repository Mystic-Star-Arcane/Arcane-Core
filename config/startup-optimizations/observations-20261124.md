# Startup optimization — 2026-11-24

## Current evidence

The latest successful run (`logs/latest.log`, November 24, 17:32–17:34 China
time) reached the main menu in **98.220 s**. The previous complete launch took
132.884 s; an earlier November 21 launch took 91.187 s. These runs are not a
controlled benchmark, but they confirm variable startup time.

The current run loads StellarCore's complete cache: 16,640 vanilla model and
5,874 blockstate snapshots. Block-model loading takes 8.453 s, item models
1.776 s, and baking 1.649 s. The removed obsolete StellarCore mixin is not
restored. FancyMenu's animation setup and opening the menu finish in the same
second in this run; no current post-loading menu hang is demonstrated.

HEI takes 9.339 s, including 4.939 s registering plugins. Individual plugins in
`debug.log` include Cogwork 1.005 s, Farmer's Delight Legacy 0.810 s, MoreTCon
0.740 s, Thermal Expansion 0.502 s and OpenComputers 0.329 s. This task does
not claim that these full durations can all be removed.

## Changes

Two optional Farmer's Delight Legacy optimizations are queued after mod
discovery, only with `farmersdelight` and `jei` present. Farmer's Delight is
also declared as an optional dependency. No mod or recipe category is disabled.

* During its JEI registration, hunting/harvesting recipe views and catalysts
  reuse one knife-display registry scan. Each consumer receives separate
  stacks, including copied NBT. Lists remain immutable. A thread-local scope
  is released in `finally`, supports nested registration, and leaves calls
  outside registration uncached.
* Before its recipe scanner calls Forge's ZIP filesystem walker for each mod
  and category, a sparse ZIP-entry index checks whether the requested
  `assets/<modid>/fd_recipes/<category>/` exists. Actual recipes still pass
  through the original scanner, JSON reader, sorting and recipe managers.
  Archives without explicit directory entries and nested recipe files work.
  Size/time changes invalidate the index; development directories, invalid
  archives and uncertain paths retain the original scanner and its errors.

Of the current 282 mod JARs (201,386 ZIP entries), only
`FarmersDelightLegacy-1.2.0-beta3.jar` contains JSON in these three categories:
190 recipes in `cooking_pot`, `cutting_board` and `campfire` combined.

## Verification and limits

The offline build and regression tasks passed. The new smoke test covers
fresh/empty/nested/exceptional cache scopes, thread isolation, mutable stack
and NBT isolation, namespace/path boundaries, nested ZIP entries, archive
invalidation and fail-open behavior. It also checks all three injection
selectors in the reobfuscated release against the installed Farmer's Delight
Legacy JAR. The unrelated unfinished, untracked texture-repair smoke test
remains excluded by the existing local build init script.

The standalone presence benchmark checks the same queries through Java ZIP
filesystems and the new helper, without launching Minecraft:

```
D:\java25\bin\java.exe -cp build/classes/java/main tools/FdRecipeScanBenchmark.java "D:\new\.minecraft\versions\Mystic Star_Arcane\mods"
```

Result: 282 JARs, 867 metadata-derived directory probes, three present
directories, **all answers identical**. Forge-style ZIP filesystem lookups
take **2420.9 ms**; creating/querying the fresh sparse index takes **131.2 ms**.
Both have warm disk caches from metadata inspection. This isolates directory
presence work: it does not measure recipe parsing or end-to-end game startup,
and its probe count is not a claim about Forge's exact active-mod list.

Minecraft was not launched. The next normal user launch is required to measure
the actual startup improvement and confirm runtime Mixin application.
