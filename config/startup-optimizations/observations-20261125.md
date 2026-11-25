# Startup follow-up — 2026-11-25

The user's latest run reached the main menu at 10:37:26 in **115.470 s**,
versus **123.632 s** at 09:54:38. The 8.162 s difference is an observation,
not an attributed improvement from this change.

The existing model disk cache was reused: 16,640 vanilla models and 5,874
blockstates. Loading blocks took **13.204 s**, loading items **1.786 s**,
and baking **1.708 s**. HEI took **9.216 s**, including **4.378 s** plugin
registration and **1.617 s** tooltip indexing. Cogwork compacting previews
needed 353 requests / 351 registry scans / two hits and **181 ms** overall.
Those preview lookups are not the dominant remaining cost.

## Repair an optimization that did not apply

At 10:36:32, StellarCore's `MixinSelector` failed with `InvalidMixinException`:
its `@Overwrite(remap=false)` targets MCP `getPredicate`, which does not exist
in the SRG runtime. CleanMix recovered, so startup continued with uncached
selector compilation. This corrects the previous source/bytecode-only
assessment that enabling `SelectorPredicateCache` was sufficient.

The pack now disables that broken StellarCore selector mixin by setting
`SelectorPredicateCache=false`. Arcane Core supplies an optional, client-only
wrapper for both `getPredicate` and the verified SRG `func_188166_a` descriptor.
It reuses each Selector's compiled predicate by BlockStateContainer identity.
It still calls the original compilation for every new container and evaluates
the predicate normally for every state. Exceptions propagate without caching
failure. A per-selector lock permits the parallel model workers to compile
each container once; independent selectors do not share locks or cached data.
New selectors after a resource reload start with fresh caches.

The integration is selected only when StellarCore's marker resource is
present; it introduces no additional required mod. Model registration,
resource reloads and all HEI plugins remain enabled.

## Validation

The offline build passed in **36 s**, including all enabled regression tasks
and the new selector smoke test. It uses real vanilla multipart predicates
to check changing block-state results, distinct container/selector identity,
null results, retry after failure and 32 parallel callers. It also verifies
the release wrapper's method selectors against the actual SRG Minecraft JAR,
its client registration and its optional dependency rule. No Minecraft
process or rendering context was launched.

This is not a total-startup benchmark or proof of runtime mixin application.
The next user-run startup must confirm application in `debug.log` and provide
new stage timings. Replacing the Arcane Core JAR changes StellarCore's
environment fingerprint, so the first subsequent launch may rebuild its
disk cache; compare consecutive runs with unchanged installed files.

`tools/build_offline.ps1` now accepts an optional local init script while
retaining its 180-second deadline and automatic restart. This build used an
init script to resolve the locally cached MixinBooter 11.17 instead of the
uncached 11.13 and exclude an unavailable compile-only dependency. The
unrelated unfinished texture-repair test was excluded without editing it.

## Next user run — 10:59:57 to 11:01:35

VintageFix reported **98.142 s** to the main menu at 11:01:35, **17.328 s**
less than 115.470 s in the previous run. Universal Tweaks' narrower internal
loading timer reported **90.976 s**. These are different timer scopes.

StellarCore reused 16,640 model / 5,874 blockstate snapshots. Block loading
took **8.456 s** (previously 13.204 s), item loading **1.804 s** (1.786 s),
baking **1.601 s** (1.708 s), and HEI **8.852 s** (9.216 s). Its plugin
registration took **3.858 s** and tooltip indexing **1.672 s**.

`debug.log` at 11:00:48 confirms `SelectorPredicateCacheMixin` was applied to
the actual runtime Selector class. The previous StellarCore overwrite failure
does not occur in this run. The stage changes are observations, not proof that
the selector cache caused the full block-loading improvement.

This run is not a valid successful-script benchmark: `rawOre.zs:26` failed
compilation/execution in both `crafttweaker` and `crushed_raw_postinit`, skipping
their rough-ore processing work. `IIngredient` does not supply the equality
operator used in `input == null`; CrT reported `operator not supported` and
generated a failing `ifeq` instruction with null on the operand stack. The
deployed script now uses the standard `isNull(input)` global.

The standalone CrT smoke test reproduces the old failure with the installed
compiler, then compiles and executes the corrected deployed helper across
missing/present/invalid/null recipe cases. The offline build passed in
**27 s**. Minecraft was not launched; a normal startup after the script fix
is required to measure time with all recipe scripts working.
