# flight

## English

English | [中文](#中文)

A simple client-side Fabric mod for Minecraft: Java Edition that lets you fly like in Creative mode in every game mode, including Survival and Adventure.

Double-tap jump (Space by default) to take off, just like in Creative mode. Flying works the same way too: hold jump to rise, sneak to descend, sprint to fly faster, and double-tap jump again or land to stop. Switching game modes while flying keeps you flying. Only your own player is affected.

## Warnings

**This mod is disabled in multiplayer by default.**

In custom mode, it stays off on every server until you allow servers in the multiplayer settings on its configuration screen. In OneConfig mode, the mod is off until you turn it on in OneConfig, and then it applies on every server you join.

The mod only changes your game client. The server still treats you as a player who cannot fly, which has the consequences below. **The mod does not try to get around any anti-cheat**, and it does not hide your flight from the server in any way.

### Multiplayer

This mod changes player movement. Servers that run anti-cheat systems may detect it, which can get your movement set back, get you kicked, or get you banned, and using it may break a server's rules. On some servers, and in some server game modes such as minigames, flying gets you kicked or banned. Check each server's rules before joining with this mod enabled. Use it in multiplayer at your own risk.

Servers that do not allow flight, which is the default (`allow-flight=false` in `server.properties`), kick a player who stays in the air for about four seconds with "Flying is not enabled on this server". Only the server's owner can change this setting.

### Fall damage

Because the server does not know that you are flying, it applies fall damage when you land, counting the height you came down since you last moved up. For example, flying 10 blocks up and landing costs 7 health (3.5 hearts), and coming down slowly does not help.

To turn fall damage off in a world, set the `fall_damage` game rule to `false`:

- **Command:** `/gamerule fall_damage false`
- **World settings:** open the game menu, then **World Options... → Edit Game Rules... → Player → Deal fall damage**, set it to **OFF**, and click **Done**. When creating a world, the same rule is under **More → Game Rules**.

Changing game rules in an existing world needs commands to be allowed in it. If they are not, turn on **Allow Commands** on the **World Options** screen, click **Apply Changes**, and open **World Options** again. On a server, only its operators can change game rules.

### Player movement check

The server checks how fast players move and moves a player back when the movement looks too fast. Singleplayer worlds run on a built-in server too: the world's owner is exempt from this check there, but players who join the world through **Open to LAN** are checked, and so is everyone on a server. To turn the check off, set the `player_movement_check` game rule to `false`:

- **Command:** `/gamerule player_movement_check false`
- **World settings:** open the game menu, then **World Options... → Edit Game Rules... → Player → Do player movement check**, set it to **OFF**, and click **Done**. When creating a world, the same rule is under **More → Game Rules**.

This game rule does not affect the kick for flying on servers that do not allow flight.

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api).
2. Download the jar from this repository's [Releases](https://github.com/urntt/flight/releases) page. Each release supports a single Minecraft version, shown after the `+` in its version number. For example, `1.0.0+26.3` is for Minecraft 26.3.
3. Put the jar into your `.minecraft/mods` folder.

[Mod Menu](https://modrinth.com/mod/modmenu) is optional. When installed, it opens the mod's configuration screen from its mod list.

[OneConfig](https://modrinth.com/mod/oneconfig) is optional. When installed, it can manage the mod's settings; see [Configuration modes](#configuration-modes).

## Usage

The mod is off until you turn it on. In custom mode, it stays off on multiplayer servers until you allow them in the multiplayer settings.

While the mod is enabled, double-tap jump to take off in any game mode. Game mode changes never end the flight; only double-tapping jump or landing does. Turning the mod off mid-flight drops you, unless your game mode lets you fly anyway (Creative or Spectator).

The mod adds two key bindings in **Options → Controls → Key Binds**, both unbound by default:

- **Toggle Flight Ability** turns the mod on or off, that is, whether double-tapping jump can take off, and shows the new state on the action bar. It does not start a flight by itself; turning it off mid-flight drops you as described above. On a server that the multiplayer settings rule out, it only shows that the mod is disabled there.
- **Open flight Settings** opens the configuration screen. With Mod Menu installed, you can also open it from the mod list, and with OneConfig installed, from the **Original menu** link on the mod's OneConfig page.

The toggle key changes the setting of the current configuration mode: the mod's own setting in custom mode, and OneConfig's in OneConfig mode. In disabled mode it changes nothing and only shows that the mod is disabled in its settings.

### Configuration modes

The first button on the configuration screen chooses where the settings come from:

| Mode | Meaning |
| --- | --- |
| Disabled | You can never take off in every game mode, and the toggle key changes nothing. A flight that only the mod allowed ends. |
| Custom | The settings on the mod's own configuration screen apply. |
| OneConfig | The toggle on the mod's card in OneConfig's mod list, which is off by default, turns the flight ability on and off: click the card's name bar, which is blue while the ability is on. OneConfig has no defaults, reset rules, or multiplayer settings: once you turn the mod on there, it applies in singleplayer and on every server you join. To use a different setting on some servers, use OneConfig profiles. The mod's own screen then shows the value OneConfig applies without letting you change it, and its **Open in OneConfig** button opens OneConfig's mod list. This mode is only offered when OneConfig is installed. |

Until you choose a mode, OneConfig mode applies when OneConfig is installed, and custom mode otherwise. Your choice is saved, and if you choose OneConfig mode and later remove OneConfig, the custom settings apply until you install it again or choose another mode.

### Settings

The mod's own settings are saved to `config/flight.json` as soon as you change them. In OneConfig mode, OneConfig saves its setting itself. The settings below can only be changed in custom mode; the defaults, reset, and multiplayer settings only exist there.

| Setting | Default | Meaning |
| --- | --- | --- |
| Flight Ability | Off | The current state, the same one the toggle key switches. |
| Singleplayer Default | Off | The state a reset restores in singleplayer worlds, including worlds you open to LAN. |
| Server Default | Off | The state a reset restores on servers that the multiplayer mode allows. |
| Reset on World Exit | Off | Every world starts from its default state instead of keeping the last state. |
| Reset on Game Exit | Off | After restarting the game, the first world where the mod is allowed starts from its default state. |
| Multiplayer Mode | Disabled | **Disabled**: never active on servers. **Whitelist**: active only on servers in the server list. **Blacklist**: active on all servers except those in the server list. |
| Server List | Empty | The addresses the whitelist and blacklist modes use. |

The multiplayer mode is a hard limit: on a server it rules out, the mod stays off whatever the current state is. Joining another player's LAN world or a Realm counts as multiplayer.

Server list entries are compared with the address you connect to, ignoring upper and lower case. An entry without a port, such as `mc.example.com`, matches the server on any port, while an entry with a port, such as `mc.example.com:25566`, matches only that port. The server list screen marks invalid addresses in red and does not save until they are fixed or removed.

## Development

Building requires the JDK version set by `java_version` in `gradle.properties`.

Build the mod:

```bash
./gradlew build
```

The jar is written to `build/libs/`.

Run the client game tests, which start Minecraft and check taking off, game mode changes, fall damage and the game rules in singleplayer, the multiplayer modes and the kick for flying on a local dedicated server, the key bindings, the configuration modes and settings screens, the reset rules, and the saved configuration:

```bash
./gradlew runClientGameTest
```

Run them again with OneConfig and its dependencies (Fabric Language Kotlin and PolyCompose) loaded in the development client, which also checks OneConfig mode. Their Modrinth version ids are set next to `oneconfig_version` in `gradle.properties`:

```bash
./gradlew runClientGameTest -PoneConfigRuntime=true
```

While OneConfig has no build for the Minecraft version in `gradle.properties`, those ids are empty, so this run stops with a message saying so, and CI skips it.

The game tests need a display. On a headless Linux machine, run them under Xvfb. Xvfb offers no sRGB-capable OpenGL visuals, so install Mesa's Vulkan driver (`mesa-vulkan-drivers` on Ubuntu), which renders on the CPU. The test run lets the game's Vulkan backend use such a CPU device, which it skips otherwise:

```bash
xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew runClientGameTest
```

Screenshots taken by the tests are saved to `build/run/clientGameTest/screenshots/`.

The multiplayer tests start a local dedicated server, so the test setup in `build.gradle` accepts the [Minecraft EULA](https://aka.ms/MinecraftEULA) for that test server.

## License

[MIT](LICENSE)

## 中文

[English](#english) | 中文

一个让你在任意游戏模式（包括生存模式和冒险模式）下都能像创造模式一样飞行的客户端模组。

和创造模式一样，双击跳跃键（默认为空格键）即可起飞。飞行的操作方式也完全相同：按住跳跃键上升，按住潜行键下降，疾跑可以飞得更快，再次双击跳跃键或落地即可停止飞行。飞行时切换游戏模式不会中断飞行。该模组只对自己有效。

## 警告

**该模组在多人游戏下默认禁用。**

在自定义模式下，它会在所有服务器上保持关闭，但是可以在配置界面的多人游戏设置中针对相关服务器手动开启。在 OneConfig 模式下，模组默认关闭，但是可以在 OneConfig 的界面中手动开启，并在每个服务器上生效。

该模组只修改你的游戏客户端。服务器仍然会把你当作不能飞行的玩家，因此会带来下面这些后果。**此模组不会尝试绕过任何反作弊系统**，也不会以任何方式向服务器隐藏你的飞行。

### 多人游戏

该模组会影响玩家的移动，使用它也可能违反服务器规则。运行反作弊系统的服务器可能会检测到它，从而导致你的移动被拉回、踢出或封禁。在某些服务器上，以及某些服务器游戏模式（例如小游戏）中，飞行会导致你被踢出或封禁。请在启用该模组加入服务器前查看各服务器的规则，并自行承担在多人游戏中使用的风险。

不允许飞行的服务器（这是默认设置，即 `server.properties` 中的 `allow-flight=false`）会把在空中停留大约四秒的玩家踢出，并提示“此服务器未启用飞行”。只有服务器的所有者才能修改这项设置。

### 摔落伤害

由于服务器不知道你在飞行，你落地时它会造成摔落伤害，下落高度从你最后一次上升之后开始计算。例如，飞到 10 格高再落地会损失 7 点生命值（3.5 颗心），缓慢下降也无济于事。

要在某个世界中关闭摔落伤害，请将游戏规则 `fall_damage` 设为 `false`：

- **命令：**`/gamerule fall_damage false`
- **世界设置：**打开游戏菜单，依次进入**世界选项… → 编辑游戏规则… → 玩家 → 摔落伤害**，将其设为**关**，然后点击**完成**。创建世界时，同一条规则位于**更多 → 游戏规则**中。

在已有的世界中修改游戏规则，需要该世界允许使用命令。如果不允许，请在**世界选项**界面中开启**允许命令**，点击**应用更改**，然后重新打开**世界选项**。在服务器上，只有管理员才能修改游戏规则。

### 玩家移动检查

服务器会检查玩家的移动速度，并在移动看起来过快时把玩家拉回。单人世界同样运行在内置服务器上：世界的房主在这里不受此检查限制，但通过**对局域网开放**加入该世界的玩家会受到检查，服务器上的所有玩家也都会受到检查。要关闭此检查，请将游戏规则 `player_movement_check` 设为 `false`：

- **命令：**`/gamerule player_movement_check false`
- **世界设置：**打开游戏菜单，依次进入**世界选项… → 编辑游戏规则… → 玩家 → 启用玩家移动检测**，将其设为**关**，然后点击**完成**。创建世界时，同一条规则位于**更多 → 游戏规则**中。

此游戏规则不影响不允许飞行的服务器因飞行而踢出玩家。

## 安装

1. 安装 [Fabric Loader](https://fabricmc.net/use/) 和 [Fabric API](https://modrinth.com/mod/fabric-api)。
2. 从仓库的[发布页](https://github.com/urntt/flight/releases)下载模组。每个模组版本都支持一个特定的 Minecraft 版本（模组版本号中加号后面那部分就对应这个版本的模组支持的 Minecraft 版本，比如模组版本 `1.0.0+26.3` 对应 Minecraft 26.3）。
3. 将下载的模组 jar 放进 `.minecraft/mods` 文件夹。

可选安装 [Mod Menu](https://modrinth.com/mod/modmenu)。安装后，该模组的配置界面可以从它的模组列表中打开。

可选安装 [OneConfig](https://modrinth.com/mod/oneconfig)。安装后，可以通过它管理该模组的设置，详见下方[配置模式](#配置模式)。

## 使用

该模组默认禁用，需要手动开启。在自定义模式下，在多人游戏中使用需要额外的手动开启步骤。

模组启用时，在任意游戏模式下双击跳跃键即可起飞。切换游戏模式永远不会结束飞行，只有双击跳跃键或落地才会。飞行途中关闭模组会让你掉落，除非你当前的游戏模式本身就允许飞行（创造模式或旁观模式）。

该模组在**选项 → 按键控制 → 按键绑定**中添加了两个可绑定项，默认均未绑定：

- **切换飞行能力**会开启或关闭模组（即双击跳跃键能否起飞），并在动作栏中提示新的状态。它本身不会让你起飞；飞行途中关闭会让你如上所述掉落。在被多人游戏设置排除的服务器中使用则只会提示该模组在此已禁用。
- **打开 flight 设置**会打开配置界面。若安装了 Mod Menu，可以从模组列表打开配置界面；若安装了 OneConfig，可以从该模组的 OneConfig 界面上的 **Original menu** 链接打开配置界面。

切换快捷键会根据当前配置模式修改对应设置：在自定义模式下会修改模组自己的开关设置，在 OneConfig 模式下则会修改 OneConfig 中的开关设置。在禁用模式下它不会修改任何设置，只会提示模组已在配置中禁用。

### 配置模式

配置界面的第一个按钮用于选择模组设置的来源。

| 模式 | 说明 |
| --- | --- |
| 禁用 | 始终不能在任意游戏模式下起飞，切换快捷键也不会改变任何设置。仅由该模组允许的飞行会随之结束。 |
| 自定义 | 使用模组自身配置界面中的设置。 |
| OneConfig | 通过 OneConfig 模组列表中对应模组卡片上的开关控制飞行能力，默认关闭：点击卡片的名称栏即可切换，飞行能力开启时名称栏显示为蓝色。只有安装了 OneConfig 后才能选择此模式。该模式下，模组自身的配置界面会显示 OneConfig 当前生效的值，但不能在这里修改。OneConfig 不提供默认值、恢复默认规则或多人游戏设置：在 OneConfig 中启用模组后，飞行能力会在单人游戏和加入的所有服务器上生效。如需按服务器区分，请使用 OneConfig profile。**在 OneConfig 中打开**按钮会打开 OneConfig 的模组列表。 |

在手动选择配置模式之前，如果已经安装了 OneConfig，默认会使用 OneConfig 模式。如果没有安装 OneConfig，则默认使用自定义模式。选择的配置模式会被保存。如果选择了 OneConfig 模式，但随后卸载了 OneConfig，那么模组会暂时使用自定义设置，直到重新安装 OneConfig 或选择其他模式。

### 设置

模组自身的设置保存在 `config/flight.json`。每次修改设置时，配置文件都会立即保存。在 OneConfig 模式下，设置由 OneConfig 自行保存。以下设置只能在自定义模式下修改。默认状态、重置规则和多人游戏设置也只存在于该模式中。

| 设置 | 默认值 | 说明 |
| --- | --- | --- |
| 飞行能力 | 关闭 | 当前是否能双击跳跃键起飞，和切换快捷键控制的是同一个设置。 |
| 单人模式默认启用 | 关闭 | 需要恢复默认时，单人世界里飞行能力恢复成的状态，包括开放至局域网的世界。 |
| 服务器默认启用 | 关闭 | 需要恢复默认时，在多人模式允许的服务器上飞行能力恢复成的状态。 |
| 退出世界时恢复默认 | 关闭 | 每个世界都从默认状态开始，而不是沿用上次的状态。 |
| 退出游戏时恢复默认 | 关闭 | 重启游戏后，第一个允许生效的世界从默认状态开始。 |
| 多人模式 | 全部禁用 | **全部禁用**：在所有多人服务器上都不允许生效。**白名单**：只在服务器列表中的服务器上允许生效。**黑名单**：在服务器列表以外的服务器上允许生效。 |
| 服务器列表 | 空 | 白名单和黑名单模式使用的服务器地址。 |

多人模式限制是一个强限制。如果当前服务器被多人模式排除，那么无论当前开关状态如何，模组都不会生效。加入其他玩家开放的局域网世界或 Realm 也视为多人游戏。

服务器列表中的条目会与实际连接的服务器地址进行比较，不区分大小写。不带端口的条目（例如 `mc.example.com`）会匹配该服务器的所有端口，而带端口的条目（例如 `mc.example.com:25566`）只会匹配指定端口。服务器列表界面会以红色标记无效地址，在修正或删除这些地址之前无法保存。

## 开发

构建模组需要使用 `gradle.properties` 中 `java_version` 指定的 JDK 版本。

构建模组：

```bash
./gradlew build
```

生成的 jar 文件位于 `build/libs/`。

运行会启动 Minecraft 的客户端游戏测试，检查单人游戏中的起飞、游戏模式切换、摔落伤害和游戏规则，本地专用服务器上的多人模式和因飞行被踢出的情况，以及快捷键绑定、配置模式和设置界面、恢复默认规则和配置文件的保存情况：

```bash
./gradlew runClientGameTest
```

在开发客户端中同时加载 OneConfig 及其依赖（Fabric Language Kotlin 和 PolyCompose），再次运行测试，以检查 OneConfig 模式。这些依赖的 Modrinth 版本 ID 在 `gradle.properties` 中与 `oneconfig_version` 一起配置：

```bash
./gradlew runClientGameTest -PoneConfigRuntime=true
```

如果 OneConfig 尚未提供适用于 `gradle.properties` 中指定 Minecraft 版本的构建，这些版本 ID 将为空，因此该测试会显示相应提示并停止运行，CI 也会跳过此测试。

游戏测试需要图形显示环境。在无图形界面的 Linux 机器上，需要通过 Xvfb 运行测试。由于 Xvfb 不提供支持 sRGB 的 OpenGL 图形配置，因此需要安装 Mesa 的 Vulkan 驱动（Ubuntu 上的软件包为 `mesa-vulkan-drivers`），以使用 CPU 进行渲染。测试运行时会允许游戏的 Vulkan 后端使用这类通常会被跳过的 CPU 设备：

```bash
xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew runClientGameTest
```

测试生成的截图保存在 `build/run/clientGameTest/screenshots/`。

多人游戏测试会启动本地专用服务器，因此 `build.gradle` 中的测试配置会为该测试服务器接受 [Minecraft EULA](https://aka.ms/MinecraftEULA)。

## 许可证

[MIT](LICENSE)
