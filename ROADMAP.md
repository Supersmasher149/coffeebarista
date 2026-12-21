# CoffeeBarista Roadmap

CoffeeBarista combines cozy farming and café building, deep specialty-coffee simulation, and optional industrial automation. Players should be able to make a decent cup with simple equipment. Better growing conditions, careful processing, and precise brewing should produce a noticeably better cup.

**First release:** Find wild coffee in survival, grow and harvest it, then dry, hull, roast, grind, brew, and drink a cup of black coffee. The current target is **Minecraft 26.3 on NeoForge**, as configured in [`gradle.properties`](gradle.properties). The milestones below are ordered by dependency.

## Starting point

The current version, **0.1.0-alpha**, has one manual method for every production stage, from a wild shrub to a cup you drink, all obtainable in survival. The [changelog](CHANGELOG.md) lists what it includes.

- **Farming:** Wild Arabica and Robusta generate in suitable warmer biomes and drop starter beans. Both are perennials whose growth responds to temperature, altitude, water, soil, light, and shade. Pollination, inherited traits, stress, disease, ripeness, and cherry grades are in place. Cherries can be pulped into plantable beans that keep their genetics, or dried for coffee.
- **Seed to cup:** The drying rack, hulling recipe, roasting pan, hand grinder, and carafe brewer make black coffee. Each batch carries its species, source cherry grade, moisture, and quality, and gains roast, grind, brew, and extraction attributes on the way. A well-made cup gives a temporary boost; a sour, bitter, weak, or badly roasted one gives a short penalty.
- **Guidance and automation:** An advancement tutorial, the illustrated Coffee Guide, recipe book unlocks, and tooltips explain each step. The coffee loupe inspects plants and stations. Hoppers can load and empty every station.
- **For contributors:** The [MVP checklist](MVP-CHECKLIST.md) records the completed tasks (`MVP-001`–`MVP-025`). The [growth rules](simulation/src/main/java/com/wally/coffee/sim/plant/GrowthSimulator.java), the [other simulation rules](simulation/src/main/java/com/wally/coffee/sim/), and the [in-world tests](src/gametest/java/com/wally/coffee/gametest/), with one class per stage, provide the baseline for further work.

## 1. Homestead — survival MVP

One manual method per production stage. Use the existing crops and make each step easy to discover through recipes, tooltips, and advancements.

### Establish the farm-to-processing handoff

- Add wild coffee generation in suitable warmer biomes and tune how long a new farm takes to yield its first crop. Teach planting, care, and ripe harvesting through advancements.
- Define persistent coffee batch data. Start with species, source cherry grade, and moisture; carry quality forward and add roast, grind, and brew attributes as the batch changes. Keep planting stock distinct from green coffee for roasting, and preserve existing plant saves and item components.
- Keep simulation rules testable without a running world. Use the current agriculture implementation as the baseline for the independent simulation work tracked in the MVP checklist.

**Done when:** A player can find coffee in a fresh survival world, establish a farm, harvest again from the same shrubs, and set aside part of the crop to replant.

### Build the manual seed-to-cup chain

| Step | MVP equipment or recipe | Player choice and result |
| --- | --- | --- |
| Process | Drying rack block and manual hulling recipe | Dry whole cherries using the natural method. Hulling properly dried cherries produces green coffee; moisture and source fruit grade affect the result. |
| Roast | Roasting pan block | Manage heat and time to get a light, medium, or dark roast. Stop too soon or leave it too long and the batch develops defects. |
| Grind | Hand grinder | Choose a basic grind size. The resulting grounds carry that setting into brewing. |
| Brew | Basic pour-over brewer, water, and a cup | A default recipe makes ordinary black coffee. Grind size and the coffee-to-water ratio affect extraction, strength, and flavor. |
| Drink | Brewed coffee cup | Show a short flavor and quality summary, and give black coffee a modest, short-lived benefit. |

**Done when:** A survival player can make a cup with the default choices. A repeat brew with riper cherries or better roast and grind choices produces an inspectably different cup.

### Release checks

- Finish the recipes, textures, and advancement guide for the full chain; remove template examples from player-facing content.
- Test a full world restart with plants and batches in progress. Smoke-test the survival loop on a standard dedicated server alongside the existing unit and GameTest suites.
- Verify basic hopper input and output on the drying rack, including what happens when output is blocked. Profile a representative farm and drying setup on the dedicated server before expanding automation.

**MVP boundary:** One natural processing route, one manual roast and grind path, and one black coffee recipe. Alternate processing, advanced equipment, café menus, and powered or cross-mod automation come later.

## 2. Artisan — processing and cultivar mastery

- Add washed and honey processing alongside natural processing. Introduce a depulper, fermentation tank, and sorting so method, fermentation, and drying choices produce distinct flavors and defects.
- Add a manual drum roaster with heat control and first- and second-crack cues. Improve grinder consistency and add a French press or another hands-on brewer with a different extraction profile.
- Build on existing pollination and inheritance with deliberate selection, propagation by cuttings, named cultivars, and inspection of inherited traits. Support selective picking and bulk harvest where their yield and quality trade-offs matter.
- Expand batch inspection as those choices become available: sweetness, acidity, bitterness, body, aroma, caffeine, moisture, freshness, and overall quality. Use compact quality and tasting notes for ordinary play, with details available on inspection.

**Done when:** Players can repeat a processing and roast method to produce a recognizable result, compare it with another method, and propagate a preferred cultivar.

## 3. Professional — precision brewing and cafés

- Add a controlled roaster with reusable profiles, a powered grinder, and an espresso machine. Expose dose, water quantity, temperature, and time on equipment that can use those controls.
- Expand the menu with drinks such as espresso, Americanos, cold brew, lattes, and cappuccinos. Add milk, syrups, mugs, and café equipment. Give drink styles distinct benefits, with caffeine decay and diminishing returns to limit stacking.
- Add blending and a tasting journal so players can record and reproduce signature beans and drinks.

**Done when:** A café can serve several distinct drinks from the same crop, and saved settings let players reproduce a recipe.

## 4. Industrial — built-in automation and integrations

- Add the mechanical harvester, bulk dryer, programmable industrial roaster, and packaging machine. Connect the stages through standard inventory input and output, with clear behavior for mixed batches, full outputs, chunk unloads, and server restarts.
- Keep the production line usable with CoffeeBarista alone. Add optional Create integration once a compatible version is available, followed by compatible recipe viewers (JEI or EMI) and Farmer’s Delight recipes where useful.
- Profile large farms and factories on a multiplayer server. Bound work per tick, preserve batch attributes through transport, and expose useful throughput and quality information.

**Done when:** A player can run an automated farm-to-packaged-coffee line without another mod, and the line resumes after a restart without losing or duplicating batches.

## Later backlog

Seed banks and cultivar family trees; advanced storage and freshness management; custom bags, labels, and player brands; café décor, latte art, and custom drink recipes; research unlocks; coffee merchant villagers and multiplayer trade.

---

Source: the [shared CoffeeBarista design conversation](https://chatgpt.com/share/6b124fd0-e04c-83ea-b108-d1f6285cd007), the [existing MVP checklist](MVP-CHECKLIST.md), and the current project files. The share’s formal specification reply is unavailable; the milestone order and release checks above are proposed from the available material.
