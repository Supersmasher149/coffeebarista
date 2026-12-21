# CoffeeBarista MVP checklist

Foundation
- [x] MVP-001: NeoForge project and development environment
- [x] MVP-002: Independent simulation module — growth rules and unit tests run in the plain Java `:simulation` subproject, bundled into the mod JAR.
- [x] MVP-003: Persistent coffee batch data component — the `coffeebarista:coffee_batch` item component (species, source cherry grade, moisture, carried-forward quality) is saved and synced; green coffee carries it and planting beans never do.
- [x] MVP-004: Registries, serialization and automated tests

Agriculture
- [x] MVP-005: Arabica coffee species
- [x] MVP-006: Wild coffee generation — mature Arabica and Robusta patches generate in warm biomes and drop starter beans.
- [x] MVP-007: Perennial plant growth and harvesting
- [x] MVP-008: Environmental suitability and cherry quality

Processing
- [x] MVP-009: Drying rack block — four lots of up to 16 cherries; the loupe reports each one.
- [x] MVP-010: Moisture and drying simulation — racks react to biome, altitude, sun, rain and roofs while loaded.
- [x] MVP-011: Manual hulling recipe — dried cherries at 16% moisture or less are hulled in the crafting grid.
- [x] MVP-012: Green coffee batch generation — hulling gives two green coffee carrying species, source grade, moisture and quality.

Roasting and grinding
- [x] MVP-013: Roasting pan block — one charge of up to 16 green coffee, heated by the block below (magma, campfire, soul campfire, fire or lava); the loupe previews the roast.
- [x] MVP-014: Temperature and roast development simulation — the pan steps the roast every tick; the beans' colour, smoke and popping show each phase.
- [x] MVP-015: Light, medium, dark and defective outcomes — roasted coffee carries the roast and its quality in its coffee batch, and looks as dark as it was roasted.
- [x] MVP-016: Hand grinder and basic grind attributes — the hand grinder grinds up to 16 roasted coffee coarse, medium or fine; ground coffee carries the size and a consistency that depends on the setting and the roast.

Brewing and consumption
- [x] MVP-017: Basic pour-over brewer — ground coffee a dose at a time, water bottles or a bucket, and coffee cups filled from the carafe; cups carry dose, water and contact time, which depends on grind size and consistency.
- [x] MVP-018: Extraction and flavour simulation — cups carry their extraction (yield, strength and a sour, balanced, bitter, weak or strong flavour) from contact time, grind size and consistency, roast and species; the quality score drops for missing the ideal, uneven grinds and defective roasts. The brewer's loupe readout shows it.

Remaining work, in dispatch order

Wave 1 — independent, run in parallel (one branch and worktree each)
- [x] MVP-021: Crafting recipes and textures — every item and block is obtainable in survival, has a model, texture and lang entry, and the `CoffeeBarista` creative tab lists the mod items in progression order; the `example_*` template content is gone.
- [x] MVP-025: Basic hopper automation and performance testing — hoppers and pipes load the rack, pan, grinder and brewer and take out only finished coffee through one shared item handler on `StationBlockEntity`; a gametest logs the tick cost of plants and busy stations (about 0.4 ms for 1000 shrubs and 300 stations), and the pollen search is 20 times cheaper.
- [x] MVP-023 + MVP-024: World save/reload and dedicated server testing — every station keeps its contents, progress and block state through a world reopen (gametests reopen each mid-process and carry on; checked by hand on a real `runServer` world closed and reopened), and `runServer` starts cleanly with no client-class or data loading errors.

Wave 2 — after MVP-018 merges
- [x] MVP-019: Coffee cup item and consumption effects — cups of coffee are drunk like potions and give the empty cup back; a balanced or strong cup gives speed and haste for longer the better the coffee (great coffee a stronger lift), while sour, bitter, weak or defective cups give a short hunger, mining fatigue or slowness; old cups and cups without a batch drink as ordinary coffee.
- [x] MVP-020: Coffee inspection tooltips — beans and cherries show genetics and fruit grade; items carrying a coffee batch show a short stage summary (species and grade, moisture, roast, grind, a cup's taste) and, with Shift held, the brew, extraction yield, strength, a flavour note and the quality score.

Wave 3 — after MVP-019
- [x] MVP-022: Advancement-based tutorial — a CoffeeBarista advancement tab walks a new player through wild beans, planting, harvest, drying, hulling, roasting, grinding, brewing and drinking, each description saying in plain words how to do that step; the stations award theirs through the custom `coffeebarista:processed_coffee` trigger.
