# Internal: builds the rain scene at the block it runs at. Use film/rain.
function coffeebarista:film/scene/clear
execute summon marker run function coffeebarista:film/scene/remember
fill ~-3 ~ ~5 ~-3 ~1 ~5 spruce_fence
fill ~-1 ~ ~5 ~-1 ~1 ~5 spruce_fence
fill ~-3 ~ ~7 ~-3 ~1 ~7 spruce_fence
fill ~-1 ~ ~7 ~-1 ~1 ~7 spruce_fence
fill ~-3 ~2 ~5 ~-1 ~2 ~7 spruce_slab
setblock ~-2 ~ ~6 coffeebarista:drying_rack
setblock ~2 ~ ~6 coffeebarista:drying_rack
weather rain
tp @s ~0.5 ~ ~1.5 facing ~0.5 ~0.8 ~6.5
clear @s
give @s coffeebarista:arabica_cherries[coffeebarista:fruit_quality="fine",coffeebarista:genetics={species:"arabica",vigor:5,yield:5,quality:7,drought_tolerance:4,temperature_tolerance:4,disease_resistance:4,generation:0}] 128
tellraw @s {"text":"Load 64 cherries on each rack (16 a lot). The roofed one stays dry; the open one soaks and moulds.","color":"green"}
tellraw @s {"text":"Type /tick rate 200 to speed the rain up, and /tick rate 20 to set it back.","color":"gray"}
