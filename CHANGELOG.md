# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html). Each version carries the targeted Minecraft version as build metadata, for example `1.0.0+26.3`.

## [Unreleased]

## [1.2.0+26.4] - 2026-12-18

### Added

- Add **Free Flight**, a module with its own toggle key, **Toggle Free Flight**, unbound by default. The movement keys move you in the direction you look, jump rises, sneak sinks, and you hover in place without input. Gravity, friction, and water have no effect, sneaking does not crouch, and jump does not open the elytra. Sneaking on the ground still stops you at edges, because the server applies that rule. Its horizontal and vertical speeds can be set from 0 to 50 blocks per second; they default to about those of Creative flight, 11 and 7.5. Free Flight, Creative Flight, and the Jetpack exclude each other: turning one on turns the others off.
- Add a **Jetpack**, a module with its own toggle key, **Toggle Jetpack**, unbound by default. Holding jump pushes you up steadily at the speed a jump starts with, faster with Jump Boost, and you fall as usual once you let go. Walking stays vanilla, and it does nothing while flying, gliding, riding, climbing, or in water or lava.
- Add **Entity Flight**, a module with its own toggle key, **Toggle Entity Flight**, unbound by default. It flies the vehicle you steer, such as a boat, a saddled horse, a pig steered with a carrot on a stick, or a happy ghast, but not a minecart. The movement keys move it in the direction you look, the new **Vehicle Ascend** and **Vehicle Descend** key bindings, Space and Left Control by default, raise and lower it, and without them it sinks at the descent speed, which is 0 by default, so it hovers. Gravity, friction, and water have no effect, the vehicle's own jumps, such as a horse's leap, are held back, and sneak still dismounts. Its horizontal, vertical, and descent speeds can be set from 0 to 50 blocks per second and default to 10, 5, and 0. Entity Flight works together with the other modules.
- Add the **Scroll to Adjust Speed** key binding, unbound by default. While it is held, the scroll wheel adjusts the speeds of the module that moves you instead of switching the hotbar slot, as it adjusts the flying speed in Spectator mode: Entity Flight's while it flies your vehicle, otherwise Free Flight's, otherwise Creative Flight's while you fly. Each notch changes them by about a tenth of their defaults, Entity Flight's descent speed stays as it is, and the new speeds are saved and shown on the action bar.
- Add a **Speed** setting to Creative Flight, from 0% to 400% of vanilla flight, which scales both the horizontal and the vertical flying speed. Spectator mode keeps the vanilla speed.
- Add **Take Off on Enable** to Creative Flight, off by default: turning Creative Flight on during play starts a flight right away, jumping first when on the ground. Joining a world does not count.

### Changed

- The flight ability is now called **Creative Flight**, and its key binding **Toggle Creative Flight**. The key binding keeps its binding.
- The configuration file keeps each module's settings in an object of its own. Files from earlier versions are converted when the game starts, keeping their settings.
- In OneConfig mode, the toggle on the mod's card is now a master toggle, still off by default: while it is off, every module is off, the toggle keys change nothing and say so, and the mod's OneConfig page is greyed out. The page holds each module's toggle and its options, with Creative Flight on by default, so turning the card on works as before. The toggle keys and the scroll wheel change the settings on the page, and turning one of Free Flight, Creative Flight, and the Jetpack on there turns the others off. The configuration screen shows the master toggle greyed out, and **Open in OneConfig** opens the mod's page again.
- The mod's description now names its four modules, and the description of the **Disabled** configuration mode covers every module and the scroll wheel.

## [1.1.1+26.4] - 2026-12-13

### Changed

- Update to Minecraft 26.4.
- **Open in OneConfig** on the configuration screen now opens OneConfig's mod list, where the mod's card holds its toggle, instead of the mod's empty page in OneConfig.

### Fixed

- In OneConfig mode, the mod's card in OneConfig now follows changes made with the toggle key. It used to show the old state until the game restarted.
- The tooltip of OneConfig mode on the configuration screen no longer runs off the top of the screen in small windows. Its description and the multiplayer warning it shares with the multiplayer mode are shorter.

## [1.1.0+26.3] - 2026-12-11

### Added

- Add a configuration mode as the first button of the configuration screen. **Disabled** turns the flight ability off and makes the toggle key change nothing, **Custom** uses the mod's own settings, and **OneConfig** uses the setting in OneConfig.
- Add optional [OneConfig](https://modrinth.com/mod/oneconfig) support. OneConfig manages the mod's toggle on its card, which is off by default. It has no defaults, reset rules, or multiplayer settings: once the mod is turned on there, it applies in singleplayer and on every server, and OneConfig profiles take the place of server lists. In OneConfig mode, the toggle key changes OneConfig's setting.

### Changed

- The mod is now off by default, and so are the singleplayer and server defaults. Settings from earlier versions are kept.
- Until a configuration mode is chosen, OneConfig mode applies when OneConfig is installed, and custom mode otherwise.
- The configuration screen shows the defaults, reset, and multiplayer settings two per row and only lets you change the settings in custom mode. In the other modes it shows the values that apply.
- The multiplayer mode is now labeled "Multiplayer Mode", and its tooltip warns that servers with anti-cheat may set you back, kick you, or ban you, and that servers that do not allow flight kick you after a few seconds in the air.
- New mod icon: a figure flying with a speed trail.

## [1.0.0+26.3] - 2026-10-02

### Added

- Let the local player fly like in Creative mode in every game mode, including Survival and Adventure: double-tap jump to take off.
- Keep the player flying when the game mode changes while the mod is enabled. Landing or double-tapping jump still ends the flight, and turning the mod off ends a flight that only the mod allowed.
- Add a "Toggle Flight Ability" key binding, unbound by default, that turns the ability to take off on or off and shows the new state on the action bar.
- Add a configuration screen built from vanilla widgets, with separate defaults for singleplayer worlds and allowed servers, and options to reset to the default on world exit or game exit. The mod is enabled by default.
- Add multiplayer modes (disabled, whitelist, blacklist) and a server list screen for editing the addresses they use. The mod is disabled on multiplayer servers by default.
- Add an "Open flight Settings" key binding, unbound by default, so the configuration screen is available without Mod Menu, which is optional.
- Save all settings to `config/flight.json`.
- Add English and Simplified Chinese translations.
- Add a mod icon.
