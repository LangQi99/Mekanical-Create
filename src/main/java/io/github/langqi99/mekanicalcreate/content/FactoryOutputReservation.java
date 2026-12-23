package io.github.langqi99.mekanicalcreate.content;

import java.util.ArrayList;
import java.util.List;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Shared, atomic reservations for all products of one operation, including containers. */
final class FactoryOutputReservation {
    private final OutputLocks locks;
    private final int slotMultiplier;
    private final List<? extends IExtendedFluidTank> tanks;
    private List<ItemStack> items;
    private List<FluidStack> fluids;

    FactoryOutputReservation(OutputLocks locks, int slotMultiplier, List<? extends IInventorySlot> slots,
                             List<? extends IExtendedFluidTank> tanks) {
        this.locks = locks;
        this.slotMultiplier = slotMultiplier;
        this.tanks = tanks;
        items = slots.stream().map(IInventorySlot::getStack).toList();
        fluids = tanks.stream().map(IExtendedFluidTank::getFluid).toList();
    }

    List<ItemStack> itemStacks() {
        return items.stream().map(ItemStack::copy).toList();
    }

    boolean canFit(List<ItemStack> results, List<FluidStack> fluidResults) {
        return tryReserve(results, fluidResults, false);
    }

    boolean reserve(List<ItemStack> results, List<FluidStack> fluidResults) {
        return tryReserve(results, fluidResults, true);
    }

    private boolean tryReserve(List<ItemStack> results, List<FluidStack> fluidResults, boolean commit) {
        List<FluidStack> nextFluids = fluids;
        if (!fluidResults.isEmpty()) {
            nextFluids = new ArrayList<>(fluids.size());
            for (FluidStack fluid : fluids) {
                nextFluids.add(fluid.copy());
            }
            for (FluidStack result : fluidResults) {
                if (!insertFluid(nextFluids, result)) {
                    return false;
                }
            }
        }
        if (!results.isEmpty()) {
            ItemStackHandler simulation = locks.simulation(slotMultiplier);
            for (int i = 0; i < items.size(); i++) {
                simulation.setStackInSlot(i, items.get(i).copy());
            }
            for (ItemStack result : results) {
                if (!ItemHandlerHelper.insertItemStacked(simulation, result.copy(), false).isEmpty()) {
                    return false;
                }
            }
            if (commit) {
                List<ItemStack> nextItems = new ArrayList<>(items.size());
                for (int i = 0; i < items.size(); i++) {
                    nextItems.add(simulation.getStackInSlot(i));
                }
                items = nextItems;
            }
        }
        if (commit) {
            fluids = nextFluids;
        }
        return true;
    }

    static void insertFluids(List<? extends IExtendedFluidTank> tanks, List<FluidStack> results) {
        for (FluidStack result : results) {
            FluidStack remainder = StackedOutputInsertion.insert(tanks, result.copy(), FluidStack::isEmpty,
                    (tank, fluid) -> !tank.isEmpty() && FluidStack.isSameFluidSameComponents(tank.getFluid(), fluid),
                    IExtendedFluidTank::isEmpty, (tank, fluid) -> tank.insert(fluid, Action.EXECUTE, AutomationType.INTERNAL));
            if (!remainder.isEmpty()) {
                throw new IllegalStateException("Fluid capacity changed after successful reservation");
            }
        }
    }

    // Match the real tanks' filled-first insertion order.
    private boolean insertFluid(List<FluidStack> contents, FluidStack result) {
        int remaining = result.getAmount();
        for (int i = 0; i < contents.size() && remaining > 0; i++) {
            FluidStack stored = contents.get(i);
            if (!stored.isEmpty() && FluidStack.isSameFluidSameComponents(stored, result)) {
                int accepted = Math.min(remaining, Math.max(0, tanks.get(i).getCapacity() - stored.getAmount()));
                stored.grow(accepted);
                remaining -= accepted;
            }
        }
        for (int i = 0; i < contents.size() && remaining > 0; i++) {
            if (contents.get(i).isEmpty()) {
                int accepted = Math.min(remaining, tanks.get(i).getCapacity());
                contents.set(i, result.copyWithAmount(accepted));
                remaining -= accepted;
            }
        }
        return remaining == 0;
    }
}
