![WynnMobile](docs/media/banner.jpg)

# WynnMobile

Mobile MMORPG controls for playing Wynncraft on your Android phone.

WynnMobile is a client-side Fabric mod for Minecraft Java Edition. It is made for [Wynncraft](https://wynncraft.com) played through **Amethyst Launcher** on Android. You get a joystick, a big Attack button, four spell buttons, an optional action camera and menu buttons sized for your thumbs. You can use several fingers at once.

<p align="center">
  <img src="docs/media/action-camera-combat.gif" width="640" alt="Fighting with the action camera">
</p>

## What you get

### Move with a joystick
Put your thumb down on the left side of the screen to walk. Push to the outer ring to sprint.

<img src="docs/media/joystick-sprint.gif" width="640" alt="Walking and sprinting with the joystick">

### Attack and aim with one button
Tap Attack to hit and hold it to keep attacking. To aim, drag on the Attack button or the ring around it. A drag doesn't attack.

<img src="docs/media/feature-attack-pad.jpg" width="640" alt="The Attack button">

### Cast a spell with one tap
Each spell button casts one spell. The mod knows when you play an archer and uses the archer combos.

<img src="docs/media/archer-spells.gif" width="640" alt="Casting archer spells">

<img src="docs/media/big-hits.gif" width="640" alt="Spells hitting a group of mobs">

### Action camera
Turn on the action camera for a fixed view from above and behind, like a twin-stick game. You face where you walk. Tap a spot or a mob to turn toward it, and drag from Attack to aim. On a mount and during cutscenes, the game takes over the camera and then gives it back.

<img src="docs/media/feature-action-camera.jpg" width="640" alt="The action camera">

### Gyro aiming
Turn or tilt your phone to aim. In first person it turns the camera. In the action camera it turns your character.

### Tap to perform
Things on screen do their job when you tap them, and the mod sends the keys Wynncraft expects. One tap is always one action.
- **NPC dialogue:** tap the dialogue box to continue (one Shift press). When the NPC offers choices, tap one to pick it (it presses that choice's number key). A soft outline and a small "Tap to continue" label show when the box is tappable.
- **Pouches:** tap your ingredient pouch in a menu and **Open** and **Sell all** bubbles float above it. The emerald pouch gets **Open**.
- **Two-finger scroll:** put two fingers down together, side by side, and drag to scroll, like a trackpad. It only starts when both fingers land at the same moment, close together and away from buttons, so walking and aiming at the same time never scrolls. It never changes your hotbar slot.
- **Drag to scroll in every menu:** in Options, Mod Menu, mod config screens, world and server lists, drag a list up or down with one finger and it follows, with a little momentum after a flick. A drag that starts on a button scrolls without pressing it; sliders still slide when you drag sideways, and scroll bars still work.
- **Character screens:** on Wynncraft's character selection the combat buttons make way for **Play** and **All characters**. In character creation you get big **<** and **>** arrows (or swipe sideways), **Choose** and **Back**.

Each of these can be switched off under Settings > Controls > Tap to perform.

### Use items and menus
- A **Use** button appears when you look at an NPC, a mob or a chest, or when you hold a scroll, a potion, food or another usable item.
- Inventories, chests and shops use touch gestures:
  - **Tap** an item to select it and read its tooltip (shown beside the menu, in columns if it is long). Tap the tooltip to press **F** (Wynncraft's stats / lore / powders pages). Tap the item again or empty space to close it.
  - With an item selected, **tap an empty slot** to move it there.
  - **Double tap** an item to Shift-click it. With an item selected, **double tap anywhere** to Shift right-click it.
  - **Hold** an item to pick it up. While holding one, **tap another item** to right-click onto it (powders, pouches), tap an empty slot to place it, **hold** an empty slot to place one, or tap outside the menu to drop it.
  - **Drag** an item onto another slot to move or swap it; drag a held stack across slots to split it evenly.
- Chat, signs and anvils open the Android keyboard.

<img src="docs/media/feature-menu-helpers.jpg" width="640" alt="Inventory gestures">

### Wynntils
If you use [Wynntils](https://modrinth.com/mod/wynntils), its own screens work by touch too, with the same gestures. WynnMobile doesn't replace any Wynntils screen. It only turns your touches into the clicks and keys those screens expect.
- **Tap** does what a click does.
- **Hold** anything to get a menu of what else it can do, such as "View on map", "Open on the wiki" or "Reset for all", named from its tooltip. You never need a right click, a middle click or Shift.
- **Drag** to scroll lists, with momentum. In the content book, drag up or down to see the next rows. In the two-page books (lootruns, statistics), swipe to turn the page.
- On the **map**, drag to move, pinch or double tap to zoom, and tap a place to set the compass. Hold a spot for Set compass here, Create waypoint here, Center on me and more.
- Tap a search box to open the keyboard. The **✕** in the corner closes any Wynntils screen.
- In game, tap the Wynntils **minimap** to open the full map, the **party list** to open the party manager, the **quest tracker** to open the content book, or the territory overlays to open the guild map.

### Make it yours
You can move, resize, fade or hide any button. The settings show a preview of each camera mode and of your button layout.

<img src="docs/media/settings-camera.jpg" width="640" alt="Camera settings"> <img src="docs/media/settings-buttons.jpg" width="640" alt="Button settings">

## Install

You need:
- **Amethyst Launcher** or **Zalith Launcher 2** on Android
- **Fabric Loader** for any Minecraft version from 1.21.4 to 26.4 (Wynncraft recommends 1.21.11)
- **[Fabric API](https://modrinth.com/mod/fabric-api)** for the same Minecraft version

1. In your launcher, create a profile with Fabric Loader for your Minecraft version.
2. Put Fabric API and the WynnMobile jar into that profile's `mods` folder. `wynnmobile-touchcontroller-<version>.jar` works on every supported Minecraft version. If you want a smaller file, use the jar for your version instead, such as `wynnmobile-touchcontroller-<version>+mc1.21.11.jar`. Keep "touchcontroller" in the jar's file name, because Amethyst only turns on multi-touch for mods with that in the name. On **Zalith Launcher**, use the all-versions jar: Zalith only turns on multi-touch for a mod whose ID is `touchcontroller`, and only that jar has it.
3. Optional: hide Amethyst's own buttons. In Amethyst's control editor, delete every button, save the layout and pick it for this profile.
4. Start the game and join `play.wynncraft.com`.

Don't install the TouchController mod together with WynnMobile. The launcher accepts only one of them.

A red **single-touch mode** banner means multi-touch is off. In Amethyst, open **Settings > Controls > TouchController Settings** and turn on **Force enable TouchController**. In Zalith Launcher, swap the per-version jar for the all-versions jar and check that it is enabled in the version's mod list. Restart the game after either change.

## Controls

| Button | What it does |
| --- | --- |
| Joystick | Walk. Push to the outer ring to sprint. |
| Right side of the screen | Drag to look around. In the action camera, drag to swing the camera. |
| Attack | Tap to attack, hold to keep attacking, drag to aim. |
| 1 to 4 | Cast a spell. |
| Jump | Jump. |
| Sneak | Tap to sneak, tap again to stop. |
| Use | Use the item in your hand, or what you look at. |
| F | Swap hands key, for Wynncraft abilities. |
| Hotbar | Tap a slot to pick it. |
| Esc, Inv, Chat | Pause menu, inventory, chat. |
| Cam | Turn the action camera on or off. |
| F5 | Change perspective. |
| Gyro | Turn gyro aiming on or off. |
| Gear | Open WynnMobile settings. |

With [Mod Menu](https://modrinth.com/mod/modmenu), the settings also open from the mods list on the title screen.

## Wynncraft rules

WynnMobile follows the [Wynncraft Game & Forum Rules](https://forums.wynncraft.com/threads/game-forum-rules.111874/). Each press of a spell button casts one spell, and spells never repeat by themselves. There is no auto-aim, and your character only turns when you turn it. The action camera never goes further than normal third-person view and can't see through walls.

WynnMobile is not made by or connected to Wynncraft or Mojang.

## Build from source

You need JDK 25 to run Gradle.

```sh
./gradlew release
```

This builds every Minecraft version. The jar for all versions is written to `build/release/`, and one jar per version to `build/release/versions/`. To work on one version, switch to it with `./gradlew "Set active project to 26.4"` and run `./gradlew build`. Rebuild the native Android helpers with `src/main/native/build.sh` (needs clang and lld).

## License

MIT. See [LICENSE](LICENSE).
