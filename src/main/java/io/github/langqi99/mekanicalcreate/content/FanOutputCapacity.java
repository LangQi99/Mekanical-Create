package io.github.langqi99.mekanicalcreate.content;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.world.item.ItemStack;

/**
 * Atomic item-output simulation used while a fan batch is still being built.
 *
 * <p>Each fan item may produce more than one result. A whole item's results
 * are therefore tried against a copy first and are committed to the simulated
 * output only when every result fits.</p>
 */
final class FanOutputCapacity {
    private final ToIntFunction<ItemStack> limit;
    private final StackedOutputCapacity<ItemKey> contents;

    static int defaultLimit(ItemStack stack) {
        return Math.min(64, stack.getMaxStackSize());
    }

    FanOutputCapacity(int slotCount, List<ItemStack> initialContents, OutputLocks locks,
                      ToIntFunction<ItemStack> limit) {
        this.limit = limit;
        if (slotCount <= 0) {
            throw new IllegalArgumentException("slotCount must be positive");
        }
        if (initialContents.size() > slotCount) {
            throw new IllegalArgumentException("initial contents exceed slot count");
        }
        List<StackedOutputCapacity.Stack<ItemKey>> initial = initialContents.stream()
                .map(this::describe)
                .toList();
        contents = new StackedOutputCapacity<>(slotCount, initial,
                (slot, key) -> !locks.enabled() || locks.accepts(slot, key.exemplar.getItem()));
    }

    boolean canFit(List<ItemStack> results) {
        return contents.copy().tryReserve(results.stream().map(this::describe).toList());
    }

    StackedOutputCapacity.Admission<List<ItemStack>> admit(
            List<ItemStack> possibleResults,
            Supplier<List<ItemStack>> roller,
            boolean batchAlreadyAccepted) {
        return contents.admit(possibleResults.stream()
                        .map(this::describe)
                        .toList(),
                () -> {
                    List<ItemStack> rolled = roller.get();
                    return new StackedOutputCapacity.RolledOutput<>(rolled.stream()
                            .map(this::describe)
                            .toList(), rolled);
                }, batchAlreadyAccepted);
    }

    private StackedOutputCapacity.Stack<ItemKey> describe(ItemStack stack) {
        if (stack.isEmpty()) {
            return StackedOutputCapacity.Stack.empty();
        }
        return new StackedOutputCapacity.Stack<>(new ItemKey(stack), stack.getCount(),
                limit.applyAsInt(stack));
    }

    private static final class ItemKey {
        private final ItemStack exemplar;
        private final int hash;

        private ItemKey(ItemStack exemplar) {
            this.exemplar = exemplar.copy();
            this.exemplar.setCount(1);
            hash = Objects.hash(this.exemplar.getItem(), this.exemplar.getTag());
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof ItemKey key
                    && ItemStack.isSameItemSameTags(exemplar, key.exemplar);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }
}
