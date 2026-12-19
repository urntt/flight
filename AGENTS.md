# AGENTS.md

Instructions for AI coding agents working in this repository. `CLAUDE.md` imports this file, so keep all agent guidance here.

## Project

`flight` is a client-side [Fabric](https://fabricmc.net/) mod for Minecraft: Java Edition that lets the local player fly in every game mode, including Survival and Adventure. It has four modules, each with its own toggle: Creative Flight (vanilla Creative flight, taken off by double-tapping jump), Free Flight, the Jetpack, and Entity Flight (flying the vehicle the player controls).

Related repositories:

- [urntt/noclip](https://github.com/urntt/noclip) is the model for the configuration: the configuration modes, the configuration screen, and the optional OneConfig integration. Keep the mods consistent in style and behavior where they overlap.
- [urntt/nojumpdelay](https://github.com/urntt/nojumpdelay) has the same structure and a single toggle; it applied noclip's configuration to such a mod first. Consult it for verified API usage.
- Do not add a dependency on either mod.
- This mod is the first of them with several modules: per-module toggles, options and scene defaults in custom mode, and a master toggle with a settings page in OneConfig mode. Consider the same layout for other mods that grow more than one feature.

## Project decisions

These decisions are settled. Do not deviate from them without the user's explicit approval.

### Minecraft and toolchain

- Development started on Minecraft 26.3 with Java 25. `gradle.properties` is the single source of truth for the mod, Minecraft, Fabric Loader, Loom, Fabric API, Mod Menu, OneConfig, and Java versions. `build.gradle`, `fabric.mod.json`, the mixin config, and the CI workflows read them from there; do not restate them elsewhere.
- Follow the latest official Fabric template ([FabricMC/fabric-example-mod](https://github.com/FabricMC/fabric-example-mod), also available from the [template generator](https://fabricmc.net/develop/template/)): the `net.fabricmc.fabric-loom` Gradle plugin, Mojang's official names with no `mappings` dependency, and `implementation` (not `modImplementation`) for dependencies. Do not use Yarn.
- Pin `loom_version` to a release version instead of the template's `-SNAPSHOT`, so builds are reproducible.
- Target only the latest stable (release) Minecraft version. Updates, fixes, and new features are always developed against it. Snapshots, pre-releases, and release candidates are not supported targets.
- Do not maintain older Minecraft versions and do not set up multi-version builds (no per-version branches, no Stonecutter or other preprocessors). When a new stable version is released, port the mod to it and drop the previous one.

### Identity

| Item | Value |
| --- | --- |
| Mod ID | `flight` |
| Display name | `flight` |
| Maven group | `com.urntt` |
| Base package | `com.urntt.flight` |
| Version format | `<SemVer>+<Minecraft version>`, for example `1.0.0+26.3` |
| License | MIT |

The mod version itself follows [Semantic Versioning](https://semver.org/); the `+<Minecraft version>` suffix is build metadata naming the Minecraft version the build targets. Version numbers start at `1.0.0`.

### Distribution

- Releases are published only as GitHub Releases. Do not publish to Modrinth, CurseForge, or any other mod platform, and do not add publishing tooling for them.
- `README.md` must clearly warn that this is a movement modification and that the server still treats the player as unable to fly:
  - Using it in multiplayer may conflict with server anti-cheat systems and server rules, and may get the player set back, kicked, or banned, the more likely the higher the speeds. Servers that do not allow flight kick a player who floats too long, hovering or rising, and the same goes for a floating vehicle.
  - The mod is disabled in multiplayer until the player enables it: in custom mode through the multiplayer mode on the configuration screen, and in OneConfig mode, where the master toggle is off until the player turns it on and the modules then apply on every server.
  - Landing after flying causes fall damage, and a mount that lands takes fall damage too, which horses, donkeys, mules, and camels pass on to the rider. Explain how to turn it off with the `fall_damage` game rule, by command and through the world settings, and that the game rule only protects players.
  - The server's player movement check can move the player back. Explain where it applies and how to turn it off with the `player_movement_check` game rule, by command and through the world settings, and that the server's vehicle checks, which that game rule does not cover, can move the vehicle back.
  - The mod does not try to get around any anti-cheat.
- Keep these warnings accurate. The client game tests verify fall damage, the game rule commands and screens, the kick on a server without `allow-flight` for Creative Flight, Free Flight, and a boat that Entity Flight keeps in the air, and no kick for the owner of a singleplayer world. The rest (the kick for rising, the mounts' fall damage, the vehicle checks and their limits) comes from reading the game's code; check it again after porting to a new Minecraft version.

### Scope and behavior

- Client-only: `fabric.mod.json` declares `"environment": "client"`. There is no server-side component and no networking.
- The modules (`config.Module`) each have a toggle and a toggle key binding:
  - Creative Flight lets the player toggle vanilla Creative flight by double-tapping jump. Flight stays vanilla apart from its speed: its controls, and landing ending it. Its speed setting scales both the horizontal flying speed (`Player.getFlyingSpeed`) and the vertical push in `LocalPlayer.aiStep`, except in Spectator mode, whose scroll wheel adjusts its own speed. With "take off on enable", the module becoming active during play in the same world (by its key, the configuration screen, OneConfig, or a mode change) starts a flight, jumping first on the ground; joining a world does not count.
  - Free Flight sets the local player's velocity every tick in place of `Player.travel`: the movement keys move the player in the direction of the view, jump rises, sneak sinks, and the player hovers without input, so gravity, friction, fluids, and their currents have no effect. Fixed behaviors, not settings: the player does not crouch or swim, and jump does not open the elytra. They are local only: the sneak key still reaches the server. Sneaking on the ground still stops the player at edges (`isStayingOnGroundSurface` stays vanilla), because the server applies that rule to a player it sees sneaking without flying and would move the player back.
  - The Jetpack sets the upward velocity to the jump power (`getJumpPower`) while jump is held, right before vanilla applies the movement, so the player rises steadily and falls once it is let go. Walking stays vanilla. It does nothing while the player flies with the ability, glides, rides, climbs, or is in a liquid. It has no settings.
  - Entity Flight moves the vehicle the local player controls (`getControlledVehicle`, so not minecarts) at the set speeds: boats in place of their floating (`AbstractBoatMixin`), ridden mobs in place of their travel (`LivingEntityMixin`). The vehicle faces where the player looks, the movement keys move it, the "Vehicle Ascend" (Space) and "Vehicle Descend" (Left Control) key bindings raise and lower it, and without them it sinks at the descent speed, zero (hovering) by default. Sneak still dismounts, and the vehicle's own jumps are held back (`jumpableVehicle`). The server's vehicle corrections apply as in vanilla.
- Free Flight, Creative Flight, and the Jetpack move the player themselves and exclude each other (`Module.isExclusive`): turning one on turns the others off, in `ModuleToggles`, which also keeps only the first in declaration order from a hand-edited file, on the configuration screen, and on OneConfig's page. Entity Flight moves the vehicle and combines with any of them.
- Speeds (`config.Speed`): where vanilla has a matching speed, a setting is a multiple of it (Creative Flight's, 0% to 400% in steps of 10%); otherwise it is an absolute speed in blocks per second (Free Flight's and Entity Flight's, 0 to 50 in steps of 0.1). Free Flight's defaults, 11.0 and 7.5, are about those of vanilla Creative flight; Entity Flight's are 10.0, 5.0, and a descent speed of 0. `ModuleOptions`'s canonical constructor clamps and rounds every speed, so every source of values yields the same values.
- Only the local player (`LocalPlayer`) and the vehicle it controls are affected. The `mayfly` ability keeps the value the game mode and the server set, so fall damage, sprinting while hungry, and everything else that reads it stay vanilla; only the double-tap check in `LocalPlayer.aiStep` treats the player as allowed to fly.
- While Creative Flight is active, game mode changes and ability updates from the server never end the flight; they may still start it, as in vanilla. Only the player ends the flight, by double-tapping jump or by landing.
- When a module stops being active (toggled off, disabled mode selected, the master toggle turned off, or the current server ruled out), Creative Flight ends a flight that only the mod allowed (flying without `mayfly`), and the other modules hand the movement back to vanilla.
- Out of scope, and must not be added: noclip, preventing fall damage, and anything that hides flight from the server or tries to get around anti-cheat, for example faking the on-ground flag, altering, suppressing, or ignoring packets (including the server's vehicle corrections), or avoiding the floating kick.
- Configuration mode, shown as the first button of the configuration screen, as in noclip:
  - Disabled: no module is ever active, and the toggle keys and the scroll wheel change nothing; the keys only report that the mod is disabled in its settings.
  - Custom: the mod's own settings apply: the module toggles, their options, and the scene rules (the scene defaults, the reset rules, the multiplayer mode, and the server list).
  - OneConfig: the settings registered with OneConfig apply. The toggle on the mod's card (`@MasterToggle`, the property `enabled`, off by default) is a master toggle: while it is off, no module is active, the toggle keys and the scroll wheel change nothing and the keys report it (`MASTER_OFF`), and OneConfig greys out the mod's page itself, as it does for every `@MasterToggle` (no `disableAllUnless` is needed). The page holds each module's toggle and options, with Creative Flight on by default, so a 1.x OneConfig file, which holds only `enabled`, keeps its meaning. Turning an exclusive module on there turns the others off, through callbacks registered with `addCallback`. OneConfig has no scene rules: once the master toggle is on, the modules apply in singleplayer and on every server, and OneConfig's profiles, each with its own values, take the place of server lists. The mod's own screen shows the master toggle and the values OneConfig applies greyed out, without the scene defaults, reset and multiplayer sections, next to an "Open in OneConfig" button, which opens the mod's page, and the mode button's tooltip repeats the multiplayer warning. In OneConfig's mod list, the name bar of the mod's card switches the master toggle and is blue while it is on; no key binding switches it. The toggle keys and the scroll wheel change the page's settings, and the page follows them. This mode is only offered when OneConfig is installed.
  - The mode is stored only once the player picks one with the mode button. Until then, OneConfig mode applies while OneConfig is installed and Custom mode otherwise; a configuration file from 1.0.0 keeps its settings and has no chosen mode. If the configuration file selects OneConfig mode but OneConfig is missing, the mod behaves as in Custom mode and keeps the saved mode until the player changes it.
- `FlightController` is the single owner of which modules are active, which is the master toggle being on (`FlightSettings.masterEnabled`, always on outside OneConfig), the module's toggle being on, and the current scene (singleplayer or a multiplayer server, determined on join) being allowed; of the rule that keeps the player flying across ability updates; and of whether Creative Flight has just become active. It reads the settings of the configuration mode through suppliers, so the logic game test can give it any settings. Settings without scene rules (OneConfig's) allow every scene and reset nothing.
- Every module is off by default. The toggle key bindings, "Toggle Creative Flight", "Toggle Free Flight", "Toggle Jetpack", and "Toggle Entity Flight", are unbound by default. "Toggle Creative Flight" keeps the id `key.flight.toggle` of 1.x's "Toggle Flight Ability", so existing bindings carry over. A toggle switches whether the module applies, not the flying state itself (apart from take off on enable). Each toggle changes the settings of the configuration mode (the mod's own in custom mode, OneConfig's in OneConfig mode), shows the new state on the action bar, and saves it, so it persists across game restarts; in disabled mode, and in OneConfig mode while the master toggle is off, it changes nothing.
- "Scroll to Adjust Speed", unbound by default: while it is held, the scroll wheel adjusts the speeds of the module that moves the player instead of switching the hotbar slot, as scrolling adjusts the flying speed in Spectator mode: Entity Flight's while it flies the controlled vehicle, else Free Flight's, else Creative Flight's while the player flies with it active, and never in Spectator mode. Each notch changes a speed by about a tenth of its default, in whole steps of its precision (`Speed.scrollSteps`); Entity Flight's descent speed stays as it is. The new speeds are saved and shown on the action bar. Without the key, or without such a module, the scroll wheel stays vanilla.
- The scene rules in this and the next three points (`SceneRules`) exist only in custom mode and apply to every module. Defaults depend on the module and the scene: a singleplayer default (worlds hosted by this client, including ones opened to LAN) and a server default (servers the multiplayer mode allows). All are off by default.
- Reset rules restore every module's default for the scene when the player joins an allowed scene: "reset on world exit" for every world, and "reset on game exit" for the first allowed world after the game starts. Both are off by default. Resets happen on join so that they use the next scene's defaults and still work after a crash.
- The multiplayer mode is a hard limit for every module: `DISABLED` (the default) rules out every server, `WHITELIST` allows only servers in the server list, and `BLACKLIST` allows every server except those in it. On a ruled-out server every module stays off and the toggle keys only report that the mod is disabled there. Joining another player's LAN world or a Realm counts as multiplayer.
- Server list entries match the connected address by host (case-insensitive, after IDN conversion, and required to be a valid domain name or IP address) and by port only when the entry specifies one.
- `flight.json` nests one object per module (`creativeFlight`, `freeFlight`, `jetpack`, `entityFlight`) with its toggle, its scene defaults, and its options; the mode and the other scene rules stay at the top level. A 1.x file is converted on load: its top-level `enabled`, `singleplayerDefault`, and `multiplayerDefault` move to `creativeFlight`, and the rewritten file leaves them out.
- The configuration screen is built from vanilla widgets and opens through Mod Menu, a key binding, "Open flight Settings", which is also unbound by default, and the "Original menu" link on OneConfig's page. Below the mode button, each module has a section with its toggle, its options, and in custom mode its scene defaults, followed by the reset and multiplayer sections. Settings are laid out two per row where a section has two.

### Localization

- All user-facing text, including key binding names, the key binding category, action bar messages, and the configuration screen, uses translation keys. `SettingKeys` holds the settings' keys as compile-time constants, so OneConfig's annotations can use them. Never hard-code display strings.
- Provide translations for `en_us` and `zh_cn`, and keep both complete whenever a translation key is added or changed.

### Dependencies

- Required: Fabric Loader and Fabric API.
- Optional: Mod Menu, declared under `suggests` in `fabric.mod.json`. The mod must load and work normally without it, so Mod Menu classes may only be referenced from the Mod Menu entrypoint.
- Optional: [OneConfig](https://modrinth.com/mod/oneconfig), approved by the user and declared under `suggests`. The build only compiles against its API (`clientCompileOnly`); it is never bundled. OneConfig classes may only be referenced from the `com.urntt.flight.compat.oneconfig` package, which OneConfig reaches through its `oneconfig:config` entrypoint, so the mod loads and works normally without it. The rest of the mod reaches it only through `compat.OneConfigBridge`.
- Test-only: OneConfig and its dependencies (Fabric Language Kotlin, PolyCompose), from the Modrinth Maven repository at the Modrinth version ids in `gradle.properties` next to `oneconfig_version`, are loaded into the development client only with `-PoneConfigRuntime=true`. Update the ids together with `oneconfig_version`.
- Configuration is hand-written without a config library: a JSON file in the Fabric config directory, serialized with Gson (bundled with Minecraft). Any configuration screen uses vanilla widgets.
- Do not add other dependencies without the user's explicit approval.

### Implementation

- Language: Java only.
- Source sets: `src/main` holds only `fabric.mod.json` and the icon. All code and client resources live in `src/client`, and the client game tests live in `src/gametest`.
- Mixins: prefer the MixinExtras injectors bundled with Fabric Loader (for example `@ModifyExpressionValue` and `@WrapOperation`) over `@Redirect` and `@Overwrite`, to stay compatible with other mods and keep porting work small. The game tests carry test-only mixins of their own in `src/gametest` (`flight.gametest.mixins.json`), which never ship in the mod.
- OneConfig's settings are written through their properties in the config tree (`getTree().getProp(...).setAs(...)`), never by assigning the fields: OneConfig's mod card and page only follow changes made through the properties, and only then do the callbacks that keep the modules exclusive run. Setting a property does not write OneConfig's file until OneConfig saves for another reason, such as its screen closing, so `setToggles` and `setOptions` call `save()` right after, as every setter of the mod's own configuration saves. The property ids are the field names, held as constants in `compat.OneConfigBridge`.
- OneConfig's annotations take their titles and descriptions from `SettingKeys` and their ranges from `Speed`'s constants. Do not use their deprecated `*Translation` attributes: OneConfig translates a title that is a translation key itself. Absolute speeds show only their number in OneConfig's narrow value boxes, so their descriptions name the unit.
- The icon follows those of noclip and the user's other mods: the same hair clip, with a figure flying superman-style with a faint speed trail in place of their pictogram. Its source is `art/icon.svg`. `src/main/resources/assets/flight/icon.png` is rendered from it at 512 x 512 pixels with a transparent background; render it again whenever the SVG changes.

### Testing

- The client game tests in `src/gametest` cover the address matching, the configuration defaults, modes and upgrades from 1.x, the reset rules, the ability update rule, the master toggle, the exclusive modules, the speeds and their scrolling, and the velocities Free Flight and Entity Flight compute (`FlightLogicGameTest`); the configuration modes and screens (`FlightConfigScreenGameTest`); in singleplayer, Creative Flight's taking off, speed, take off on enable, game mode changes, landing, fall damage and the `fall_damage` game rule, Free Flight's speeds, hovering, standing, edges, water and elytra, the Jetpack's rise and walking, Entity Flight on a boat and a horse, the scroll wheel, staying connected, the toggle keys in each configuration mode, reset on world exit, and the game rule screens (`FlightClientGameTest`); and each multiplayer mode, OneConfig mode, and the vanilla kick for floating on a local dedicated server (`FlightMultiplayerGameTest`). Keep them passing and extend them when behavior changes.
- The world tests measure movement tick by tick and log the measurements. The server, which does not know about Free Flight, sends the crouching or swimming pose it sees, which the client replaces on its next tick, so `FlightClientGameTest` records the player's pose at the end of each client tick and checks that one.
- The run directory starts empty, so `FlightConfigScreenGameTest` runs before the tests that join a world to see the configuration without a chosen mode. It leaves custom mode selected, and the world tests select custom mode themselves.
- OneConfig stores its settings in the same config directory as the mod's own `flight.json` and watches its files, so its config file must keep a different name (`flight-oneconfig.json`).
- With OneConfig loaded, `FlightClientGameTest` checks OneConfig's file right after a key toggle and a scroll, before anything opens OneConfig's screen (closing it saves, which would hide a missing `save()`). It also compares screenshots of OneConfig's mod list with the master toggle on and off: the card's name bar must turn from blue to grey. That check depends on OneConfig's look, so if it fails after a OneConfig update, start with the screenshots. It keeps screenshots of the mod's page with the master toggle off (greyed out) and on.
- No key binding switches the master toggle, so the tests switch it, and the page's toggles, as a player does on OneConfig's screens, through OneConfig's API. `OneConfigTestSupport` is the only test class that references OneConfig, and only runs while it is installed; the game tests compile against OneConfig's `config` and `ui` modules (`gametestCompileOnly`), which never reach the mod.
- `FlightConfigScreenGameTest` hovers every widget that has a tooltip on the configuration screen, in each configuration mode (and, without OneConfig, with OneConfig mode stored but missing) and in both languages, and checks that the whole tooltip lies inside the 854 x 480 window the tests run in, the smallest the game allows. A test-only mixin (`GuiGraphicsExtractorMixin`) records where vanilla draws each tooltip, and the check compares its line count with the hovered widget's own tooltip. It keeps screenshots of the mode and multiplayer mode tooltips. Keep tooltips short enough to pass it; English is usually the longest.
- A landing that causes fall damage makes the server send the player's velocity, which skews the next movement measurement. The world tests therefore turn the `fall_damage` game rule off, and the fall damage check turns it back on only while it measures the damage.
- Run the client game tests twice: without extra mods, and with `-PoneConfigRuntime=true`, which also checks OneConfig mode; CI does both. With OneConfig loaded, a failing test crashes the game but the process does not exit, so a failing run only ends at its timeout: `timeout-minutes` in CI, and run it under `timeout` locally.
- While OneConfig has no build for the targeted Minecraft version, its Modrinth version ids in `gradle.properties` stay empty: `-PoneConfigRuntime=true` then fails with a message, and CI skips that run. Once OneConfig publishes a build, set the ids together with `oneconfig_version` and run the tests with OneConfig again.
- Headless machines such as CI render with Mesa's lavapipe, a Vulkan driver that runs on the CPU, because Xvfb offers no sRGB-capable OpenGL visuals. Since 26.4, Minecraft's Vulkan backend skips CPU devices unless the system property `renderpearl.vulkan.allowcpudevice` is set, so `build.gradle` sets it for the `clientGameTest` run only. Without a backend the game shows a blocking error dialog, so a headless run then hangs instead of failing.
- The dedicated server needs `eula = true` in the `configureTests` block of `build.gradle`; it accepts the Minecraft EULA only for that local test server.
- After porting to a new Minecraft version, run the client game tests. A successful build does not prove that the mixins still have the intended effect.
- `README.md` describes how to run them, including on a headless machine.

### CI, releases, and changelog

- GitHub Actions (`.github/workflows/build.yml`) builds the project and runs the client game tests on every push and pull request: without extra mods and, while OneConfig has a build for the targeted Minecraft version, with OneConfig.
- Both workflows cache Gradle's dependencies through `actions/setup-java` and share that cache, because Maven Central rate-limits GitHub's runners. The cache key covers the Gradle files and `gradle.properties` without `mod_version`, so a release build restores what the CI build of the same commit downloaded, and a release commit reuses the cache of the commit before it.
- Maintain `CHANGELOG.md` following [Keep a Changelog](https://keepachangelog.com/). Record every user-visible change under `Unreleased` in the same change that introduces it.
- `.github/workflows/release.yml` builds the mod and publishes a GitHub Release for the project version, with the jar attached and the matching `CHANGELOG.md` section as release notes. It runs when a tag `v<version>` (for example `v1.0.0+26.3`) is pushed, or when started manually on a branch, in which case it creates that tag on the branch's latest commit. It fails if a pushed tag does not match the project version, if the changelog has no section for the version, or if the release already exists.
- Release only when the user asks. To release, set `mod_version` in `gradle.properties`, rename `Unreleased` in `CHANGELOG.md` to `[<version>] - <YYYY-MM-DD>` above a new empty `Unreleased` section, commit, and push. Then start the release workflow on `main`. Claude Code cloud sessions cannot push tags, so start the workflow through the GitHub Actions API instead.

## Engineering principles

- Fix root causes, not symptoms. Diagnose the underlying cause before implementing a permanent fix. If an immediate mitigation is necessary, treat it as temporary and follow through with a root-cause fix.
- Prefer configuration-driven design for values that are expected to vary by environment, deployment, or product requirements. Avoid unexplained or duplicated magic values, but do not introduce configuration where a well-named constant is the clearer source of truth.
- Preserve a single source of truth and clear ownership for data, state, configuration, business logic, and authoritative documentation. Avoid duplicating canonical information across multiple locations.
- Do not maintain parallel legacy and replacement implementations without an explicit migration and removal plan.

## Documentation

- Keep documentation aligned with the code. When a code change affects documented behavior, APIs, architecture, configuration, workflows, or usage, update the relevant documentation in the same change.
- Keep each document's responsibility clear. For example, use `README.md` for project overview and usage, and `VISION.md` for product direction, architectural principles, or long-term decisions.
- Always specify a language identifier for fenced code blocks in Markdown.

## Language

- Communicate with the user in Chinese, including explanations, progress updates, and user-facing planning.
- Use English for development artifacts, including source code, comments, docstrings, documentation, READMEs, Git branch names, commit messages, and other deliverables intended to live in the repository.
- As an exception, `README.md` may include a Simplified Chinese translation alongside the English text.

## Git

- Do not change or override the Git author or committer identity. When an identity must be configured for commits created during the task, use:
  - Name: `urntt`
  - Email: `urntts@gmail.com`
- Do all actions on the user's behalf. Do not rewrite existing commit authorship unless explicitly requested. Do not add `Co-Authored-By` trailers or session links to commit messages or pull request descriptions.
- Develop on `main` and push directly to it. Branches and pull requests are not required.
- Because changes land on `main` without review, make sure `./gradlew build` and the client game tests pass locally before pushing.
- If a branch is used, give it a category-based prefix that reflects the purpose of the change, such as `feat/`, `fix/`, `refactor/`, `docs/`, `test/`, or `chore/`.
- Follow the [Conventional Commits](https://www.conventionalcommits.org/) specification for commit messages.
