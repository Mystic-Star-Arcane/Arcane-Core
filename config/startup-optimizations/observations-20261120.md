# Startup feedback — 2026-11-20

The user reports no noticeable improvement after the cache repair. The logs
support that feedback: the old normal complete run at 18:17–18:19 took 124.357 s,
the first run after deployment took 128.850 s, and the next complete run at
18:34–18:36 took 123.435 s. The latter uses Cleanroom 0.6.10-alpha instead of
0.6.5-alpha, so this is not a controlled same-runtime benchmark.

| Measurement | Old normal run | First run after repair | Full-cache run |
| --- | ---: | ---: | ---: |
| Total to main menu | 124.357 s | 128.850 s | 123.435 s |
| Block model loading | 4.010 s | 8.127 s | 3.725 s |
| Item model loading | 1.323 s | 1.252 s | 1.141 s |
| Model bake | 1.945 s | 1.993 s | 1.821 s |
| HEI startup | 9.201 s | 9.254 s | 9.779 s |

The repair is active, not a failed deployment: debug.log records application of
`StellarCoreModelDiskCacheMixin`. The first repaired run saved 14,213 model and
4,431 blockstate entries; the next run loaded those exact counts and did not
overwrite them with the old 53/26-entry delta. The LoliASM constructor hook is
disabled while StellarCore's remains active. The caching defect is corrected,
but it was not the dominant total-startup bottleneck.

The current Cleanroom phase timing file records PREINIT 28.712 s, CONSTRUCTING
15.641 s, INIT 11.487 s, AVAILABLE 11.133 s, RELOAD_BAKING 9.393 s and POSTINIT
8.809 s. These are stage measurements, not per-mod attribution. HEI accounts for
9.779 s including plugin registration 4.521 s and tooltip indexing 1.901 s.
The roughly six-second interval between early/late model-bake listeners repeats
with a full cache. MekanismExtras' early handler logs just before returning, and
the late handler merely restores 12 wrappers, so the gap cannot be assigned to
MekanismExtras from those log messages.

No additional optimization mixin or feature-disabling setting is added on this
feedback round. Before choosing another interception, the pack's existing
`config/relauncher.json` JVM args get a temporary JFR recording option:

```
-XX:StartFlightRecording=name=ArcaneStartup,settings=profile,duration=180s,maxsize=256m,filename=C:/Users/wubid/Documents/Codex/2026-08-20/dao/build/startup-profiles/,dumponexit=true
```

The existing CompactObjectHeaders option, cleanroom-turbo agent, selected
Cleanroom version and update settings are preserved. The prior configuration is
backed up next to the file as `relauncher.json.before-startup-profile-20261120`.
The option was checked with the selected JDK 25 using only `java -version`, not
by launching Minecraft. Directory output creates a distinct .jfr filename for
each process. The recording stops after 180 seconds, or flushes if the game
exits earlier. No passwords, tokens or raw JVM command-line events are printed
by the summary tool.

After a normal startup, close the game or wait until the recording has stopped,
then run `tools/summarize_startup_profile.ps1`. It prints main/client CPU sample
hotspots and observed waits without dumping command-line/system properties.
Sampling counts are not exact wall times; inspect caller stacks and GC before
assigning the cost. The profiling launch itself must not be used as an unbiased
speed benchmark. Remove only the StartFlightRecording argument after collection;
do not restore an older whole configuration over subsequent user changes.

No game process was running at the end of this inspection, so the real startup
recording is still pending. No new Minecraft startup-speed claim is made.

## Completed recording and targeted fixes

The user's next test produced
`build/startup-profiles/hotspot-pid-15668-id-1-2026_11_20_19_01_45.jfr`,
covering about 104 seconds. The corresponding log reaches the main menu at
19:01:39 and reports **99.843 seconds**. Cleanroom is 0.6.10-alpha and the
`cleanroom-turbo.jar` agent is active. The earlier 123.435-second run is not a
controlled comparison; the reduction cannot be attributed solely to Arcane Core.
This recording predates the two optimizations below.

The complete StellarCore cache loads successfully: 14,213 model snapshots and
4,431 blockstate snapshots. Block models take 3.537 s, item models 1.151 s,
model baking 1.561 s, and HEI startup 8.737 s. The model-listener interval from
19:01:03 to 19:01:08 contains CPU work, chiefly CTM with FFD, Forestry and
OpenComputers contributions; adjacent MekanismExtras log lines do not identify
the cause.

The recording identifies two avoidable costs:

- CTM repeatedly reparses failed texture metadata. Some `ecoaeextension`
  textures specify `BLOOM`, which the installed render-layer enum does not
  support. The recording contains 433 matching `JsonParseException` events,
  416 enum lookup errors, and repeated resource-specific `IOException` events.
  `CTMMetadataFailureCacheMixin` retains the original IOException per resource
  until CTM's `invalidateCaches()` runs. Subsequent calls rethrow that same
  error instead of rereading and reparsing the metadata. Existing successful
  and absent metadata caches, rendering choices and caller error handling are
  preserved. This reduces repeated failures; it does not add a BLOOM layer.
- FFD's `WaterloggedBlockApi.isRenderedModel` scans every registered rendered
  block for each model variant. `FFDWaterloggedModelIndexMixin` lazily indexes
  registry namespaces and paths, and invalidates after each registration or
  unregistration. Explicit model selection, null behavior, model variants and
  the target methods' class-level synchronization are preserved.

`tools/summarize_startup_profile.ps1` now streams binary JFR events through
`StartupProfileReport.java` with a 256 MiB heap. It successfully processes this
recording without the old large JSON expansion. The reporter recognizes both
`main` and `Client thread`, prints sampled counts rather than invented elapsed
times, and supports optional ISO timestamp windows when invoked directly.

Only the temporary `StartFlightRecording` argument was removed from the pack's
`config/relauncher.json` after collection. The agent, JVM selection and other
user settings remain as configured. The recording and earlier backup remain
available. Ordinary startups no longer collect this temporary recording.

The offline build passed in 8 seconds, including compilation and reobfuscation.
Standalone tests exercise failed-resource reuse and reload, 512 model names
across three variants, explicit registrations and registration invalidation.
ASM checks validate the CTM constructor/captured argument and FFD fields and
synchronized methods against the installed JARs. These checks do not launch
Minecraft or prove full runtime mixin application. The actual total startup
time after these changes remains to be measured by the user.

The release was installed at 19:18 after confirming that Minecraft was closed.
The installed JAR and `build/libs/arcane_core-1.0.0.jar` both have SHA-256
`2D70764542C69FB3A5808EB4117D9D15BD830BF1495CD5DE29410BD114047978`.
The prior JAR was verified and saved as
`build/deployment-backups/startup-models-20261120-191804/arcane_core-1.0.0-before-model-hotspots.jar`.
No other mod JAR was replaced. Compare consecutive normal launches with the
same configuration, allowing the first launch after the JAR change to rebuild
StellarCore's environment-dependent cache.

## Startup I/O and HEI follow-up

Later successful starts took 91.241 s (19:29:32) and 105.014 s (19:33:47).
The complete 14,213/4,431 cache loaded in both. Block model loading varied
from 3.552 s to 8.651 s, so a single total is not a stable benchmark.
The latter start spent 8.528 s in HEI, including 3.980 s registering plugins
and 1.643 s building the tooltip index. Optional Astral Sorcery texture
preloading took 859 ms and remains enabled.

The original JFR's main-thread socket reads total 1,935.8 ms and lead through
HammerLib's `DaylengthSplashes` static initializer and `SplashTextHelper.guiOpen`.
The first `HammerLibLocalSplashMixin` targeted `IOUtils`, which caused the
early-class-loading crash recorded below. The corrected implementation targets
`DaylengthSplashes` and redirects its calendar download call to the bundled
resource. It retains HammerLib's JSON parser and calendar processing. This
replaces live holiday-splash updates with the installed JAR's calendar data;
unrelated downloads and menu rendering keep their original behavior.

The installed Konkrete 1.6.1 confirms `full += line + "\n"` on each localization
line. The JFR attributes an estimated 591 MiB of sampled temporary allocations
to that repeated expansion. `KonkreteLocalizationCopyMixin` delegates to a
streaming UTF-8 reader/writer, keeping line-ending normalization and replacing
existing language files. It opens the input resource before truncating output,
closes resources on failure, and continues other language copies after reporting
an error. No persistent localization cache or language files are removed.

MoreTCon's `JeiHideBadToolparts.onRun` enumerates every tool's creative stacks
again for each unique material. TConstruct's enumeration builds tool stacks by
visiting all materials. `MoreTConJeiDisplayCacheMixin` reuses one snapshot per
item/tab identity during that registration only. Returned stacks have independent
copies; blacklist matching and all add/remove calls remain in MoreTCon's original
loop. A WrapMethod `finally` releases the cache even if registration throws and
restores any enclosing registration scope. The installed MixinExtras is 0.5.5.
Farmer's Delight recipe displays and HEI search modes remain enabled.

The final offline build passed in 8 seconds with reobfuscation. Startup smoke
tests pass, including byte-for-byte comparison of seven installed FancyMenu
language files, mixed Unicode/newlines, truncation and failed-output cleanup;
registration snapshots test identity separation, mutable results, empty lists
and fresh registrations. ASM checks validate installed HammerLib/Konkrete/
MoreTCon target descriptors, calls and the compiled finally block. These are
standalone tests, not a full Minecraft/Mixin launch. No post-fix startup-duration
claim is made before the user's next test.

The release was installed at 19:46 with Minecraft closed. Release and installed
SHA-256 are both
`4F5C2376A2EEA72219DA3A32A284CF8ED28CA07A15EF3846BF31D3EF15E4021B`.
The verified prior JAR is backed up as
`build/deployment-backups/startup-io-20261120-194602/arcane_core-1.0.0-before-startup-io.jar`.
Only Arcane Core's JAR was replaced; no temporary JFR launch option was added.

## HammerLib startup crash repair — 19:53

The user's next run failed at 19:47:36 during Mixin PREPARE, before mod
initialization. `latest.log` reports `MixinTargetAlreadyLoadedException` for
`HammerLibLocalSplashMixin`: HammerLib's coremod had already loaded the target
`com.zeitheron.hammercore.lib.zlib.io.IOUtils`. The older 19:20 crash report is
not the cause of this launch failure. Descriptor-only checks could not detect
the target's incompatible loading phase.

The mixin now targets the late `DaylengthSplashes` class and redirects its
single `downloadjsonOrLoadFromInternal(String, String)` invocation in `<clinit>`.
`HammerLibCalendarSplashes` reads the supplied bundled path directly and uses
the installed HammerLib `JSONTokener(String).nextValue()` through a deferred
class lookup. This produces HammerLib's own `JSONObject` for the caller's cast,
without targeting, invoking or modifying the already loaded downloader. Missing
or invalid calendar data is logged and returns null, which the original caller
already accepts. No network timeout or deliberately failing URL is involved.

The offline build including reobfuscation passed in 10 seconds. The complete
startup smoke suite passed. New checks assert that the mixin targets only
`DaylengthSplashes`, validate its initializer invocation and parser descriptors,
and parse the actual installed calendar's three dates in an isolated classloader
that rejects loading `IOUtils` or `DaylengthSplashes`. These tests verify the
local parser and target selection; they do not prove full runtime Mixin
application. Minecraft was not launched, so a successful game startup and the
resulting startup duration still require the user's test.

At 19:53:35, with Minecraft closed, the release replaced only
`mods/arcane_core-1.0.0.jar`. The installed and release SHA-256 both equal
`61A4CF36E2D5603F290AF0569DC5C32CA8E472D0D1077DE36168F6131752F746`.
The previous, broken JAR was hash-verified and backed up as
`build/deployment-backups/hammerlib-crash-20261120-195335/arcane_core-1.0.0-before-hammerlib-target-fix.jar`.
