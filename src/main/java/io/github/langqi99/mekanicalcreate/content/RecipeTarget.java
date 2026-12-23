package io.github.langqi99.mekanicalcreate.content;

import io.github.langqi99.mekanicalcreate.registry.FactoryAddons;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** A slot filter matches item type. A dispatched pattern also specifies the components or fluid. */
public record RecipeTarget(Item item, Fluid fluid, @Nullable DataComponentPatch components) {
    public static final RecipeTarget ANY = new RecipeTarget(Items.AIR, Fluids.EMPTY, null);
    private static final String TAG = "DispatchedPattern";

    static RecipeTarget locked(Item item) {
        return new RecipeTarget(item, Fluids.EMPTY, null);
    }

    public static RecipeTarget of(ItemStack stack) {
        return stack.isEmpty() ? ANY : new RecipeTarget(stack.getItem(), Fluids.EMPTY, stack.getComponentsPatch());
    }

    public static RecipeTarget of(FluidStack stack) {
        return stack.isEmpty() ? ANY : new RecipeTarget(Items.AIR, stack.getFluid(), stack.getComponentsPatch());
    }

    boolean matches(ItemStack stack) {
        return !stack.isEmpty() && stack.is(item) && (components == null || components.equals(stack.getComponentsPatch()));
    }

    boolean matches(FluidStack stack) {
        return !stack.isEmpty() && stack.is(fluid) && components != null && components.equals(stack.getComponentsPatch());
    }

    public boolean hasDestination(OutputLocks locks) {
        if (fluid != Fluids.EMPTY) {
            return true;
        }
        for (int slot = 0; slot < OutputLocks.COUNT; slot++) {
            if (locks.accepts(slot, item)) {
                return true;
            }
        }
        return false;
    }

    void save(CompoundTag tag, HolderLookup.Provider provider) {
        if (components == null) {
            tag.remove(TAG);
        } else if (fluid != Fluids.EMPTY) {
            tag.put(TAG, new FluidStack(fluid.builtInRegistryHolder(), 1, components).save(provider));
        } else {
            tag.put(TAG, new ItemStack(item.builtInRegistryHolder(), 1, components).save(provider));
        }
    }

    static RecipeTarget load(CompoundTag tag, HolderLookup.Provider provider) {
        if (!tag.contains(TAG) || !FactoryAddons.patternsEnabled()) {
            return ANY;
        }
        CompoundTag stack = tag.getCompound(TAG);
        return stack.contains("amount") ? of(FluidStack.parseOptional(provider, stack))
                : of(ItemStack.parseOptional(provider, stack));
    }
}
