# WynnMobile

Touch controls for playing Wynncraft on your Android phone.

WynnMobile is a small client-side mod for Minecraft Java Edition. It adds on-screen buttons in the style of mobile MMORPGs: a joystick, an Attack button, four spell buttons and more. It is made for [Wynncraft](https://wynncraft.com) played through **Amethyst Launcher** on Android.

- Version: 0.2.4
- Minecraft: 1.21.11
- Loader: Fabric Loader 0.16 or newer
- Needs: [Fabric API](https://modrinth.com/mod/fabric-api)
- Side: client only. The server does not need it.

> **Early version.** WynnMobile 0.1 was tested in a real Minecraft 1.21.11 client on a computer, with a fake launcher that speaks Amethyst's multi-touch protocol (see `tools/testing`). Multi-touch, the joystick, sprint, the camera, Action camera, cutscene hand-off, mounts, menus and the keyboard messages all worked there. It has not been tried on a real phone or on the Wynncraft server yet. Please report what works and what does not.

## Features

- **Floating joystick.** Put your thumb anywhere on the left part of the screen to walk. Push to the outer ring to sprint.
- **Drag to look.** Drag on the right side of the screen to turn the camera.
- **Big Attack button.** Tap to attack. Hold it still to keep attacking. Drag on it, or on the ring around it, to aim instead; a drag never attacks. Archers attack with right click, and the mod switches for you.
- **Four spell buttons.** Each press casts one spell by sending its 3-click combo for you. One press is one spell.
- **Action camera.** An optional fixed camera, like Minecraft Dungeons. Your character faces where you run.
- **Contextual Use button.** It appears when you look at an NPC, a mob or a block with a menu (like a chest), and whenever you hold something usable that isn't your weapon: teleport scrolls, potions, food, trinkets and so on.
- **Menu helpers.** Shift, Drop and Close buttons in inventories and chests.
- **Real multi-touch** through Amethyst's built-in TouchController channel. Walk, look and cast at the same time.
- **Layout editor.** Move, resize or hide any button.

## Install and setup (Amethyst Launcher)

> **Keep "touchcontroller" in the jar's file name.** Amethyst only opens its multi-touch channel when a mod file name contains "touchcontroller" (or when "Force enable TouchController" is on). Without it, only one finger works at a time and two fingers turn into scrolling. The mod shows a red "SINGLE-TOUCH MODE" banner when this happens, and the settings screen shows "Multi-touch: connected" when it works.

1. In Amethyst, create a profile with **Fabric Loader for Minecraft 1.21.11**.
2. Download **Fabric API** for 1.21.11 and the **wynnmobile-touchcontroller-0.2.4.jar** file. Put both into the profile's `mods` folder.
3. In Amethyst, open **Settings > Controls > TouchController Settings** and turn on **Force enable TouchController**. This gives the mod real multi-touch. Without it you can only use one finger at a time.
4. Make an empty control layout so the launcher's own buttons do not cover the game:
   1. Open the launcher's custom controls editor.
   2. Delete all the buttons.
   3. Save the layout.
   4. Select this empty layout for your profile.

   The launcher's drawer tab still lets you reach the launcher menu.
5. Optional: turn off the launcher's touch gestures, so they do not fight with the mod.
6. Start the game and join Wynncraft (`play.wynncraft.com`).

**Do not install the TouchController mod together with WynnMobile.** The launcher accepts only one touch client at a time.

If you see the yellow message "Single-touch mode" at the top of the screen, step 3 is not active. The controls still work, but only with one finger at a time.

## Controls

| Control | Where | What it does |
| --- | --- | --- |
| Joystick | Bottom-left area (40% wide, 60% high by default; "Joystick area" in settings) | Walk. It appears where your thumb lands. Push to the outer ring to sprint. A quick tap there counts as a tap on the world instead. |
| Look | Drag on the empty right side | Turn the camera. In Action camera it orbits the camera instead. |
| Attack (big button) | Bottom right | Tap: one attack (on release). Hold still: keeps attacking. Drag on it or the ring around it: turns the camera, no attack. Small wobbles still count as a tap. Shows "L" or "R" for the click it uses. |
| Spell 1 to 4 | Around the Attack button | Casts one spell per press. The small label shows the combo, for example R-L-R. |
| Jump | Next to the spells | Jump while held. |
| Sneak | Bottom left | Tap to start sneaking, tap again to stop. |
| Next (talk) | Right of the joystick | Shows only while an NPC is talking. A quick sneak tap that advances the dialogue by one line. It never leaves you sneaking. |
| Use | Appears when needed | Right click on what you look at: NPCs, chests, menus. |
| F | Above the spells | Presses the swap-hands key (F). Wynncraft uses it for some abilities. |
| < and > | Either side of the hotbar | One scroll-wheel notch each. Use these wherever the game wants scrolling, such as Wynncraft's class selection. |
| Gyro | Top left bar | Turn gyro aiming on or off (lit when on). |
| Hotbar | Bottom middle | Tap a slot to select it. Scrolling never changes the slot while touch controls are on, so two-finger play can't switch your weapon. |
| Esc | Top left bar | Pause menu. |
| Inv | Top left bar | Open your inventory. |
| Chat | Top left bar | Open chat. The Android keyboard opens for you. |
| Cam | Top left bar | Turn the Action camera on or off. |
| F5 | Top left bar | Change perspective. Hidden while the Action camera is on. |
| Gear | Top left bar | Open WynnMobile settings. |

**Gyro aiming.** Like on a controller, turning or tilting the phone turns the camera a little, for precise aim on top of thumb dragging. It works in either landscape direction. In settings you can choose "always" or "while aiming" (only while a finger is on Attack, a spell or the look area), set the speed (100% = exactly Amethyst's own gyro; like Amethyst's it follows the game's Mouse Sensitivity) and invert either axis. In Action camera it turns your character instead of the camera: turn the phone to face left or right, tilt it to aim up or down, while the camera keeps its angle. Like a tap, that facing is held for a moment when you start running. It reads the phone's gyroscope directly, so you do not need Amethyst's own gyro setting (leave that off). It uses Android's fused orientation sensor (the same one Amethyst's own gyro uses), which does not drift and keeps even slow, fine movements. On the rare phone without that sensor it falls back to the raw gyroscope, where **Calibrate gyro** in settings fixes any creep.

**Aim outline.** The mob that is exactly in your aim gets a red outline, out to 32 blocks. The check stops at blocks the same way the crosshair does, so it never shows anything behind a wall, and it never moves your aim. Turn it off in settings with "Outline mob in aim".

**Spell combos.** Most classes use these combos:

| Button | Combo |
| --- | --- |
| Spell 1 | R-L-R |
| Spell 2 | R-R-R |
| Spell 3 | R-L-L |
| Spell 4 | R-R-L |

Archers use the same combos with L and R swapped. The mod knows you are an archer when your weapon is a bow, or its lore says "Class Type: Archer/Hunter" (Wynncraft weapons are potions with custom models, so the lore is what counts). You can also set the class by hand in settings.

**In menus** (inventory, chests, shops), three buttons appear on the right:

- **Shift**: a sticky Shift key. While it is on, tapping an item moves the whole stack, like Shift-click.
- **Drop**: while it is on, tapping an item drops it.
- **Close**: closes the menu.

For chat, signs and anvils, the mod asks Amethyst to show the Android keyboard.

### Action camera

Tap **Cam** to switch on the Action camera. The camera stays behind and above you at a fixed angle.

- Your character turns to face the way you walk.
- Drag from the Attack button to aim in a direction, like a twin-stick game.
- Tap a spot or an enemy to face it.
- Drag on the empty right side to swing the camera around you.
- Walls block the camera the same way as normal third-person view. It never shows you anything you could not see anyway.
- During cutscenes the camera steps aside and lets the game take over. It comes back by itself afterwards.
- On a horse or other mount it stays on.
- It is never further away than normal third-person view (4 blocks).

## Settings

Tap the gear button in game to open the settings. Pages are on the left; every option says what it does.

- **Camera.** Pick **First person** or **Action camera**. Each card plays a short animation of how you move, look, aim and tap in that mode, with a list of the differences. Below: Action camera distance (2 to 4 blocks) and height angle, look speed, invert look.
- **Controls.** Joystick area, how far to push to sprint, Next button (only in dialogue, or always), vibration.
- **Combat.** Class (Auto, Archer, Other), hold Attack to keep attacking and how fast, aim speed when dragging on Attack, spell click gap.
- **Aim & Gyro.** Gyro aiming (Off, When aiming, Always), gyro speed, invert axes, Calibrate gyro, outline mob in aim.
- **Buttons.** A live preview, button size (50% to 200%) and opacity (10% to 100%), the layout editor and Reset layout. In the layout editor, select a button to make it bigger, smaller, solider, clearer (its own opacity) or hidden.
- **Fair play.** What the mod does and does not do under the Wynncraft rules.

Sliders can be dragged or nudged with - and +. Drag the list up and down to scroll.

With [Mod Menu](https://modrinth.com/mod/modmenu) installed (optional), the same settings open from **Mods > WynnMobile > configure** on the title screen.

**Hiding Amethyst's own buttons.** A mod cannot switch them off, but you can do it once per profile: in Amethyst's control editor make an empty layout (delete every button) and save it, then pick that layout under the Wynncraft profile's control setting.

Press **F8** to turn the touch controls on or off. This is handy on a PC, where the mouse acts as one finger for testing.

All settings are saved in `config/wynnmobile.json`. You can edit this file by hand. Some options only live there, such as `sprintThreshold` and `attackAimSensitivity`.

## Fair play and Wynncraft rules

**What turns your character, and nothing else does:** your thumb on the look area or the Attack button, the joystick (in Action camera you face where you run), the phone's gyro if you turn it on, and a tap on the screen (one smooth turn, about 0.2 s, toward the exact point under your finger, held for 0.7 s, with no snapping to nearby mobs). Nothing turns toward a mob by itself or follows one.

WynnMobile is built to follow the [Wynncraft Game & Forum Rules](https://forums.wynncraft.com/threads/game-forum-rules.111874/).

- **Rule 2 (macros).** A macro may send a single 3-click spell for one press. Holding a button to repeat melee attacks is allowed. Looping or cycling spells is not allowed. So in WynnMobile:
  - One spell button press sends exactly one spell.
  - Holding a spell button does nothing extra. Spells never loop.
  - If you press again while a spell is still being sent, at most one extra press is saved for right after.
  - Only the Attack button repeats while held.
- **Rule 1 (no unfair client advantage).** WynnMobile gives no advantage over a normal player:
  - There is no auto-aim. Your character only faces where you choose.
  - There is no enemy targeting. The code for it exists but is switched off on purpose.
  - The Action camera is blocked by walls like normal third-person view and is never further away than it (4 blocks). It never sees through walls.
  - The aim outline only marks the mob your crosshair is already on, stops at blocks like the crosshair, ignores invisible mobs and reaches 32 blocks. It is feedback, never aim help, and can be turned off.
  - Gyro aim is just another way to turn the camera, like a controller's gyro. It never turns toward anything by itself.
  - No setting can make spells loop, turn on targeting, or move the camera past vanilla limits. Hidden config values are clamped the same way.
- Sprinting by pushing the joystick far is like a toggle-sprint. The rules do not mention toggle sprint.

**Disclaimer.** WynnMobile is not made by, approved by, or connected to Wynncraft. You are responsible for how you play. If you are unsure whether something is allowed, ask the Wynncraft staff.

## Known limits in 0.1

- Not tested on a real phone or on the Wynncraft server yet. It was tested in a desktop client with a simulated Amethyst touch channel.
- Button art is simple shapes and text.
- The F button for Wynncraft abilities is not confirmed yet.
- Spell buttons show combos, not class-specific spell names.

## Build from source

You need:

- **JDK 25** to run Gradle (Loom 1.19 needs it). The mod itself targets Java 21.
- Optional: **clang** and **lld** to rebuild the native helper.
- Optional: **Python 3** with Pillow to rebuild the HUD textures.

Build the mod:

```sh
./gradlew build
```

The jar is written to `build/libs/wynnmobile-touchcontroller-0.2.4.jar`.

Rebuild the native touch socket helper (aarch64, armv7, x86_64). No Android NDK is needed:

```sh
src/main/native/build.sh
```

Rebuild the HUD textures:

```sh
python3 tools/make_textures.py
```

See [docs/DESIGN.md](docs/DESIGN.md) for how the mod works inside.

## License

MIT. See [LICENSE](LICENSE).
