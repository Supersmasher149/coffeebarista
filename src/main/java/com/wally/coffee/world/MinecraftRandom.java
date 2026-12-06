package com.wally.coffee.world;

import java.util.random.RandomGenerator;

import net.minecraft.util.RandomSource;

// Forward each draw to the game's existing random source without changing the sequence it consumes.
public record MinecraftRandom(RandomSource source) implements RandomGenerator {
    @Override
    public long nextLong() {
        return this.source.nextLong();
    }

    @Override
    public int nextInt(int bound) {
        return this.source.nextInt(bound);
    }

    @Override
    public boolean nextBoolean() {
        return this.source.nextBoolean();
    }

    @Override
    public float nextFloat() {
        return this.source.nextFloat();
    }

    @Override
    public double nextDouble() {
        return this.source.nextDouble();
    }
}
