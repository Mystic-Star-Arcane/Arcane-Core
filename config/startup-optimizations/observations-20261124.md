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

## Follow-up after the user's 17:57 startup

The next user-run launch reached the menu at 17:59:27 in **106.107 s**, versus
98.220 s before deployment. The Farmer's Delight mixins all applied according
to `debug.log`: its plugin registration fell from **810 ms to 51 ms**, and HEI
overall fell from 9.339 s to 8.940 s. Block-model loading increased from 8.453 s
to **12.594 s**, explaining about 4.14 s of the 7.887 s total increase. This
does not identify the cause of the entire increase or prove a model-cache
failure. The previous local directory benchmark was not a total-startup claim.

The second change targets another repeated operation in Cogwork's 1.028 s
HEI registration. `ProcessingJEI.compactingRecipes` calls
`CraftingManager.findMatchingRecipe` for candidate uniform crafting grids.
An optional client integration now caches the first matching recipe, including
misses, by the full serialized grid only while that method builds previews.
Dimensions, slot order, item, metadata, count, NBT and serialized capabilities
are part of the key. Novel grids still run the original registry search and
retain its first-match order. No recipe is removed, replaced or reordered.

The scope is cleared in `finally`, restores nested scopes, and leaves
world-bearing lookups and gameplay crafting uncached. One INFO message records
the actual requests, registry scans, cache hits and preview duration, allowing
the next launch to show whether repeated grids are a material cost in this
specific pack. Block-model loading is still an unresolved larger timing
variation; this change does not claim to correct it.

The final offline build completed in **27 s** with all enabled regression tasks
passing. New tests verify 100 identical grid requests use one real vanilla
registry search, cache misses and exceptional cleanup, grid-key distinctions,
mutable NBT isolation and full-width count/damage values,
and the exact lookup call in the installed Cogwork JAR. No further game launch
has been performed, so total startup improvement from this second change is
not yet measured.
