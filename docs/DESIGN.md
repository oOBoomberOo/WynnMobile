# WynnMobile design

How WynnMobile works inside, for people who want to read or change the code.

## Goals

- Make Wynncraft comfortable to play with thumbs on an Android phone.
- Feel like a mobile MMORPG: joystick on the left, combat on the right.
- Stay inside the Wynncraft rules. No automation, no auto-aim, no extra vision.
- Client-side only. Nothing else needed besides Fabric API.

## Input pipeline

```
Amethyst Launcher (touch screen)
   |  abstract Unix socket (env TOUCH_CONTROLLER_PROXY_SOCKET)
   v
libwmsock.so (JNI helper) -> ProxyClient (reader thread, queues TouchEvents)
   |  polled once per frame
   v
TouchHud (one Pointer per finger)
   +--> Joystick  --> KeyboardInputMixin --> movement
   +--> Look area --> player.turn() or ActionCamera.orbit()
   +--> Buttons   --> Actions / SpellCaster --> Minecraft
   +--> Hotbar    --> selected slot
```

**The socket.** Amethyst gives the game only one emulated mouse pointer. Real multi-touch comes from its built-in TouchController proxy. A frame is one length byte, a big-endian int32 type, then fields:

| Type | Message |
| --- | --- |
| 1 | AddPointer {id, x, y} (x and y from 0 to 1) |
| 2 | RemovePointer {id} |
| 3 | ClearPointer |
| 4 | Vibrate (sent by us when a spell starts) |
| 5 | Capability |
| 8 | KeyboardShow (chat, signs, anvils) |
| 10 | Initialize (sent by us on connect) |

The JDK cannot open abstract-namespace sockets. So the mod ships a tiny JNI helper (`src/main/native/wmsock.c`). It uses raw syscalls and no libc, so it loads on Android without the NDK. It is built with clang for aarch64, armv7 and x86_64.

Amethyst only opens the socket when a jar in `mods` has "touchcontroller" in its name, or "Force enable TouchController" is on. The mod retries every 10 seconds.

**Pointer ownership.** A new finger goes to the first match: hotbar, a visible button (topmost first), the joystick zone (left 42%), or the look area. It keeps that owner until it lifts. So one thumb can walk while the other aims.

## Control layout

- **Left:** a floating joystick that centres where the thumb lands. Past 90% of its radius you sprint.
- **Bottom right:** a large Attack button. Spells 1 to 4 and Jump sit on an arc around it. The F button sits above them.
- **Contextual Use button:** only shown when the crosshair is on an entity, or a block with a block entity or menu.
- **Bottom left:** Sneak toggle.
- **Top left bar:** Esc, Inv, Chat, Cam, F5, settings.

Positions are saved as screen fractions plus a size. The layout editor can move, resize and hide every control.

## Combat and the rules

Wynncraft rule 2 allows one 3-click spell per press and hold-to-repeat melee. It forbids looping or cycling spells.

- `SpellCaster` turns one press into one combo (R-L-R, R-R-R, R-L-L, R-R-L), about 100 ms per click. Archers get the inverted combo.
- A press during a cast is buffered. Only one is kept. Nothing repeats by itself.
- A left click is an arm swing. A right click is a use-item packet. That is what Wynncraft reads.
- Attack repeats every N ticks while held (default 4). Archers attack with right click.
- `ClassDetector` treats bows, crossbows and lore with "Class Req: Archer/Hunter" as archer weapons. Settings can override it.

Rule 1 forbids client advantages. So there is no auto-aim. Enemy targeting code exists in `Targeting` but is off (`targetMarker = false`), by the player's choice.

## Action camera

A fixed-angle camera in the style of Minecraft Dungeons.

- It sits behind and above the player at 2 to 6 blocks (default 5). It uses vanilla's third-person wall check, so it never sees through walls.
- The joystick moves relative to the camera. The character turns toward travel, at most 60 degrees per tick.
- Drag from Attack to aim (twin-stick). Tap the world or an enemy to face it. Drag the empty right side to orbit.

**Cutscene yielding.** The camera steps aside when:

- the camera entity is not the player,
- the player is a spectator or sleeping,
- the player rides a non-mount, like an invisible armor stand,
- the server forces position or rotation 3 or more times within 1 second.

It returns by itself afterwards. On a real mount it stays on and pulls back 1.5 blocks.

## Single-touch fallback

Without the socket, `MouseHandlerMixin` turns the emulated mouse into one pointer. Everything works, one finger at a time. On Android a warning asks the player to enable "Force enable TouchController". On a PC the same path lets the mouse act as one finger for testing.

## Mixins

| Mixin | What it does |
| --- | --- |
| `CameraMixin` | Places the Action camera, using vanilla's wall check. |
| `ClientPacketListenerMixin` | Counts server-forced moves and rotations to detect cutscenes. |
| `KeyboardInputMixin` | Feeds joystick, jump, sneak and sprint into movement. |
| `MouseHandlerMixin` | Keeps the cursor free, blocks emulated in-game clicks, runs the fallback, adds sticky Shift in menus, drives `TouchHud.frame()`. |
| `MinecraftInvoker` | Calls `startAttack` and `startUseItem`. |
| `KeyMappingAccessor` | Queues key taps (inventory, chat, F, F5). |
| `ContainerScreenInvoker` | Finds the tapped slot for Drop mode. |
| `GameRendererInvoker` | Reads the FOV to turn screen taps into world directions. |

## MVP scope

Version 0.1 has the controls, combat buttons, Action camera, menu helpers, settings, layout editor and multi-touch socket. It was tested in a real desktop client against a fake launcher that speaks the Amethyst socket protocol (`tools/testing/fake_amethyst.py`). It still needs testing on a real phone and on Wynncraft.

## Next iterations

- Tuning on real phones: sizes, dead zones, sensitivity, click gaps.
- Class-specific spell names and icons.
- Gesture spell casting.
- Shortcuts for quests, the map and other Wynncraft menus.
- Per-class layouts.
- Better button art, and confirming the F key for abilities.

## Added in 0.2

- **Gyro aiming** (`gyro/GyroAim`, `src/main/native/wmgyro.c`). The helper uses the NDK sensor C API in `libandroid.so` (linked against a stub, resolved by Android at run time) and only copies raw gyroscope and accelerometer events to Java. Java keeps a smoothed "up" vector from the accelerometer. Yaw is the gyro rate about "up"; pitch is the rate about the screen's right axis (up x screen normal). This makes it work in both landscape directions without asking Android for the display rotation. A 0.015 rad/s dead zone hides drift. The maths is checked by `tools/testing/GyroAimTest.java`.
- **Aim outline** (`target/AimOutline`, `GlowMixin`, `EntityColorMixin`). Each tick a ray from the eyes along the look direction is cut at the first block, then the first living, visible, non-player entity on it is outlined in red with the vanilla glow effect.
- **Scroll arrows.** All in-game scrolling from the launcher is blocked (it came from two-finger touches and changed the slot). The < and > buttons send one real scroll notch through `MouseHandler.onScroll`, so anything that relies on scrolling, like Wynncraft's class selection, still works.
- **Next button.** Holds sneak for 3 ticks to advance dialogue without toggling sneak.
