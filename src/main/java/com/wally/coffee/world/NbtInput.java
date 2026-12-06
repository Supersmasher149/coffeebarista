package com.wally.coffee.world;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.wally.coffee.CoffeeBarista;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

/**
 * Reads block entity fields as codecs, the way 26.3's {@code ValueInput} does: a missing or malformed field is empty,
 * and the default applies. 1.21.1 hands a block entity a {@link CompoundTag} and the registries instead.
 */
public final class NbtInput {
    private final CompoundTag tag;
    private final HolderLookup.Provider registries;

    public NbtInput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.registries = registries;
    }

    public <T> Optional<T> read(String key, Codec<T> codec) {
        Tag value = this.tag.get(key);
        if (value == null) {
            return Optional.empty();
        }
        return codec.parse(this.registries.createSerializationContext(NbtOps.INSTANCE), value)
                .resultOrPartial(error -> CoffeeBarista.LOGGER.warn("Ignoring malformed '{}' in saved block entity: {}", key, error));
    }

    public int getIntOr(String key, int fallback) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? this.tag.getInt(key) : fallback;
    }

    public boolean getBooleanOr(String key, boolean fallback) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? this.tag.getBoolean(key) : fallback;
    }
}
