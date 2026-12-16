# AGENTS.md

Instructions for AI coding agents working in this repository. `CLAUDE.md` imports this file, so keep all agent guidance here.

## Project

`flight` is a client-side [Fabric](https://fabricmc.net/) mod for Minecraft: Java Edition that lets the local player fly like in Creative mode in every game mode, including Survival and Adventure: double-tapping jump takes off.

Related repositories:

- [urntt/noclip](https://github.com/urntt/noclip) is the model for the configuration: the configuration modes, the configuration screen, and the optional OneConfig integration. Keep the mods consistent in style and behavior where they overlap.
- [urntt/nojumpdelay](https://github.com/urntt/nojumpdelay) has the same structure and, like this mod, a single toggle; it applied noclip's configuration to such a mod first. Consult it for verified API usage.
- Do not add a dependency on either mod.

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
  - Using it in multiplayer may conflict with server anti-cheat systems and server rules, and may get the player set back, kicked, or banned. Servers that do not allow flight kick a player who floats too long.
  - The mod is disabled in multiplayer until the player enables it: in custom mode through the multiplayer mode on the configuration screen, and in OneConfig mode, where the feature is off until the player turns it on and then applies on every server.
  - Landing after a flight causes fall damage. Explain how to turn it off with the `fall_damage` game rule, by command and through the world settings.
  - The server's player movement check can move the player back. Explain where it applies and how to turn it off with the `player_movement_check` game rule, by command and through the world settings.
  - The mod does not try to get around any anti-cheat.
- Keep these warnings accurate: they are verified by the client game tests (fall damage, the game rule commands and screens, the kick on a server without `allow-flight`, no kick for the owner of a singleplayer world).

### Scope and behavior

- Client-only: `fabric.mod.json` declares `"environment": "client"`. There is no server-side component and no networking.
- The mod only lets the player toggle vanilla Creative flight by double-tapping jump. Flight itself stays vanilla: its speed, its controls, and landing ending it.
- Out of scope, and must not be added: changing flight speed, noclip, preventing fall damage, and anything that hides flight from the server or tries to get around anti-cheat (for example faking the on-ground flag, altering or suppressing movement packets, or avoiding the floating kick).
- Only the local player (`LocalPlayer`) is affected. The `mayfly` ability keeps the value the game mode and the server set, so fall damage, sprinting while hungry, and everything else that reads it stay vanilla; only the double-tap check in `LocalPlayer.aiStep` treats the player as allowed to fly.
- While the feature is active, game mode changes and ability updates from the server never end the flight; they may still start it, as in vanilla. Only the player ends the flight, by double-tapping jump or by landing.
- When the feature stops being active (toggled off, disabled mode selected, or the current server ruled out), a flight that only the mod allowed (flying without `mayfly`) ends.
- Configuration mode, shown as the first button of the configuration screen, as in noclip:
  - Disabled: the feature is never active, and the toggle key changes nothing and only reports that the mod is disabled in its settings.
  - Custom: the mod's own settings apply: the main toggle and the scene rules (the scene defaults, the reset rules, the multiplayer mode, and the server list).
  - OneConfig: the settings registered with OneConfig apply. OneConfig manages only the main toggle, the toggle on the mod's card, which is off by default. It has no scene rules: once the toggle is on, the feature applies in singleplayer and on every server, and OneConfig's profiles, each with its own values, take the place of server lists. The mod's own screen shows the main toggle greyed out with the value OneConfig applies, without the defaults, reset and multiplayer sections, next to an "Open in OneConfig" button, and the mode button's tooltip repeats the multiplayer warning. In OneConfig's mod list, the name bar of the mod's card switches the toggle and is blue while it is on; the toggle key changes the same toggle, and the card follows it. The mod's own OneConfig page has no settings to show, so "Open in OneConfig" opens the mod list. This mode is only offered when OneConfig is installed.
  - The mode is stored only once the player picks one with the mode button. Until then, OneConfig mode applies while OneConfig is installed and Custom mode otherwise; a configuration file from 1.0.0 keeps its settings and has no chosen mode. If the configuration file selects OneConfig mode but OneConfig is missing, the mod behaves as in Custom mode and keeps the saved mode until the player changes it.
- `FlightController` is the single owner of whether the feature is active, which is the main toggle being on and the current scene (singleplayer or a multiplayer server, determined on join) being allowed, and of the rule that keeps the player flying across ability updates. It reads the settings of the configuration mode through suppliers, so the logic game test can give it any settings. Settings without scene rules (OneConfig's) allow every scene and reset nothing.
- The main toggle is off by default. A configurable key binding, "Toggle Flight Ability", toggles it; it switches whether the player can take off, not the flying state itself. It is unbound by default. Each toggle changes the settings of the configuration mode (the mod's own in custom mode, OneConfig's in OneConfig mode), shows the new state on the action bar, and saves it, so it persists across game restarts; in disabled mode it changes nothing.
- The scene rules in this and the next three points (`SceneRules`) exist only in custom mode. Defaults depend on the scene: a singleplayer default (worlds hosted by this client, including ones opened to LAN) and a server default (servers the multiplayer mode allows). Both are off by default.
- Reset rules restore the scene's default when the player joins an allowed scene: "reset on world exit" for every world, and "reset on game exit" for the first allowed world after the game starts. Both are off by default. Resets happen on join so that they use the next scene's default and still work after a crash.
- The multiplayer mode is a hard limit: `DISABLED` (the default) rules out every server, `WHITELIST` allows only servers in the server list, and `BLACKLIST` allows every server except those in it. On a ruled-out server the feature stays off and the toggle key only reports that it is disabled there. Joining another player's LAN world or a Realm counts as multiplayer.
- Server list entries match the connected address by host (case-insensitive, after IDN conversion, and required to be a valid domain name or IP address) and by port only when the entry specifies one.
- The configuration screen is built from vanilla widgets and opens through Mod Menu, a second key binding, "open settings", which is also unbound by default, and the "Original menu" link on OneConfig's page. Settings are laid out under section headers, two per row where a section has two.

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
- OneConfig's toggle is written through its property in the config tree (`getTree().getProp(...).setAs(...)`), never by assigning the field: OneConfig's mod card only follows changes made through the property. Setting the property does not write OneConfig's file until OneConfig saves for another reason, such as its screen closing, so `setEnabled` calls `save()` right after, as every setter of the mod's own configuration saves.
- The icon follows those of noclip and the user's other mods: the same hair clip, with a figure flying superman-style with a faint speed trail in place of their pictogram. Its source is `art/icon.svg`. `src/main/resources/assets/flight/icon.png` is rendered from it at 512 x 512 pixels with a transparent background; render it again whenever the SVG changes.

### Testing

- The client game tests in `src/gametest` cover the address matching, the configuration defaults, modes and upgrades, the reset rules and the ability update rule (`FlightLogicGameTest`); the configuration modes and screens (`FlightConfigScreenGameTest`); taking off, game mode changes, landing, fall damage and the `fall_damage` game rule, staying connected in singleplayer, the toggle key in each configuration mode, reset on world exit, and the game rule screens in singleplayer (`FlightClientGameTest`); and each multiplayer mode, OneConfig mode, and the vanilla kick for floating on a local dedicated server (`FlightMultiplayerGameTest`). Keep them passing and extend them when behavior changes.
- The run directory starts empty, so `FlightConfigScreenGameTest` runs before the tests that join a world to see the configuration without a chosen mode. It leaves custom mode selected, and the world tests select custom mode themselves.
- OneConfig stores its settings in the same config directory as the mod's own `flight.json` and watches its files, so its config file must keep a different name (`flight-oneconfig.json`).
- With OneConfig loaded, `FlightClientGameTest` checks OneConfig's file right after a key toggle, before anything opens OneConfig's screen (closing it saves, which would hide a missing `save()`). It also compares screenshots of OneConfig's mod list with the toggle on and off: the card's name bar must turn from blue to grey. That check depends on OneConfig's look, so if it fails after a OneConfig update, start with the screenshots.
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
