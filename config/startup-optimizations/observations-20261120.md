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
