# Internal: empties a scene's area around the position it runs at, back to superflat grass, and removes dropped items.
fill ~-9 ~ ~-4 ~9 ~10 ~16 air
fill ~-9 ~-3 ~-4 ~9 ~-2 ~16 dirt
fill ~-9 ~-1 ~-4 ~9 ~-1 ~16 grass_block
execute positioned ~-9 ~-3 ~-4 as @e[type=item,dx=18,dy=13,dz=20] run kill @s
