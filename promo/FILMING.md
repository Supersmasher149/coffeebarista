# Filming set

Minecraft functions that set up each promo clip in one command, so a shot can be recorded and retaken as often as needed. They live in `src/main/resources/data/coffeebarista/function/film/` and load only in dev runs (`runClient`, `runServer`, `runGameTestServer`); `build.gradle` leaves them out of the jar, so players never get them.

## Getting started

1. Launch the game from the repo: `./gradlew runClient` (on Windows, `.\gradlew runClient` in PowerShell or `./gradlew runClient` in Git Bash).
2. Create a world: **Creative**, **Superflat**, **Allow Commands: On**.
3. Run `/function coffeebarista:film/setup` once. It sets the time to noon, clears the sky, stops the daylight and weather cycles (`advance_time` and `advance_weather`) and mob spawning (`spawn_mobs`), puts you in creative mode and lists the scenes in chat.
4. Stand on open, flat ground and run a scene, such as `/function coffeebarista:film/roast`.

Each scene:

- builds in front of you, to the south, and moves you to its camera spot, looking at the subject;
- **clears its area first**: 19 blocks wide, from 4 blocks behind you to 16 in front, 10 high and 3 deep, put back as superflat grass, with dropped items removed. Don't run one next to anything you want to keep;
- clears the last scene first too, wherever it was built (it keeps that spot in the `coffeebarista:film` command storage), so for a retake just run the same function again;
- **replaces your inventory** with exactly what the shot needs.

`/function coffeebarista:film/reset` clears the sky and removes the last scene. Functions run with less permission than `/tick` needs, so the tick rate is always typed by hand: `/tick rate 200` to speed things up, `/tick rate 20` to set it back.

## Shot list

The clips from `PLAN.md`, in the order to record them:

| Clip | Function | What you get | On camera |
| --- | --- | --- | --- |
| 1. Roasting pan on magma (the money shot) | `film/roast` | A roasting pan on magma in a brick hearth, against a white wall. 16 Green Coffee (Arabica, fine, 11% moisture, quality 72). | Use the Green Coffee on the pan. The beans go from green to brown to dark, smoking and popping at first crack. Take them off with an empty hand. |
| 2. Drying rack in the rain | `film/rain` | Two drying racks: one under a spruce slab roof, one in the open. Rain is on. 128 fine Arabica cherries. | Load 64 cherries on each rack (16 a lot). Then `/tick rate 200`: the roofed rack stays fine, the open one soaks and goes mouldy in about two minutes. `/tick rate 20` afterwards. |
| 3. Loupe on a plant | `film/loupe` | A ripe, healthy Arabica shrub (good stock, well pollinated) on podzol, next to a small pond. A Coffee Loupe and a balanced Brewed Coffee. | Use the Coffee Loupe on the shrub for the readout. Hover over the Brewed Coffee and hold Shift for its details. |
| 4. Robusta alone vs. with a partner | `film/robusta` | Three juvenile Robusta on podzol by a water channel: one alone on the left, a pair on the right, 10 blocks apart (pollen carries 5). A Coffee Loupe and 32 Bone Meal. | Grow them with `/tick rate 200` (about 2 minutes to fruit), or the same Bone Meal on each. Pick them: the lone shrub gives far fewer cherries. |
| Launch clip: seed to cup | `film/cafe` | Drying rack, roasting pan (on magma), hand grinder and glass carafe brewer in a row on a spruce floor, and a chest with one pass: 16 cherries, 8 dried cherries, 16 Green Coffee, 16 Roasted Coffee, 4 Ground Coffee, 1 Paper (the filter), 4 Water Bottles and 4 Coffee Cups. | Cherries on the rack, hull the dried cherries in your crafting grid, roast, grind, put the Paper in the carafe first, then brew four doses with four Water Bottles and fill the four cups. |

## Recording tips

- **F1** hides the hand and HUD for clean footage; press it again to get them back.
- **F2** takes a screenshot, saved in `run/screenshots`.
- **Smooth camera:** bind *Toggle Cinematic Camera* under Options, Controls, Key Binds, Miscellaneous (it has no key by default). It smooths mouse movement for slow pans.
- **Field of view:** a lower FOV (Options, around 50 to 60) flattens the shot and looks less like gameplay.
- **Time:** `/tick rate 200` makes drying, growing and roasting ten times faster; `/tick rate 20` is normal. `/tick freeze` stops the world for a still, and `/tick unfreeze` starts it again.
- Superflat spawns slimes; `film/setup` turns mob spawning off for that reason.

## Dev command

`/coffeebarista dev ...` skips the waiting while playtesting or filming. It is in the gametest source set, so only `runClient` and `runServer` have it (never the released jar), and it needs permission level 2 (cheats on in singleplayer). Every subcommand completes with Tab and replies with one line saying what it did. The ones that act on a block use the one you are looking at (within 8 blocks).

| Command | What it does |
| --- | --- |
| `dev plant <stage> [condition]` | Sets the coffee plant to a stage (`seed`, `seedling`, `juvenile`, `mature`, `flowering`, `green`, `ripe`, `overripe`) and condition (`healthy` by default, `wilting`, `diseased`). A plant set to `green` or later has flowers that set, so it has cherries to pick. |
| `dev plant genetics <vigor> <yield> <quality> <drought> <temperature> <disease>` | Sets the plant's six traits, each 1 to 10. Species and generation stay. |
| `dev give <item> [count] [options]` | Gives yourself any mod item. Coffee items take options: `quality=` and `moisture=` (0 to 100), `grade=` (`defective`, `standard`, `fine`, `specialty`), `species=` (`arabica`, `robusta`), `roast=` (`light`, `medium`, `dark`, or a defect: `underdeveloped`, `baked`, `scorched`, `burnt`), `grind=` (`coarse`, `medium`, `fine`). Cherries take only `grade=`. A later stage includes the earlier ones: ground coffee is roasted (medium unless told) and brewed coffee is a measured cup. Examples: `dev give green_coffee 16 quality=85 moisture=11 grade=fine species=arabica`, `dev give roasted_coffee 16 roast=medium quality=70`, `dev give ground_coffee 4 grind=medium`. |
| `dev station finish [light\|medium\|dark]` | Completes what the station is doing: every lot on a drying rack dries to the ideal window, a roasting pan roasts to the given roast (medium by default) at the heat under it, or 0.8 if there is none, and a carafe brewer that is brewing draws down. |
| `dev environment` | Prints what the game sees at a plant (temperature, altitude, water, rain, soil, light, shade, pollen donors) or a drying rack (temperature, humidity, sun, rain, shelter). |

## Checking the functions

The gametest `film_functions_build_their_scenes` (in `FilmGameTests`) runs every function as a player in `./gradlew runGameTestServer` and checks each loads (also at singleplayer's permission level, where `/tick` isn't allowed), reports no errors (including from the functions it calls) and builds what its shot needs. A function with a line that doesn't parse is dropped whole, and the log says which line: look for `Failed to load function` in the log after changing one.
