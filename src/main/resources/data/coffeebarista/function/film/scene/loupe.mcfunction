# Internal: builds the loupe scene at the block it runs at. Use film/loupe.
# The shrub's block entity is the same as CoffeePlantBlockEntity saves it: genetics, and plant (PlantCodecs.PLANT_STATE).
function coffeebarista:film/scene/clear
execute summon marker run function coffeebarista:film/scene/remember
fill ~-1 ~-1 ~5 ~1 ~-1 ~7 podzol
fill ~2 ~-1 ~5 ~3 ~-1 ~7 water
setblock ~3 ~ ~6 lily_pad
setblock ~ ~ ~6 coffeebarista:arabica_plant[stage=ripe,condition=healthy]{genetics:{species:"arabica",vigor:6,yield:6,quality:8,drought_tolerance:5,temperature_tolerance:5,disease_resistance:5,generation:3},plant:{stage:"ripe",progress:2.0d,hydration:85.0d,nutrients:90.0d,stress:0.0d,health:100.0d,diseased:false,pollination:0.9d,quality_sum:820.0d,fit_sum:9.4d,samples:10}}
tp @s ~0.5 ~ ~3.5 facing ~0.5 ~0.8 ~6.5
clear @s
give @s coffeebarista:coffee_loupe
give @s coffeebarista:brewed_coffee[coffeebarista:coffee_batch={species:"arabica",source_grade:"fine",moisture:1.5d,quality:74.0d,roast:{outcome:"medium",development:1.42d},grind:{size:"medium",consistency:76.0d},brew:{dose:15.0d,water:250.0d,seconds:207.0d},extraction:{yield:20.1d,strength:1.25d,flavour:"balanced"}}]
tellraw @s {"text":"Use the Coffee Loupe on the shrub. Hover over the Brewed Coffee and hold Shift for its details.","color":"green"}
