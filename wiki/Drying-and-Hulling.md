# Drying and hulling

## Dry a harvest

Put a Drying Rack (`coffeebarista:drying_rack`) in a sunny spot and use fresh coffee cherries on it. In open plains sun, a lot put out at dawn takes about ten minutes of loaded play. When it looks ready, use an empty hand to take the driest ready lot. Move the rack's work under cover or take the cherries off if rain sets in.

Put Dried Coffee Cherries (`coffeebarista:dried_cherries`) alone in one slot of any crafting grid. Each cherry at 16% moisture or less gives two Green Coffee (`coffeebarista:green_coffee`). The tooltip says whether to hull them or put them back on the rack.

## Mastery

### Load and inspect lots

Each use with cherries makes a separate lot of up to 16. The rack holds four lots and dries them independently. Use a Coffee Loupe (`coffeebarista:coffee_loupe`) to see the conditions, moisture, status and grade for each lot. Its time estimate assumes the current conditions hold.

Use an empty hand while sneaking to take the driest lot even if it is still wet. Cherries the rack has noticeably changed come off as Dried Coffee Cherries even if they need more drying. Untouched cherries come off as they went on.

### Sun, rain and roofs

Warm air, low humidity and sun speed up drying. Night, shade and overcast slow it. High altitude cools the air, which can slow drying too. Fresh Arabica starts at 62% moisture on the rack and Robusta at 58%. Robusta dries a little faster.

An uncovered lot stops drying in rain. Drier cherries absorb water towards 35% moisture. A roof that blocks motion, including glass, keeps rain off. Daylight and skylight are checked separately, so glass can keep the rain out and still let light through. Sheltered lots dry more slowly during rain because the air is damp and the simulation counts rainy weather as out of direct sun.

### Aim for the ideal window

| Moisture | What it means |
| --- | --- |
| Above 16% | Too wet to hull. |
| Above 12.5% through 16% | Hullable, but under-drying costs quality. Sneak to take it off early unless it already counts as over-dried. |
| 10–12.5% | Ideal window, provided it has never gone below 10%. |
| Below 10% at any point | Over-drying costs quality, even after the lot absorbs moisture again. Current moisture still determines whether it can be hulled. |

Above 30% moisture, cherries accumulate spoilage. Warm, humid conditions and defective fruit make it worse. At 25 spoilage points the lot becomes mouldy and the rack grades it Defective.

### Drying history

Dried Coffee Cherries remember their lowest moisture, accumulated spoilage and starting quality. Put them back on the rack to continue that history. Extra drying can remove a current under-drying penalty, but spoilage and the lowest moisture still count. Each point above 12.5% costs five quality points. Each point below 10% at the driest moment costs four. Spoilage subtracts from the starting score too.

Hulling keeps the batch and its resulting score and moisture. The separate drying history stays with the dried cherry stage. Green Coffee goes into the pan for [roasting](Roasting).
