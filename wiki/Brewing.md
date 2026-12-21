# Brewing

## Make a pour-over

The Carafe Brewer (`coffeebarista:pour_over_brewer`) is the Chemex-style glass pour-over brewer. Use one Paper (`minecraft:paper`) on it for a filter. Add one Ground Coffee (`coffeebarista:ground_coffee`) from a medium roast and medium grind, then one Water Bottle (`minecraft:potion` with water). Wait for the drip to finish and use a Coffee Cup (`coffeebarista:coffee_cup`) on the carafe to fill it with a Cup of Coffee (`coffeebarista:brewed_coffee`). The last serving clears the used filter and grounds.

## Mastery

### Dose and water

Paper is the default item in the `coffeebarista:brew_filters` item tag. The filter is required and has no effect on the brew calculations. Add up to four doses of matching grounds, one per use. Each is 15 g. Once you wet the grounds you can only add water. An empty hand takes the dry filter and grounds back before the first pour.

A Water Bottle adds one 250 ml pour and a Water Bucket (`minecraft:water_bucket`) adds three. The carafe accepts up to four pours. Extra water must go in before the carafe is ready. Try three doses to one bucket for the same roughly 1:16.7 ratio as your first cup.

A light Arabica roast gives up less, so equal doses and pours come out weak even on a medium grind. Use four doses to one bucket (or three bottles), the only mix that balances it. That is stronger than other roasts need: light Robusta and medium roasts of either species balance at equal doses and pours.

### Drawdown and servings

Drawdown is the time the water takes to drain through the grounds. Finer grounds, uneven grinds, deeper beds and more pours take longer. A typical one-dose medium brew models around three and a half minutes of contact time and takes about twenty seconds of loaded play. The glass carafe shows the level rising as it drips and makes a sound when it is ready.

The grounds keep 2 ml per gram. Take that away from the water and count whole 200 ml servings, with a minimum of one cup per brew. One dose and one pour makes one cup. Four doses and four pours makes four.

### Extraction and strength

Extraction yield is the share of the dry coffee that dissolved. Aim for 18–22%. Longer contact, finer grounds, darker roasts and Robusta raise yield in the model. Uneven grounds create a mix of faster-extracting fines and slower-extracting large particles. The model compares contact time with what's usual for that brew size, so scaling up evenly doesn't count as extra extraction by itself.

Strength is how much of the drink is dissolved coffee, shown as percent total dissolved solids (TDS). Aim for 1.15–1.45% TDS. The same yield makes a stronger drink with less water per gram of coffee.

### Balance the flavour

The brewer judges yield first. If it is in range, strength decides whether the cup is weak, balanced or strong.

| Flavour | What to try next |
| --- | --- |
| Sour, yield too low | Try a finer grind. |
| Bitter, yield too high | Try a coarser grind. |
| Weak, strength too low at a good yield | Use more grounds per pour. |
| Strong, strength too high at a good yield | Use more water per dose. |
| Balanced, both in range | Keep the recipe and compare roast or cherry batches. |

Use a Coffee Loupe (`coffeebarista:coffee_loupe`) for a brew preview once water is in, or hold Shift over the finished cup for the result. The batch loses points for missing either ideal range, uneven grounds or a defective roast. [Quality](Quality) explains how to trace those losses.
