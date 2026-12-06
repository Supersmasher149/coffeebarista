# Grinding

## Grind a load

Use Roasted Coffee (`coffeebarista:roasted_coffee`) on a Hand Grinder (`coffeebarista:hand_grinder`). Leave the setting at Medium for your first pour-over. Turn the crank with an empty hand. You can hold use for repeated turns. The last turn puts out one Ground Coffee (`coffeebarista:ground_coffee`) per bean loaded.

When the grinder is empty, sneak and use it with an empty hand to cycle Coarse → Medium → Fine → Coarse. On a loaded grinder, the same action returns the whole beans and clears the turns you already put in.

## Mastery

### Choose a grind size

| Setting | Target particle size | Base turns before roast adjustment |
| --- | ---: | ---: |
| Coarse | 1,000 µm | 6 |
| Medium | 600 µm | 9 |
| Fine | 300 µm | 12 |

The grinder holds up to 16 beans from a matching batch. You can add more of the same beans before the first turn. Because turns are calculated per load, a full load takes the same number of turns as a single bean from that batch at that setting. Less-developed beans take more turns.

### Grind consistency

Consistency is how even the grounds are. The grinder starts from 72% even for Coarse, 78% for Medium and 68% for Fine, then adjusts for roast development. Underdeveloped beans can tear unevenly. More-developed beans shatter into fines, most of all at the Fine setting.

Grinding records the size and evenness on the batch and leaves its score alone. The unevenness matters in [brewing](Brewing), when water can draw too much from tiny particles and too little from large ones. Use a Coffee Loupe (`coffeebarista:coffee_loupe`) on the grinder to check its setting, progress and predicted consistency.
