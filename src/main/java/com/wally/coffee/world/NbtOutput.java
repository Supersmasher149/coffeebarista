package com.wally.coffee.world;

import com.mojang.serialization.Codec;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/**
 * Writes block entity fields as codecs, the way 26.3's {@code ValueOutput} does, so the block entities read the same on
 * both versions. 1.21.1 hands a block entity a {@link CompoundTag} and the registries instead.
 */
public final class NbtOutput {
    private final CompoundTag tag;
    private final HolderLookup.Provider registries;

    public NbtOutput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.registries = registries;
    }

    public <T> void store(String key, Codec<T> codec, T value) {
        this.tag.put(key, codec.encodeStart(this.registries.createSerializationContext(NbtOps.INSTANCE), value).getOrThrow());
    }

    public void putInt(String key, int value) {
        this.tag.putInt(key, value);
    }

    public void putBoolean(String key, boolean value) {
        this.tag.putBoolean(key, value);
    }

    public void discard(String key) {
        this.tag.remove(key);
    }
}
