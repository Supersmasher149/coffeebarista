# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

CoffeeBarista (`coffeebarista`) is a Minecraft 26.3 mod on NeoForge, built with the ModDevGradle plugin (`net.neoforged.moddev`). It is a playable coffee mod: plants, drying, roasting, grinding and brewing are implemented, and every block and item is obtainable in survival. The NeoForge MDK template scaffolding (`example_*` blocks, items, tab and config values) has been removed. `README.md` and `TEMPLATE_LICENSE.txt` still come from the template; the mod's own license is `mod_license` in `gradle.properties`.

Docs: https://docs.neoforged.net/

## Commands

`gradlew` is not currently executable, so run `chmod +x gradlew` once or use `sh gradlew`.

```sh
./gradlew build                  # compile and package the jar into build/libs (what CI runs)
./gradlew runClient              # launch the game with the mod
./gradlew runServer              # dedicated server (--nogui)
./gradlew runGameTestServer      # run all registered gametests, then exit
./gradlew runData                # data generation into src/generated/resources
./gradlew --refresh-dependencies # fix missing or stale libraries
./gradlew clean
```

The code targets Java 25 (Gradle toolchain, resolved through the foojay plugin; CI uses Temurin 25). The wrapper is Gradle 9.2.1. Gradle 9.2.1 cannot run on JDK 27, the local default (`Unsupported class file major version 71`). Set `JAVA_HOME` to a JDK 25 or older to launch it, e.g. `JAVA_HOME=~/.gradle/jdks/jdk-25.0.5.1+2` (also in `~/.local/jdks/`). Agents in task worktrees may find no `java` on `PATH` at all; use the same path.

`runServer` doesn't read stdin, so console commands typed into it are lost. To drive the server from its console, run it with a Gradle init script that sets `standardInput = System.in` on the `runServer` task. Set `pause-when-empty-seconds=-1` in `run/server.properties` so a server with no players keeps ticking.

Git has no `user.name`/`user.email` configured here. Commit with `git -c user.name=... -c user.email=...`, copying the values from `git log`, and don't change the git config.

There is no linter.

**Unit tests** (JUnit, `simulation/src/test/java`) cover the growth rules and run without Minecraft on the classpath:

```sh
./gradlew :simulation:test
./gradlew :simulation:test --tests 'com.wally.coffee.sim.plant.GrowthSimulatorTest.robustaNeedsAPartnerToFruitWell'
```

**Mod unit tests** (JUnit, `src/test/java`, ModDevGradle `unitTest`) run the mod's codecs with Minecraft on the classpath. `BatchCodecsTest` decodes checked-in saved batches and drying histories from `src/test/resources/fixtures/batch` (every shape since the first version), round-trips them through the Codec and StreamCodec, and checks malformed data is rejected:

```sh
./gradlew test
./gradlew test --tests 'com.wally.coffee.batch.BatchCodecsTest.batchSavedBeforeRoastingLoadsAsUnroasted'
```

A field added in a later version goes through `BatchCodecs.addedLater`, never a required field, and gets a new fixture in that test.

**Gametests** (`com.wally.coffee.gametest.CoffeeGameTests`) cover in-world behavior: `./gradlew runGameTestServer` runs them all headlessly; also read the log for data loading errors. To run one, use `/test run coffeebarista:<name>` inside `runClient` or `runServer`. A new test is added with a `test(...)` line in the static block. A station's save test goes through `reopen`, which saves the block entity the way the chunk does (compressed, with the block state), loads it back in place with its ticker, and checks nothing beyond the block state is synced to clients; the `*_carries_on_after_reopening` tests then carry on and compare with a twin that never reopened. A new station gets one too. `test(name, maxTicks, body)` gives one that waits on the world (such as hoppers) longer than the default 100 ticks. Hopper and performance tests live in `AutomationGameTests`, registered from the same block.

**Performance check.** The `many_plants_and_stations_tick_quickly` gametest times a coffee plant's random tick (and its environment and pollen searches) and a game tick of each busy station, logs a `Tick cost:` line and fails only past generous ceilings. Read that line in the `runGameTestServer` log after changing anything that ticks. Measured on the change that added it: plant random tick ~18 us, pollen search 1.4 us (29 us before it read chunk block entities instead of every position), rack ~0.05 us, pan ~1 us, brewer ~0.7 us a game tick, so 1000 shrubs and 300 busy stations cost about 0.4 ms of a 50 ms tick.

## Architecture

**Properties drive the metadata.** `gradle.properties` holds the Minecraft and NeoForge versions (which must agree) and the mod id, name, version, license and group. The `generateModMetadata` task expands them into `src/main/templates/META-INF/neoforge.mods.toml`. Edit that template, not the output under `build/`. A new `${...}` placeholder also needs an entry in `replaceProperties` in `build.gradle`. `mod_id` must match `CoffeeBarista.MODID`, and the assets namespace directory must match both.

**Two entry points in `com.wally.coffee`:**
- `CoffeeBarista` is the common `@Mod` class, loaded on both sides. Its constructor wires up the registries, config and listeners.
- `CoffeeBaristaClient` is `@Mod(dist = Dist.CLIENT)`. Client-only code (anything touching `net.minecraft.client`) belongs here or in other client-only classes, otherwise dedicated servers crash.

**Registration lives in `com.wally.coffee.registry`.** `ModBlocks`, `ModItems` and `ModCreativeTabs` each own a private `DeferredRegister`, expose entries as `public static final` fields, and have a `register(modEventBus)` method called from the `CoffeeBarista` constructor. Block items go in `ModItems`. The mod's own `CoffeeBarista` creative tab lists every mod item in progression order in `ModCreativeTabs`, so a new item goes there too. Additions to vanilla creative tabs need a `BuildCreativeModeTabContentsEvent` listener on the mod bus. `ModDataComponents`, `ModBlockEntities`, `ModRecipes` and `ModTriggers` (advancement criterion triggers) follow the same pattern. A new registry type gets its own class following the same pattern, and must be added to the constructor.

**Coffee plants** are split in three layers:
- `simulation/src/main/java/com/wally/coffee/sim/plant/` holds the rules (`GrowthSimulator`, `Genetics`, `PlantState`, `Environment`, stage durations in `GrowthStage`). The `:simulation` subproject uses only the JDK at runtime and is bundled into the mod JAR.
- `block/` connects them to the game. `CoffeePlantBlockEntity` owns the genetics and state, `EnvironmentSampler` reads the surroundings, and `CoffeePlantBlock` steps the simulation on random ticks (so unloaded plants pause) and handles interaction. After changing a `PlantState`, call `CoffeePlantBlock.update`, which saves it and mirrors `stage` and `condition` into the block state. The rest of the state is not synced to clients.
- `com.wally.coffee.plant.PlantCodecs` keeps the Minecraft save and item component codecs in the mod. Genetics travel as the `coffeebarista:genetics` data component: beans (the `BlockItem`s that plant the shrubs) -> block entity -> harvested cherries -> beans again through a `crafting_transmute` recipe, which copies components. Breaking a plant returns it through the loot table.

**Timing.** An ideal plant fruits first after 28 random ticks (about 32 minutes at `randomTickSpeed` 3, like wheat on good farmland) and again every 12 (about 14 minutes); a neglected one (no water, poor soil) takes three to four times as long (`MIN_RATE` and the health factor in `GrowthSimulator.step`), so bad spots show mainly in smaller, worse crops. `GrowthSimulatorTest` pins these. A plant saved with more progress than its stage now needs moves on one stage per random tick.

A `useItemOn` result of `TRY_WITH_EMPTY_HAND` picks ripe cherries, so items that should act on a plant themselves must return `PASS` there.

**Coffee batches** follow harvested coffee through processing. `CoffeeBatch` (in `:simulation`, package `com.wally.coffee.sim.batch`) holds species, source cherry grade, moisture and a 0-100 quality score that each step adjusts rather than replaces. In the mod it is the `coffeebarista:coffee_batch` item component (`BatchCodecs`, `ModDataComponents.BATCH`). Green coffee carries it; planting beans never do, and picked cherries don't either (the pulping `crafting_transmute` recipe would copy it onto planting beans). A processing step starts a batch from cherries with `CoffeeBatches.fromCherries`. Fields added for later stages (roast, grind, brew) must be optional in the codec so older batches keep loading. A batch made from another batch is derived with its `with` methods (`withMoisture`, `withQuality`, `adjustQuality`, `withRoast`, `withGrind`), never rebuilt through a constructor, so later fields can't be dropped. A new field goes into the record, its private `Builder` and `toBuilder`, and the `EVERYTHING` sample in `CoffeeBatchTest`, which checks that every `with` method keeps it.

The block textures and blockstate variants (every `stage` x `condition`) are generated placeholders.

**Drying** follows the same split. `sim/drying` holds the rules, and `DryingRackBlockEntity` steps up to four lots once a second from a block ticker (so unloaded racks pause), with conditions from `EnvironmentSampler.sampleDrying`. Cherries the rack actually changed come off as `dried_cherries` carrying `coffeebarista:coffee_batch` and `coffeebarista:drying_history`, which lets them go back on; untouched ones come off as they went on. Hulling is the custom `coffeebarista:hulling` recipe (`HullingRecipe`), which checks moisture and passes only the batch to green coffee. `CoffeeBatches.fromCherries` decides what counts as cherries. Fresh cherries reach the ideal window in about half a day (10 minutes) loaded at dawn in open plains sun, about 5 minutes in an open desert, and two to three days in a roofed jungle (`DryingSimulatorTest` pins the range). Spoilage per day (`SPOIL_RATE`) and the "noticeably dried" thresholds in `DryingBatches` are scaled with `DRY_RATE`, so a lot's spoilage on its way to dry and hopper top-up stay the same; change them together. Rain spoils only through the moisture it soaks in: a half-day shower costs fresh cherries a grade, a whole day of rain moulds them.

**Roasting** follows the same split. `sim/roast` holds the rules. `RoastingPanBlockEntity` roasts one charge of up to 16 green coffee, stepping every game tick from a block ticker (so unloaded pans pause) at the heat of the block below. That heat comes from the `coffeebarista:roasting_heat/{low,medium,high,searing}` block tags; a block with a `lit` property only counts while lit. The block state's `contents` shows the roast phase, which picks the bean colour, particles and sounds. Only an empty hand takes the beans off (`useItemOn` returns `PASS` for other items, so held right-click can't empty a loaded pan). Beans taken off after they start browning become `roasted_coffee`, and before that they come back as green coffee. `RoastBatches.toBatch` builds the batch, with the roast in its optional `roast` field. The roast starts from the batch's own quality score (`RoastBatches.input`), so drying carries through. The roasted coffee icon is chosen by the client-only `coffeebarista:roast_level` item model property (`RoastLevelProperty`).

**Grinding** follows the same split. `sim/grind` holds the rules: `HandGrinder` gives the crank turns a load needs and the `Grind` (size and consistency) it comes out with, both from the setting and the roast's development. Grinding leaves the quality score alone; consistency is for brewing to use. `HandGrinderBlockEntity` holds one load of up to 16 roasted coffee and counts turns, with no ticker. Roasted coffee loads it, an empty hand turns the crank (held use repeats), and sneaking with an empty hand takes the beans out or, when empty, moves the `grind` block state to the next size. Other items return `PASS`, so they never turn the crank. The last turn drops `ground_coffee` from the front, or into a hopper or other item handler below it; its batch gains the optional `grind` field. Its icon reuses `coffeebarista:roast_level`.

**Brewing** follows the same split. `sim/brew` holds the rules: `PourOver` turns a filter of ground coffee (15 g each, up to 4) and water (250 ml a pour, up to 4) into a drawdown time from the grind size and consistency, a number of 200 ml cups, and a `Brew` (dose, water, contact seconds) on the batch. `Extraction` (same package) is measured as the cup is made: yield (percent of the dose dissolved, ideally 18 to 22) follows contact time, measured against what's usual for a brew of that size (`PourOver.brewScale`, shared with the drawdown, so a full pot at the ordinary ratio extracts like one cup), grind size, consistency, roast and species, with an uneven grind splitting into over-extracting fines and under-extracting boulders; strength is yield over the ratio (ideally 1.15 to 1.45 TDS); `Flavour` is sour, balanced, bitter, weak or strong. `Extraction.extract` attaches it to the cup as the optional `extraction` batch field and adjusts the quality score for how far the cup missed the ideal (also for an uneven grind or a defective roast), so a cup of medium grind at one dose per pour on a medium roast is balanced. `PourOverBrewerBlock` and its block entity build on `StationBlock` / `StationBlockEntity`, like the rack and pan. The block entity steps the drawdown every tick (so unloaded brewers pause), at `PourOver.SECONDS_PER_TICK` model seconds a tick. Ground coffee goes in one dose a click until the first pour. A water bottle is one pour and a water bucket three. Empty `coffee_cup`s are filled as `brewed_coffee` carrying the batch, and the last cup discards the spent grounds. An empty hand takes dry grounds back out; once wet they are lost, also when the brewer breaks. The block state's `stage` (empty, grounds, brewing, ready) picks the multipart model.

**Drinking** follows the same split. `sim/drink` holds the rules: `Drinking.drink` turns a cup's batch into a `Drink`, a `Verdict` (bad, ordinary, great) and `Dose`s of `Feeling`s (energy, focus, queasy, jitters, sluggish), each with seconds and a level. A cup that tastes balanced or strong lifts (energy and focus, longer the higher the quality score, so any such cup helps); balanced fine coffee or better is great (stronger focus, and specialty's energy too); strong kicks harder but shorter. Sour, bitter or weak cups and defective roasts give one short, mild penalty and no lift. A cup without `extraction` counts as balanced, and one with no batch at all is `Drinking.plain()` (ordinary standard coffee). In the mod, `brewed_coffee` is a `BrewedCoffeeItem`: a drink (`Consumables.DEFAULT_DRINK`, one point of food, always drinkable) whose `usingConvertsTo` gives the empty `coffee_cup` back, and whose `finishUsingItem` maps each feeling to a vanilla effect (speed, haste, hunger, mining fatigue, slowness). Drinking adds no batch field.

**Advancements** are a tutorial, hand-written under `data/coffeebarista/advancement`: `root` (earned on joining, so the tab is there from the start) then one per stage in a chain, `wild_beans`, `planting`, `harvest`, `drying`, `hulling`, `roasting`, `grinding`, `brewing`, `drinking`. Each description says how to do that step, as the next one appears once its parent is earned; their text is under `advancements.coffeebarista.*` in `en_us.json` (a literal `%` is written `%%`). Steps vanilla can see use vanilla triggers (`inventory_changed`, `placed_block`, `recipe_crafted` for `coffeebarista:hulling`, `consume_item`). The stations use `coffeebarista:processed_coffee` (`ProcessedCoffeeTrigger`, registered in `ModTriggers`), fired for the player when a station hands over its product: dried cherries off the rack, beans off the pan, the grinder's last turn, a filled cup. Its optional `item` predicate tells a station's work from something taken back unchanged (green coffee off the pan, untouched cherries off the rack). A new station fires it the same way. Output a hopper pulls out awards nothing, as no player worked the station. The gametests `tutorial_advancements_load` and `stations_award_tutorial_advancements` check the chain, its text and each station's award.

**Tooltips.** `CoffeeBaristaClient.onItemTooltip` (client only) adds the lines and reads Shift; their text is built in common code. Beans and cherries show genetics and fruit grade (`CoffeeText`). Items carrying a batch get `CoffeeTooltip.lines(batch, driedCherries, detailed)`: a short form of what matters at that stage (moisture before roasting, roast, grind, a cup's taste) ending in "Hold Shift for details", and with Shift held the numbers behind it (brew, extraction yield and strength against their ideal ranges, a flavour note, origin, quality score). `CoffeeTooltipTest` (`./gradlew test`) checks both forms for every stage against `en_us.json`; gametests read the detailed form.

**Automation.** Every station's block entity extends `StationBlockEntity`, the hand grinder included (its contents property is the `loaded` boolean, and it has no ticker). `ModBlockEntities` registers `Capabilities.Item.BLOCK` for all four on every side, returning the station's `StationItemHandler`: index 0 takes items in, index 1 offers finished items out. The handler follows NeoForge's transfer transactions by counting only what a transaction put in and took out; the station loads and takes off for real when the root transaction commits, so an aborted one leaves no trace. A station supplies `accepts` (the kinds it ever takes), `loadable` (how many it takes now, by the player's rules and limits) and `load`, and optionally `peekFinished` / `takeFinished` (what an empty hand would take off as finished). Hoppers move one item at a time, so a load that hasn't started is topped up: the rack's newest lot takes more of the same cherries until 16 while it hasn't noticeably dried (`DryingState.mix`), and the pan's charge takes more of the same green coffee until 16 before browning (`RoastState.topUp`). A hopper only ever gets what a player's empty hand would take: dried lots off the rack, roasted coffee once browning; never fresh cherries, green or whole beans, or grounds in the brewer. Taking the first item takes the whole lot or charge off into the station's `output` stack (saved, spilled when broken, and handed to an empty hand first), so the rest share one batch and stack. The brewer takes ground coffee before the first pour, water bottles and buckets while there is room, and empty cups once ready; the empty bottles or buckets and filled cups wait in its output for a hopper below. The grinder's last turn puts the grounds into any item handler below it (a hopper, chest or pipe), and only what doesn't fit falls out of the drawer.

**Two event buses.** Lifecycle and registration events (setup, creative tab contents) go on the mod bus passed to the constructor. Gameplay events such as `ServerStartingEvent` go on `NeoForge.EVENT_BUS`.

**Config.** `Config` builds a single `ModConfigSpec`, registered in the `CoffeeBarista` constructor as `ModConfig.Type.LOCAL`. The client class exposes it through NeoForge's `ConfigurationScreen`. Each new option needs a `coffeebarista.configuration.<key>` entry in `en_us.json`. The existing `section.coffeebarista.common.toml` keys name a `common` file while the registered type is `LOCAL`; check the config screen titles if you touch this.

**Resources.** Hand-written assets go in `src/main/resources`. Datagen writes to `src/generated/resources`, which is also on the resource path; don't hand-edit it. No data providers are registered yet. An item needs `items/<id>.json`, `models/item/<id>.json`, `textures/item/<id>.png` and a lang entry (see `arabica_beans`). Recipes, loot tables and block tags (soil types: `supports_coffee`, `rich_coffee_soil`, `poor_coffee_soil`) are hand-written under `src/main/resources/data`.

## Design pillars
Pillar	Requirement
Simulation depth	Every production stage meaningfully affects the finished product.
Accessibility	Players can produce ordinary coffee without understanding the underlying mathematics.
Mastery	Exceptional coffee requires experimentation, knowledge and equipment.
Automation	Every major production stage can eventually be automated.
Player expression	Players can develop unique cultivars, roast profiles, blends and brands.
Minecraft compatibility	Mechanics should feel appropriate within a survival world.
Performance	Large farms and factories must remain viable on multiplayer servers.
