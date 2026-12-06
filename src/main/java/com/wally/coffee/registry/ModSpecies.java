package com.wally.coffee.registry;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import com.wally.coffee.sim.plant.Species;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Maps each {@link Species} to its blocks and items, in one place. A third species is an entry in {@code Species}, its
 * plant block, beans and cherries registered in {@link ModBlocks} and {@link ModItems}, and a line in {@link #ENTRIES}.
 * Everything else (block entity type, creative tab, cherry lookup) reads this.
 */
public final class ModSpecies {
    /** One species' plant block and the beans and cherries that plant and come from it. */
    public record Entry(Species species, Supplier<? extends Block> plant, Supplier<? extends Item> beans, Supplier<? extends Item> cherries) {}

    private static final List<Entry> ENTRIES = List.of(
            new Entry(Species.ARABICA, ModBlocks.ARABICA_PLANT, ModItems.ARABICA_BEANS, ModItems.ARABICA_CHERRIES),
            new Entry(Species.ROBUSTA, ModBlocks.ROBUSTA_PLANT, ModItems.ROBUSTA_BEANS, ModItems.ROBUSTA_CHERRIES));

    private static final Map<Species, Entry> BY_SPECIES = new EnumMap<>(Species.class);

    static {
        for (Entry entry : ENTRIES) {
            BY_SPECIES.put(entry.species(), entry);
        }
    }

    private ModSpecies() {}

    public static List<Entry> all() {
        return ENTRIES;
    }

    public static Entry of(Species species) {
        return BY_SPECIES.get(species);
    }

    /** The species whose fresh cherries these are, empty for anything else. */
    public static Optional<Species> ofCherries(ItemStack stack) {
        for (Entry entry : ENTRIES) {
            if (stack.is(entry.cherries().get())) {
                return Optional.of(entry.species());
            }
        }
        return Optional.empty();
    }
}
