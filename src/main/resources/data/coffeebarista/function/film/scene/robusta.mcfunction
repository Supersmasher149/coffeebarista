# Internal: builds the Robusta scene at the block it runs at. Use film/robusta.
# Pollen carries 5 blocks (EnvironmentSampler.POLLEN_RANGE): the lone shrub is 10 blocks from the pair.
function coffeebarista:film/scene/clear
execute summon marker run function coffeebarista:film/scene/remember
fill ~-7 ~-1 ~5 ~-5 ~-1 ~7 podzol
fill ~3 ~-1 ~5 ~7 ~-1 ~7 podzol
fill ~-8 ~-1 ~9 ~8 ~-1 ~9 water
setblock ~-6 ~ ~6 coffeebarista:robusta_plant[stage=juvenile,condition=healthy]
setblock ~4 ~ ~6 coffeebarista:robusta_plant[stage=juvenile,condition=healthy]
setblock ~6 ~ ~6 coffeebarista:robusta_plant[stage=juvenile,condition=healthy]
tp @s ~0.5 ~ ~-2.5 facing ~0.5 ~0.8 ~6.5
clear @s
give @s coffeebarista:coffee_loupe
give @s bone_meal 32
tellraw @s {"text":"Left: one Robusta alone. Right: a pair that pollinate each other. Grow them with Bone Meal (the same on each) or /tick rate 200, then pick and compare.","color":"green"}
