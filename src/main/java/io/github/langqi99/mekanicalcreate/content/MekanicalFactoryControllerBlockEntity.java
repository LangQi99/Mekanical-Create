package io.github.langqi99.mekanicalcreate.content;

import io.github.langqi99.mekanicalcreate.registry.ModBlocks;
import java.util.List;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.slot.InputInventorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

public class MekanicalFactoryControllerBlockEntity extends MekanicalFactoryBlockEntity implements OutputLockHost {
    private OutputLocks outputLocks = OutputLocks.NONE;

    public MekanicalFactoryControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FLUID_MEKANICAL_FACTORY, pos, state);
        delaySupplier = NO_DELAY;
    }

    @Override
    protected boolean onUpdateServer(MekanicalFactoryMultiblockData multiblock) {
        boolean wasActive = getActive();
        setActive(multiblock.isFormed() && multiblock.isActive());
        return wasActive != getActive();
    }

    @Override
    public boolean canBeMaster() {
        return true;
    }

    public IEnergyContainer getEnergyContainer() {
        return getMultiblock().getEnergyContainer();
    }

    @Override
    public OutputLocks getOutputLocks() {
        return outputLocks;
    }

    @Override
    public void setOutputLocks(OutputLocks locks) {
        if (!outputLocks.equals(locks)) {
            outputLocks = locks;
            if (!isRemote()) {
                markForSave();
            }
        }
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        trackOutputLocks(container);
    }

    public List<InputInventorySlot> getInputSlots() {
        return getMultiblock().getInputSlots();
    }

    public List<IInventorySlot> getCatalystSlots() {
        return getMultiblock().getCatalystSlots();
    }

    @Override
    public List<IInventorySlot> getOutputSlots() {
        return getMultiblock().getOutputSlotsForPort();
    }

    public List<IExtendedFluidTank> getInputFluidTanks() {
        return getMultiblock().getInputFluidTanks();
    }

    public List<IExtendedFluidTank> getAllInputFluidTanks() {
        return getMultiblock().getAllInputFluidTanks();
    }

    public List<IExtendedFluidTank> getOutputFluidTanks() {
        return getMultiblock().getOutputFluidTanks();
    }

    public List<IExtendedFluidTank> getAllOutputFluidTanks() {
        return getMultiblock().getAllOutputFluidTanks();
    }

    public List<IExtendedFluidTank> getActiveFluidTanks() {
        return getMultiblock().getActiveFluidTanks();
    }

    public int getFluidTankCount() {
        return getMultiblock().getFluidTankCount();
    }

    public int getCatalystSlotCount() {
        return getMultiblock().getCatalystSlotCount();
    }

    public long getEnergyPerTick() {
        return getMultiblock().getEnergyPerTick();
    }

    public double getScaledProgress() {
        return getMultiblock().getScaledProgress();
    }

    public boolean isEnergyStarved() {
        return getMultiblock().isEnergyStarved();
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        outputLocks.save(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        outputLocks = OutputLocks.load(tag);
    }
}
