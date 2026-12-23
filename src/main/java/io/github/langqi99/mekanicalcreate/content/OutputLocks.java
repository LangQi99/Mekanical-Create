package io.github.langqi99.mekanicalcreate.content;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.inventory.IInventorySlot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Immutable, item-type-only filters. Ghost items are never inventory contents. */
public record OutputLocks(List<Item> items) {
    public static final int COUNT = 4;
    public static final OutputLocks NONE = new OutputLocks(Collections.nCopies(COUNT, Items.AIR));
    private static final String TAG = "OutputLocks";

    public OutputLocks {
        if (items.size() != COUNT) {
            throw new IllegalArgumentException("Expected four output slots");
        }
        items = List.copyOf(items);
    }

    public Item get(int index) {
        return items.get(index);
    }

    public OutputLocks with(int index, Item item) {
        if (get(index) == item) {
            return this;
        }
        List<Item> copy = new ArrayList<>(items);
        copy.set(index, item);
        return new OutputLocks(copy);
    }

    boolean enabled() {
        return !equals(NONE);
    }

    /** A dispatched ME order is exclusive. Slot filters always apply to the eventual insertion. */
    <T> Optional<T> select(RecipeTarget order, Function<RecipeTarget, Optional<T>> findPlan) {
        if (order != RecipeTarget.ANY) {
            return findPlan.apply(order);
        }
        if (!enabled()) {
            return findPlan.apply(RecipeTarget.ANY);
        }
        for (int slot = 0; slot < COUNT; slot++) {
            Item item = get(slot);
            if (item != Items.AIR && items.indexOf(item) == slot) {
                Optional<T> plan = findPlan.apply(RecipeTarget.locked(item));
                if (plan.isPresent()) {
                    return plan;
                }
            }
        }
        // Fall back only on the inputs that no marked recipe needs.
        return findPlan.apply(RecipeTarget.ANY);
    }

    // A marked item stays in its own slot(s), even when other slots are empty.
    // Other products, byproducts and remainders use the unmarked slots.
    boolean accepts(int index, Item item) {
        Item filter = get(index);
        return filter == Items.AIR ? !items.contains(item) : filter == item;
    }

    ItemStackHandler simulation() {
        return simulation(1);
    }

    ItemStackHandler simulation(int slotMultiplier) {
        return new ItemStackHandler(COUNT) {
            @Override
            protected int getStackLimit(int slot, ItemStack stack) {
                return super.getStackLimit(slot, stack) * slotMultiplier;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return accepts(slot, stack.getItem());
            }
        };
    }

    void insert(List<? extends IInventorySlot> outputs, List<ItemStack> results) {
        for (ItemStack result : results) {
            List<? extends IInventorySlot> destinations = outputs;
            if (enabled()) {
                List<IInventorySlot> allowed = new ArrayList<>(COUNT);
                for (int index = 0; index < COUNT; index++) {
                    if (accepts(index, result.getItem())) {
                        allowed.add(outputs.get(index));
                    }
                }
                destinations = allowed;
            }
            ItemStack remainder = StackedOutputInsertion.insert(
                    destinations, result.copy(), ItemStack::isEmpty,
                    (slot, stack) -> ItemStack.isSameItemSameComponents(slot.getStack(), stack),
                    slot -> slot.getStack().isEmpty(),
                    (slot, stack) -> slot.insertItem(stack, Action.EXECUTE, AutomationType.INTERNAL));
            if (!remainder.isEmpty()) {
                throw new IllegalStateException("Output capacity changed after successful reservation");
            }
        }
    }

    void save(CompoundTag tag) {
        if (!enabled()) {
            tag.remove(TAG);
            return;
        }
        CompoundTag filters = new CompoundTag();
        for (int slot = 0; slot < COUNT; slot++) {
            if (get(slot) != Items.AIR) {
                filters.putString(Integer.toString(slot), BuiltInRegistries.ITEM.getKey(get(slot)).toString());
            }
        }
        tag.put(TAG, filters);
    }

    static OutputLocks load(CompoundTag tag) {
        CompoundTag filters = tag.getCompound(TAG);
        OutputLocks locks = NONE;
        for (int slot = 0; slot < COUNT; slot++) {
            ResourceLocation id = ResourceLocation.tryParse(filters.getString(Integer.toString(slot)));
            if (id != null) {
                locks = locks.with(slot, BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR));
            }
        }
        return locks;
    }
}
