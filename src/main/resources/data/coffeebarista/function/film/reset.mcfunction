# Clear sky and remove the last scene. The tick rate needs a higher permission than functions have: type /tick rate 20.
weather clear
function coffeebarista:film/scene/clear_last
tellraw @s {"text":"Scene cleared and the sky is clear. If you sped time up, type /tick rate 20.","color":"green"}
