package io.github.langqi99.mekanicalcreate.content;

import java.util.List;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableItemStack;
import net.minecraft.world.item.ItemStack;

public interface OutputLockHost {
    RecipeTarget getPatternTarget();

    void setPatternTarget(RecipeTarget target);

    OutputLocks getOutputLocks();

    void setOutputLocks(OutputLocks locks);

    List<? extends IInventorySlot> getOutputSlots();

    default void trackOutputLocks(MekanismContainer container) {
        for (int index = 0; index < OutputLocks.COUNT; index++) {
            int slot = index;
            container.track(SyncableItemStack.create(
                    () -> new ItemStack(getOutputLocks().get(slot)),
                    stack -> setOutputLocks(getOutputLocks().with(slot, stack.getItem()))));
        }
    }
}
