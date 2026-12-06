package com.wally.coffee.world;

import com.wally.coffee.plant.CoffeePlantBlockEntity;
import java.util.ArrayList;
import java.util.List;

import com.wally.coffee.registry.ModTags;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.plant.Environment;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.Soil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

// Reads a plant's surroundings out of the world
public final class EnvironmentSampler {
    private static final int WATER_RANGE = 4;
    private static final int SHADE_HEIGHT = 6;
    private static final int POLLEN_RANGE = 5;
    private static final int POLLEN_HEIGHT = 2;
    // How fast vanilla biomes cool with height
    private static final float COOLING_PER_BLOCK = 0.00125F;

    private EnvironmentSampler() {}

    public static Environment sample(ServerLevel level, BlockPos pos) {
        int altitude = pos.getY() - level.getSeaLevel();
        float temperature = temperature(level, pos);
        BlockState ground = level.getBlockState(pos.below());
        Soil soil = ground.is(ModTags.RICH_COFFEE_SOIL) ? Soil.RICH : ground.is(ModTags.POOR_COFFEE_SOIL) ? Soil.POOR : Soil.NORMAL;
        return new Environment(temperature, altitude, hasWater(level, pos, ground), level.isRainingAt(pos.above()), soil,
                level.getRawBrightness(pos.above(), 0), isShaded(level, pos));
    }

    private static float temperature(ServerLevel level, BlockPos pos) {
        int altitude = pos.getY() - level.getSeaLevel();
        return level.getBiome(pos).value().getBaseTemperature() - Math.max(0, altitude) * COOLING_PER_BLOCK;
    }

    /** What a drying rack at this position is exposed to. */
    public static DryingConditions sampleDrying(ServerLevel level, BlockPos pos) {
        Biome biome = level.getBiome(pos).value();
        boolean raining = level.isRaining() && biome.getPrecipitationAt(pos, level.getSeaLevel()) != Biome.Precipitation.NONE;
        // Anything solid overhead, glass included, keeps rain off; sun only needs open sky light
        boolean sheltered = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).getY() > pos.getY() + 1;
        boolean sunlit = level.isBrightOutside() && level.canSeeSky(pos.above());
        return new DryingConditions(temperature(level, pos), biome.getModifiedClimateSettings().downfall(), sunlit, raining, sheltered);
    }

    private static boolean hasWater(ServerLevel level, BlockPos pos, BlockState ground) {
        if (ground.hasProperty(FarmlandBlock.MOISTURE) && ground.getValue(FarmlandBlock.MOISTURE) > 0) {
            return true;
        }
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-WATER_RANGE, -1, -WATER_RANGE), pos.offset(WATER_RANGE, 0, WATER_RANGE))) {
            if (level.getFluidState(near).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isShaded(ServerLevel level, BlockPos pos) {
        for (int height = 1; height <= SHADE_HEIGHT; height++) {
            if (!level.getBlockState(pos.above(height)).isAir()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Genetics of the other mature plants close enough to share pollen. Only the block entities already in the loaded
     * chunks around are looked at, rather than every position in range, which is most of a step's cost in a big farm.
     */
    public static List<Genetics> pollenDonors(ServerLevel level, BlockPos pos) {
        List<Genetics> donors = new ArrayList<>();
        int minX = pos.getX() - POLLEN_RANGE;
        int maxX = pos.getX() + POLLEN_RANGE;
        int minZ = pos.getZ() - POLLEN_RANGE;
        int maxZ = pos.getZ() + POLLEN_RANGE;
        for (int chunkX = SectionPos.blockToSectionCoord(minX); chunkX <= SectionPos.blockToSectionCoord(maxX); chunkX++) {
            for (int chunkZ = SectionPos.blockToSectionCoord(minZ); chunkZ <= SectionPos.blockToSectionCoord(maxZ); chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    BlockPos near = entity.getBlockPos();
                    if (entity instanceof CoffeePlantBlockEntity other && !near.equals(pos)
                            && near.getX() >= minX && near.getX() <= maxX && near.getZ() >= minZ && near.getZ() <= maxZ
                            && Math.abs(near.getY() - pos.getY()) <= POLLEN_HEIGHT && other.plant().stage.productive()) {
                        donors.add(other.genetics());
                    }
                }
            }
        }
        return donors;
    }
}
