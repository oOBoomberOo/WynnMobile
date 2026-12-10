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

Amethyst only opens the socket when a jar in `mods` has "touchcontroller" in its name, or "Force enable TouchController" is on. Zalith Launcher 2 speaks the same protocol (it uses TouchController's `proxy-client-android` 0.0.5), but only opens the socket when an enabled mod's Fabric ID is `touchcontroller`, read from the outer `fabric.mod.json` only (`GameLaunchFlow.checkMods`). So the all-versions jar's outer mod ID is `touchcontroller`; the per-version jars keep `wynnmobile` and work only in Amethyst. Both launchers decide at game start. The mod retries every 10 seconds.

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
| `MouseHandlerMixin` | Keeps the cursor free, blocks emulated in-game clicks, runs the fallback, drives `TouchHud.frame()`. |
| `MinecraftInvoker` | Calls `startAttack` and `startUseItem`. |
| `KeyMappingAccessor` | Queues key taps (inventory, chat, F, F5). |
| `ContainerScreenInvoker` | Finds the touched slot, sends Drop clicks, reads tooltip lines and the menu position. |
| `ContainerTooltipMixin` | Swaps the menu tooltip for the inspect panel while an item is held or pinned. |
| `GuiGraphicsAccessor` | Sets the deferred tooltip so the inspect panel draws on top, scaled and in columns. |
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

- **Gyro aiming** (`gyro/GyroAim`, `src/main/native/wmgyro.c`). The helper uses the NDK sensor C API in `libandroid.so` (linked against a stub, resolved by Android at run time) and only copies raw gyroscope and accelerometer events to Java. Java keeps a smoothed "up" vector from the accelerometer. Yaw is the gyro rate about "up"; pitch is the rate about the screen's right axis (up x screen normal). This makes it work in both landscape directions without asking Android for the display rotation. A dead zone hides drift (see 0.2.5 below). The maths is checked by `tools/testing/GyroAimTest.java`.
- **Aim outline** (`target/AimOutline`, `GlowMixin`, `EntityColorMixin`). Each tick a ray from the eyes along the look direction is cut at the first block, then the first living, visible, non-player entity on it is outlined in red with the vanilla glow effect.
- **Scroll arrows.** All in-game scrolling from the launcher is blocked (it came from two-finger touches and changed the slot). The < and > buttons send one real scroll notch through `MouseHandler.onScroll`, so anything that relies on scrolling, like Wynncraft's class selection, still works.
- **Next button.** Holds sneak for 3 ticks to advance dialogue without toggling sneak.

## Added in 0.2.5

- **Gyro filtering** (`gyro/GyroAim`). The helper now prefers Android's fused gravity sensor for "up" (steady during jerks), falling back to a heavily smoothed accelerometer. The gyro's zero point (bias) is learned from still windows (0.8 s with readings within 0.035 rad/s; a learned bias only moves 0.04 rad/s per window, so a slow pan is not mistaken for drift). After bias removal: a soft dead zone from 0.03 to 0.09 rad/s, smoothing below 0.35 rad/s, a 4 rad/s cap on jerks and at most 30 degrees per frame.
- **Attack as an aim pad** (`control/TouchHud`). The Attack touch area is 1.8x its drawn radius. Release without moving past the jitter margin (max(6, 0.35 unit) GUI px) attacks once; holding still for 250 ms starts repeat attacks; moving past the margin turns the camera and the release does not attack.
- **Dialogue detection** (`wynn/Dialogue`, `GuiMixin`). Wynncraft draws NPC dialogue in the action bar with fonts under `hud/dialogue/` (the same signal Wynntils' DialogueModel uses). The Next button shows while such a message was seen in the last 3 s.
- **Per-button opacity** (`Placement.opacity`, layout editor Solider/Clearer).
- **Rule caps.** Action camera distance is clamped to 2..4 blocks (vanilla third-person is 4), with no extra distance on mounts. Aim outline range is clamped to 32 and uses the crosshair's block shapes. The target marker is a compile-time constant set to off.

## Added in 0.3.0

- **Settings app** (`gui/SettingsScreen`, `Rows`, `Theme`, `CameraPicker`, `ButtonPreview`). Fully custom drawn, no vanilla widgets: header with multi-touch status and Done, tab sidebar, scrolling card list. Row types: Header, Text, Toggle (whole card is the hit area), Choice (segmented chips), Slider (drag the track or step with - / +), Action (button only, so a scroll drag cannot trigger it). A press that moves more than 5 px becomes a scroll and does not click.
- **Camera picker.** Two cards with animated previews (three 2.2 s phases each: move, look/aim, attack/tap) drawn from fills and the HUD shape textures, clipped by nested scissors.

## Changed in 0.3.2

- **Gyro uses the game rotation vector** (Android sensor type 15, fused and drift-corrected; Amethyst's GyroControl uses it too). Each step takes the orientation change in the phone's frame, d = conj(q_prev) * q_cur, as a rotation vector, and splits it into yaw (about world up, read from q) and pitch (about the screen's right axis). Steps are averaged in pairs and collected until they pass 0.04 degrees, so jitter never moves the view but slow aim is kept (the old 0.03 rad/s dead zone threw slow aim away). Steps over 25 degrees are dropped as glitches. The raw gyroscope path with bias learning stays as a fallback.

## Changed in 0.3.3

- **Gyro fix.** The rotation vector's w is sent as its sign (event kind 4 for w >= 0, 5 for w < 0). 0.3.2 rebuilt w as always positive, which is a different orientation whenever the real w is negative (that depends on the compass heading), so turns were mirrored, crawled, then jumped. `GyroAimTest` now checks a full turn at eight headings; the 0.3.2 behaviour fails it.
- **Tap turn eases in.** A tap in Action camera sets a target; `ActionCamera.frame()` closes 1 - e^(-14 dt) of the remaining angle each frame (minimum 120 degrees per second), so a turn takes about 0.2 s. Aiming with Attack cancels it. Since 0.3.4 (user's choice) each tap picks a random speed factor 0.8 to 1.25 and each frame varies it by up to 10%; the end point is always exactly the tapped spot.

## Changed in 0.3.5

- **Gyro uses phone axes, like Amethyst.** Yaw is the turn about the phone's own up/down axis and pitch the tilt about its own left/right axis, however far back the phone is tilted (world "up" only decides which landscape side is up). The world-up projection used before made tilts feel like they went the wrong way when the phone was held tilted back.
- **Default speed 2.5x** (new config key `gyroSpeed`). Amethyst feeds the gyro into the mouse at 1000 px per radian, and vanilla's default mouse sensitivity turns 0.15 degrees per pixel, so its gyro turns the camera about 2.6 degrees per degree. 1.0x felt dead in comparison.

## Changed in 0.3.6

- **Gyro is a line-by-line port of Amethyst's GyroControl**: game rotation vector -> `getRotationMatrixFromVector` -> `getAngleChange` against the previous matrix -> 2-sample average -> collected until 1.13 px on one axis (1.3 px on both) at 1000 px per radian -> Amethyst's landscape factors -> 0.15 degrees per pixel. `gyroSpeed` 2.6 equals Amethyst's default. No dead zone, no step dropping, no per-frame cap.
- **Sensor rate is set within the sensor's limits** (`ASensor_getMinDelay`, with slower fallbacks). An invalid request left the queue at Android's slow default, which made the gyro laggy and narrow and big steps ambiguous. The measured rate is logged and shown under Aim & Gyro.

## Changed in 0.3.7

- Gyro speed is now `gyroScale`, relative to Amethyst (1.0 = identical) and multiplied by vanilla's mouse factor ((0.6 s + 0.2)^3 x 8) for the player's Mouse Sensitivity, because Amethyst's gyro moves the mouse. The old `gyroSpeed` key is ignored, so everyone starts at 100%.
- Sensor registered like Java's `registerListener`: `ASensorEventQueue_registerSensor` (weak symbol, API 26+) at 16 ms with no batching, falling back to enable + setEventRate.

## Added in 0.3.8

- **Record gyro test** (removed in 0.5.4 with the Calibrate gyro button and the settings rate readout: debugging aids no longer needed once the gyro was fixed).
- **0.3.9: the sensor queue is drained every frame.** `ASensorEventQueue_getEvents` returns one event per call on real phones (one packet off the sensor socket). The helper stopped after a short read, so it took one reading per frame: at 30 fps half the 60/s readings piled up, the camera lagged seconds behind and Android dropped readings (a 5.8 s hole in a user recording). It now calls until the queue is empty, sends all four rotation vector values (w no longer rebuilt), skips readings more than 200 ms old (age = clock offset minus the smallest offset seen, so the boot-time sensor clock needs no conversion) and restarts the matrix after a gap. The desktop fake libandroid returns one event per call like a phone; `tools/testing/DrainTest.java` checks lag stays under one frame.
- **0.4.0: gyro in Action camera** (`ActionCamera.gyroTurn`). The same readings turn the character (yaw and pitch) instead of the camera, which keeps its fixed angle. A gyro turn cancels a tap turn, adjusts the attack-pad aim direction while dragging, and is held for 0.7 s while running, like a tap.

## Inventory touch (0.5.1)
- Amethyst sends every touch as a left click, so `InventoryTouch` holds back every left click in an `AbstractContainerScreen` (widgets get theirs first) and decides the gesture, then sends only the clicks it stands for. Scheme chosen by the user:
  - Tap item: select (no click). The tooltip of the selected item is the only one drawn, beside the menu on the side away from it; tall tooltips flow into up to 3 columns before scaling (min 40%).
  - Tap on the tooltip: SWAP with button 40 on the slot, exactly what pressing F does; Wynncraft uses it to page stats / lore / powders.
  - Selected, then tap: waits 280 ms for a second tap. Second tap anywhere = Shift right-click on the selected item. Otherwise: empty slot or same item = move (pick, place, put back leftovers); different item = select it instead; same item, empty space or outside = close.
  - Double tap an item (second tap within 280 ms of selecting it) = Shift-click.
  - Hold (`inventoryHoldMs`, 0.35 s) = pick up. Holding an item: tap item = right-click onto it, tap empty = place, hold empty = place one, tap outside = drop (vanilla click outside).
  - Drag = pick up and place where the finger lifts; on another item it swaps (the displaced item goes back to the first slot); outside the menu it drops. Dragging a held stack spreads it (vanilla drag).
- The old Shift/Drop buttons are gone; a small X closes the menu and one faint line at the bottom names what the next gestures do.

0.5.5: a press that is not on a slot, with nothing held, also goes to the screen (press and release), so creative tabs, the creative scrollbar and other non-widget parts work. Our gestures still see it (it closes the tooltip and counts for "double tap anywhere"). With an item held it stays ours, so a tap outside the menu drops the item once.

## Wynntils screens (0.6.0)
- No compile dependency: Wynntils screens are recognised by class name (subclasses of `com.wynntils.core.consumers.screens.WynntilsScreen`; its container screens keep the inventory gestures). Map view fields, overlays and screen factories are reached by reflection, each with a fallback if Wynntils renames them.
- `MouseHandlerMixin` hands the launcher's left button to `WynntilsTouch` while such a screen is open, so the screen never sees raw presses; `WynntilsTouch` decides the gesture per frame and sends the screen only the mouse calls it stands for (`ScreenInput`).
- Modes per screen: SCROLL (vertical drag = one wheel step per 10 GUI px, Wynntils' own step, plus fling; sideways drag = real press + drag for sliders), PAGED (`WynntilsListScreen` books: one swipe = one page), STEPPED (content book: one block of 18 per 44 px), MAP (`AbstractMapScreen`: pan/zoom by writing `mapCenterX/Z` and `setZoomLevel`, pinch from the launcher's multi-touch channel anchored on the fingers, double tap zooms x2), FREE (overlay editor, colour picker, wheels: real press + drag).
- Hold (`inventoryHoldMs`) opens `ActionSheet`. Entries come from the tooltip drawn that frame (`ClientTextTooltipMixin` captures lines; `ClickHints` reads "Shift + middle click to ...", Wynncraft keybind glyphs U+F000-F004 included), else Right / Middle / Shift / Shift right. Main, guild and waypoint maps have fixed entries for their mouse+modifier combinations. Hover tooltips are hidden while the menu is open (`TooltipSuppressMixin`). Modifiers are sent in the event and, for code that polls the keyboard, by `InputConstantsMixin` (`VirtualKeys`) during that one call.
- In game, `TouchHud.tapHandlers` gets first refusal on short world taps; `WynntilsHud` opens the map, guild map, party manager or content book when the tap lands on that enabled, rendered overlay.

## Tap to perform (0.6.1)
Context-aware tap targets replace dedicated buttons. Approved from a mockup; the key mappings come from the user (Dec 10).
- **Shared hook** `TouchHud.tapHandlers` (dialogue first, then Wynntils HUD): a still tap on the world (look area or joystick side, `Pointer.isTap`) is offered to each handler in order before tap-to-face. Drags never reach them, and HUD buttons win because they claim the finger on touch-down.
- **Dialogue** (`wynn/Dialogue`, `DialogueLayout`, `DialogueTap`). `Dialogue` keeps the action bar component and flags: `hud/dialogue/text/control` = Wynncraft's Shift prompt, a font path containing `/choice` = options (Wynntils' DialogueSegmentMatcher). `DialogueLayout` lays the component out exactly as `Gui.renderOverlayMessage` does (x = guiWidth/2 - width/2, y = guiHeight - 68 - 4) with `Font.prepareText` (1.21.6+) and reads each glyph's box and style: the union of dialogue glyphs is the box; choice glyphs are clustered (overlapping or within 6 px on the same line) and numbered top to bottom, then left to right. On 1.21.9-1.21.10 the glyph record is package-private, so its Style is read through its record component by type. 1.21.4-1.21.5 have no glyph API, so the component is drawn into a recording `VertexConsumer` with each style's colour replaced by a code (other / dialogue / choice) and the glyph quads give the boxes (0.6.2). Tap the box = `sneakPulseTicks = 3` (one Shift). Tap choice n = one press of hotbar key n (`Actions.tapKey(keyHotbarSlots[n-1])`), as on PC. The found choice count is logged once per change to help with layouts we have not seen. The Next button and its setting are gone.
- **Pouch quick actions** (`gui/QuickActions`, `InventoryTouch`). `QuickActions` is a reusable row of labelled pills anchored above a rect (below if no room) with a tail; tap() on touch-down runs one. Selecting a pouch (name "Emerald Pouch..." or "<word> Pouch", as Wynntils' annotators; the name is cleaned first: Wynncraft padding, private-use/marker code points dropped, ’ mapped to '. A name containing "pouch" that still fails is logged once as "Unrecognised pouch name") adds bubbles: ingredient pouch Open = left click, Sell all = Shift right-click then, 250 ms later and only if the same menu is still open, left click; emerald pouch Open = right click.
- **Two-finger scroll** (`control/TwoFingerScroll`). Fed raw touches; candidate only when the first two fingers land within 150 ms, start < 3.2 layout units (~2.5 cm) apart, and neither is on a button/hotbar (in menus: on a widget). It becomes a scroll once both move > 0.3 units the same way (cosine > 0.8), mostly vertically, with spacing change < 0.9 units; a third finger or a pinch kills it. One wheel notch per 0.9 units of travel via `Actions.scroll` (fingers down = wheel up, like a trackpad). In menus the touches come from `TouchHud.screenTouchListeners` (proxy events while a screen is open; Wynntils' own screens are excluded, they have their own drag and pinch) and a recognised scroll cancels `InventoryTouch`'s pending gesture. In the world it only runs on Wynncraft's character creation, the one place that uses the wheel; in-game scroll is otherwise still blocked.
- **Character screens** (`wynn/CharacterScreen`). Detected from the action bar text Wynntils matches: "Left-Click to play" + "Right-Click to switch" (selection), "Left-Click to select" + "Scroll up/down to browse" (creation, "Right-Click to return" optional). While active, every HUD control except Esc and settings hides, the joystick and gyro are off, and screen-only controls (not in the layout editor, `Control.editable = false`) appear: selection Play (vanilla left click) and All characters (vanilla right click); creation < and > (one scroll notch), Choose (left click), Back (right click), and a sideways swipe = one notch. Scrolling only browses classes in creation, not selection (user). The old always-visible < > scroll buttons are gone.
