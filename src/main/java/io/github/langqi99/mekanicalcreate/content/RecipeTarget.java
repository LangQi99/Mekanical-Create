package io.github.langqi99.mekanicalcreate.content;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A lock selects recipes by their primary item output. */
record RecipeTarget(Item item) {
    static final RecipeTarget ANY = new RecipeTarget(Items.AIR);

    static RecipeTarget locked(Item item) {
        return new RecipeTarget(item);
    }

    boolean matches(ItemStack stack) {
        return !stack.isEmpty() && stack.is(item);
    }
}
