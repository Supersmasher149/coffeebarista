# Plants

## Plant, pick and replant

Use Arabica Beans (`coffeebarista:arabica_beans`) or Robusta Beans (`coffeebarista:robusta_beans`) on dirt, grass or farmland near water. Give your shrubs plenty of light. Plant two of the same species close together, especially if you're growing Robusta.

Pick red cherries with an empty hand and leave the shrub in place for the next crop. Dry Arabica Cherries (`coffeebarista:arabica_cherries`) or Robusta Cherries (`coffeebarista:robusta_cherries`) to make coffee. To plant more shrubs, craft a fresh cherry with a Water Bucket (`minecraft:water_bucket`) for two beans of its species. Breaking a shrub normally returns one bean with that shrub's genetics.

## Mastery

### Arabica and Robusta

Arabica Coffee Plant (`coffeebarista:arabica_plant`) prefers cooler conditions and has higher starting quality genetics. Its base temperature range is 0.55–0.90 on Minecraft's biome scale. Shade improves its quality potential, and growing at least 40 blocks above sea level gives another quality bonus at the cost of slower growth.

Robusta Coffee Plant (`coffeebarista:robusta_plant`) prefers 0.80–1.20, starts with greater yield and hardiness, and sets much more fruit with a partner. The temperature tolerance trait shifts both ends of the preferred range outwards or inwards. [Getting started](Getting-Started) describes where to find wild shrubs.

### Soil and the soil tags

A shrub can grow on anything in the `coffeebarista:supports_coffee` block tag. The other tags set nutrient recovery and potential fruit quality. A block in both quality tags counts as rich.

| Soil | Blocks by default | Quality bonus before fit and health |
| --- | --- | --- |
| Rich (`coffeebarista:rich_coffee_soil`) | Farmland, Podzol, Mud, Rooted Dirt, Moss Block | +8 |
| Fair | Dirt, Grass Block | 0 |
| Poor (`coffeebarista:poor_coffee_soil`) | Coarse Dirt, Mycelium | −10 |

Rich soil recovers 1.2 nutrient points per random tick. Fair soil recovers 0.7 and poor soil 0.3. A growing shrub uses 1 point per tick. While cherries are ripe or overripe it uses 0.2.

### Water, light and temperature

Hydrated farmland supplies water. So does water within four blocks in either horizontal direction, at the shrub's level or one below. Rain that reaches the shrub also supplies water. Use a Water Bottle (`minecraft:potion` with water) on the shrub for a quick refill of 50 hydration points, up to 100.

Altitude cools the biome temperature above sea level. A non-air block in the six blocks directly above the shrub counts as shade, lowering temperature and reducing water loss. Shade can help in hot sun, where Arabica loses light fit above 0.90. Light fit otherwise rises from zero at light level 5 to full at 12. Water and nutrient fit reach full at 50 hydration and 40 nutrients respectively.

### Growth stages

Seed → Seedling → Juvenile → Mature → Flowering → Green cherries → Ripe cherries → Overripe cherries.

At full growth rate, the first ripe crop takes 28 random ticks. From Mature, a new crop takes 12. At default random tick speed those are rough averages of 32 and 14 minutes. Temperature, water, nutrients, light, health and vigour affect the growth rate before ripeness. The ripe and overripe windows run on time at the world's growth speed, lasting 12 and 18 random ticks at the default multiplier. If the window ends, the shrub resets to Mature and starts the next crop.

Bone Meal (`minecraft:bone_meal`) adds up to 40 nutrients and advances a growing plant by 1.5 stage progress. It works up to ripeness.

### Plant condition and disease

The Coffee Loupe (`coffeebarista:coffee_loupe`) reports plant condition, stress, health and supplies, and ends with what to do about anything holding the plant back: thirst, hunger, disease, a missing partner, scorching sun, or a spot that is too hot, too cold or too dark. It names temperature or light once they leave the shrub short enough of ideal to build stress (a combined fit of 80% or less). A healthy-looking plant can still have room to improve. Wilting shows at hydration below 25 or stress above 60, unless the plant is diseased. Poor fit raises stress and can erode health. High stress and warm, wet conditions raise disease risk.

Use Shears (`minecraft:shears`) on a diseased plant to clear the disease at the cost of 10 health. Low stress also gives a diseased plant a chance to recover on its own. Plant Disease is enabled by default. The world also has a Growth Speed Multiplier, default 1.0 and adjustable from 0.1 to 10.0.

### Pollen and partners

Pollination happens as flowering ends. Use a second shrub of the same species, Mature or later, within five blocks in each horizontal direction and two vertically. The search looks in loaded chunks.

With a partner the fruit-set multiplier is 1.0 for either species. Alone, Arabica sets fruit at 0.85 and Robusta at 0.20, before yield, health and growing conditions are applied. Even a poor ripe harvest gives at least one cherry. With a partner, Robusta takes pollen from a donor. Arabica has a 25% chance to do so and otherwise self-pollinates.

### Founder traits

These are the starting genetics for wild stock. Traits vary in later generations.

| Trait | Arabica | Robusta |
| --- | ---: | ---: |
| Vigour | 5 | 5 |
| Yield | 5 | 7 |
| Quality | 7 | 4 |
| Drought tolerance | 4 | 6 |
| Temperature tolerance | 4 | 6 |
| Disease resistance | 4 | 7 |

### Genetics and replanting

The six inherited traits range from 1 to 10. The tooltip shows the variety code, generation, vigour, yield, quality and tolerance to drought, temperature and disease. Vigour affects growth speed, yield affects cherry count and quality affects the potential fruit score. A variety code identifies a species and set of traits.

Each offspring trait is chosen from one parent, with a 10% chance of a one-point mutation within bounds. The generation is one higher than the older parent's. When self-pollinating, both parents are the same shrub. The cherries from a harvest carry the resulting offspring genetics, which pass to the beans when you craft them for replanting.

### Cherry grades and the harvest window

The plant samples fruit quality during Flowering and Green cherries, including when you advance those stages with Bone Meal. Soil and genetics set potential. Fit and health scale it down. The running average sets the ripe grade. Scores below 25 are Defective, 25 to below 60 are Standard, 60 to below 80 are Fine, and 80 or higher are Specialty.

You can still pick overripe cherries, but the fruit loses score and has a rising chance to be graded Defective. Use the loupe's developing-fruit grade to judge conditions before harvest. [Quality](Quality) shows how the harvested grade becomes a batch score.
