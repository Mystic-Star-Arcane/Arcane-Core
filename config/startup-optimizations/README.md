# Startup optimizations — 2026-11-19

The configuration files in this directory record the settings deployed to
`D:/new/.minecraft/versions/Mystic Star_Arcane/config`. The deployed files retain
their other settings and comments.

- `thaumicjei.cfg`: change `alwaysRecreateAspectFromItemStackFile` from `true`
  to `false`. Existing aspect search and tooltips remain enabled. The existing
  `thaumicjei_itemstack_aspects.json` is reused; a missing file is regenerated.
  After changing items, recipes or aspects, remove that cache while the game is
  closed, or temporarily enable regeneration for one startup.
- `xaero/lib/common.cfg`: change `allow_internet_access` from `true` to `false`.
  XaeroLib's Patreon/widget request and the two maps' version checks return
  before opening a connection. Local mapping remains enabled.

`CustomLoadingScreenProgressDelayMixin` redirects only `Thread.sleep(long)`
inside `alexiil.mc.mod.load.ModLoadingListener.doProgress`. CLS 1.5.9 contains
an unconditional 20 ms sleep in that method, including with `smooth_init=false`.
Lifecycle progress updates, rendering and splash-thread frame pacing are kept.
The mixin is client-only and optional when CLS is absent. Removing five delays
per roughly 280 mod containers avoids approximately 28 seconds of requested
sleep; this is an estimate, not a measured end-to-end speedup.

## Main-menu investigation

The user confirmed that the 2026-11-19 20:40 startup remained stuck at 20:44.
At 20:42:32 Universal Tweaks logged load completion; Kirino post-initialization
finished at 20:42:35. The last client-thread records concern GUI classes and
narrator initialization. The ThaumicJEI worker finished independently at
20:43:25. There are no subsequent FancyMenu animation-preload or VintageFix
game-launch-complete records in that run.

Earlier successful runs contain FancyMenu's animation-preload messages before
entering `GuiMainMenuVanilla`. The supplied FancyMenu source confirms that the
first preload message is emitted immediately by `preloadAnimations()`, called
from `AnimationHandlerEvents.onGuiOpen` for a main-menu screen. The failed run
therefore does not demonstrate a stall inside animation-frame loading.

The installed Cleanroom 0.6.5-alpha `FMLClientHandler` calls
`SplashProgress.finish()` before `KirinoClientCore.postInit()`. Since Kirino
finished in this run, an ordinary wait inside that splash-finish call is not
supported by the observed call order. The next area to investigate is HUD/main
menu construction and GUI-open handlers before the animation handler, including
class-initialization or native/monitor waits. A blocked thread dump is needed
to identify the actual wait; no main-menu behavior is changed in this patch.

While the game is stuck, run `tools/capture_startup_threads.ps1`. It selects a
Minecraft Java process (excluding Gradle), then uses that JDK's `jcmd Thread.print
-l` to save two dumps five seconds apart in the game's `logs` directory. If
multiple Minecraft processes exist, supply `-GameProcessId`. Each collection
has a 30-second timeout; it never stops Minecraft. This tool does not launch
the game or change its settings. There was no Minecraft process available
during this investigation, so no blocked-game dump has yet been captured.

The supplied FancyMenu and Konkrete sources were checked for earlier event
handlers. FancyMenu registers `AnimationHandlerEvents` before its menu-handler
registry during construction. The intro screen is selected later, during GUI
initialization; it is not evidence of a wait before the preload entry message.
The available Konkrete source identifies itself as 1.6.0, whereas the installed
JAR is 1.6.1, so source-only conclusions about that library need runtime proof.

Further candidates are four resource-manager reloads, about 10 seconds of HEI
startup, and a 5–8 second interval between early and late model-bake listeners.
Those intervals do not identify one responsible listener. Resource reloads and
recipe/model registrations are left for profiling rather than cancelled.

## Offline build

The build is still invoked as `./gradlew.bat build --offline`. A captured build
thread was blocked in ForgeGradle's `Utils.testServerConnection` SSL handshake:
that plugin performs a certificate probe even in offline mode. `build.gradle`
now skips that probe only when Gradle's offline flag is set. Online builds keep
the original check, and dependency transport certificate verification is not
disabled.

A second captured wait came from FG3's manual Maven downloader. Resolving the
virtual `net.minecraft:mappings_snapshot:20171003-1.12` module's POM invokes
`MCPRepo.findPom`, which tries to download a nonexistent MCP config version
`20171003-1.12`, ignoring offline mode. The offline build excludes that virtual
ZIP from dependency configurations. It contains mapping data rather than Java
classes; FG3 still reads the actual cached `de.oceanlabs.mcp:mcp_snapshot` ZIP
for mapping generation and JAR reobfuscation. No cached plugin or dependency
files were modified.

With both corrections, `./gradlew.bat build --offline` completed successfully
on JDK 8 on 2026-11-19: 9.3 seconds including process startup, with compilation,
the Gradle test task and `reobfJar` executed. No test cases were reported. The
artifact is `build/libs/arcane_core-1.0.0.jar`.
Minecraft was not launched and no JAR was deployed. Startup speedup and the
main-menu wait still require an in-game observation. Build process trees are
stopped and restarted after 180 seconds when that limit is reached.
