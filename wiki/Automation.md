# Automation

## Move coffee with hoppers

Point a hopper into a station to feed it, and place a hopper below to collect its output. Compatible item pipes can use the same inventory interface. Start with a hopper feeding the drying rack and one collecting under it. For roasting, keep the heat source directly below the pan and extract from a side with a compatible pipe if you want both heat and extraction at once.

Turn the grinder by hand even with hoppers attached. Time your roast or control when an extractor pulls from the pan. A connected extractor can take the beans as soon as they brown, before a sound roast develops.

## Mastery

### Rack and pan

| Station | Input | Output |
| --- | --- | --- |
| Drying Rack (`coffeebarista:drying_rack`) | Fresh or previously dried cherries. Matching cherries top up the newest lot to 16 before it noticeably changes. | Driest ready lot first. A hopper collects ideal or over-dried lots. Use sneak and an empty hand to collect an under-dried lot early. |
| Roasting Pan (`coffeebarista:roasting_pan`) | Green Coffee (`coffeebarista:green_coffee`). Matching beans top up the charge to 16 before browning. | Roasted Coffee (`coffeebarista:roasted_coffee`) as soon as browning starts, including underdeveloped batches. |

On the first successful pull, the entire lot or roast comes off. The rest waits as one saved stack with the same batch. If the receiving hopper is full, the lot or roast stays in place, so drying or roasting can continue.

### Grinder and brewer

| Station | Input | Output |
| --- | --- | --- |
| Hand Grinder (`coffeebarista:hand_grinder`) | Matching roasted beans up to 16 before the first turn. | On the final hand turn, Ground Coffee (`coffeebarista:ground_coffee`) goes to the item handler below. What doesn't fit drops at the front. |
| Carafe Brewer (`coffeebarista:pour_over_brewer`) | Filter first, matching grounds while dry, then water, then Coffee Cups (`coffeebarista:coffee_cup`) once ready. | Glass Bottles (`minecraft:glass_bottle`), Buckets (`minecraft:bucket`) and filled Cups of Coffee (`coffeebarista:brewed_coffee`). |

Meter what you feed the brewer. The first pour closes the grounds input and starts the drawdown. Bottle or bucket returns share one output stack with filled cups, so clear that output to make room for an incompatible item. Pipes cannot pull the dry filter, grounds or whole beans out of the stations.

### Sides, buffers and large farms

Each station exposes one input and one output through NeoForge's item capability on every side. An empty hand collects a buffered stack before normal station handling. Breaking a station spills its buffered output and any recoverable contents.

Coffee shrubs advance on random ticks and look for donors at the end of flowering, using block entities in nearby loaded chunks. Loaded racks step once per second, staggered by position. Pans and brewers use game ticks while working. Grinders have no ticker. Unloaded plants and stations pause and resume from saved state. Contributors can use the `many_plants_and_stations_tick_quickly` game test to profile changes.
