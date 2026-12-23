package io.github.langqi99.mekanicalcreate.registry;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AECableType;
import com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost;
import com.beipuo.mekenergistics.api.upgrade.MePatternAutomation;
import com.beipuo.mekenergistics.blockentity.api.AeOutputMode;
import com.beipuo.mekenergistics.blockentity.support.AbstractMeAeSupport;
import com.beipuo.mekenergistics.upgrade.MePatternAutomationProfiles;
import com.beipuo.mekenergistics.upgrade.MePatternAutomationRuntimes;
import com.beipuo.mekenergistics.upgrade.MeUpgradeMachineProfile;
import com.beipuo.mekenergistics.upgrade.MeUpgradeRecipeMachineAdapter;
import com.beipuo.mekenergistics.upgrade.MeUpgradeRecipeMachineRuntime;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryControllerBlockEntity;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryMultiblockData;
import io.github.langqi99.mekanicalcreate.content.OutputLockHost;
import io.github.langqi99.mekanicalcreate.content.RecipeTarget;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import java.lang.reflect.Method;
import java.util.List;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Mek Energistics owns the grid node, cards, pattern inventory and their persistence. */
final class MeFactories {
    private MeFactories() {
    }

    static void register() {
        MePatternAutomation.registerBlock(ModBlocks.SIMULATION_CHAMBER.getId());
        MePatternAutomation.registerBlock(ModBlocks.BASIC_MEKANICAL_FACTORY.getId());
        MePatternAutomation.registerBlock(ModBlocks.ADVANCED_MEKANICAL_FACTORY.getId());
        MePatternAutomation.registerBlock(ModBlocks.ELITE_MEKANICAL_FACTORY.getId());
        MePatternAutomation.registerBlock(ModBlocks.ULTIMATE_MEKANICAL_FACTORY.getId());
        FactoryAddons.extended().forEach(factory -> MePatternAutomation.registerBlock(factory.block().getId()));
        MePatternAutomation.registerBlock(ModBlocks.FLUID_MEKANICAL_FACTORY.getId());
    }

    static SimulationChamberBlockEntity machine(BlockRegistryObject<?, ?> block, BlockPos pos, BlockState state) {
        return new Chamber(block, pos, state);
    }

    static MekanicalFactoryControllerBlockEntity controller(BlockPos pos, BlockState state) {
        return new Controller(pos, state);
    }

    // 3.x keeps pending inputs in the smart queue. 4.x exposes a separate input buffer.
    private static final Method HAS_BUFFER = bufferCheck();

    private static Method bufferCheck() {
        try {
            return AbstractMeAeSupport.class.getMethod("hasBufferedInputs");
        } catch (NoSuchMethodException olderVersion) {
            return null;
        }
    }

    private interface Host extends IMePatternAutomationHost, MeUpgradeRecipeMachineAdapter, OutputLockHost {
        @Override
        default AECableType getCableConnectionType(Direction side) {
            return AECableType.SMART;
        }

        @Override
        default MeUpgradeRecipeMachineRuntime getOrCreateMeUpgradeRuntime() {
            return MePatternAutomationRuntimes.getOrCreate((TileEntityMekanism) this);
        }

        @Override
        default MeUpgradeRecipeMachineRuntime getExistingMeUpgradeRuntime() {
            return MePatternAutomationRuntimes.getExisting((TileEntityMekanism) this);
        }

        @Override
        default MeUpgradeMachineProfile<?> getMeUpgradeProfile() {
            return MePatternAutomationProfiles.forTile((TileEntityMekanism) this);
        }

        @Override
        default boolean meSupportsPatternAutomation() {
            return true;
        }

        @Override
        default boolean isBusy() {
            return MeUpgradeRecipeMachineAdapter.super.isBusy()
                    || getPatternTarget() == RecipeTarget.ANY && hasIngredients();
        }

        // Only bind work after the provider accepts this exact dispatch. A pattern
        // sitting in its inventory must never divert an unrelated manual craft.
        @Override
        default boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
            if (pattern == null || pattern.getOutputs().isEmpty() || !isMeUpgradeActive()) {
                return false;
            }
            RecipeTarget target = switch (pattern.getPrimaryOutput().what()) {
                case AEItemKey item -> RecipeTarget.of(item.toStack(1));
                case AEFluidKey fluid -> RecipeTarget.of(fluid.toStack(1));
                default -> RecipeTarget.ANY;
            };
            if (target == RecipeTarget.ANY || !target.hasDestination(getOutputLocks())) {
                return false;
            }
            // Keep one output per batch, including inputs still buffered in the ME network.
            RecipeTarget current = getPatternTarget();
            if (current == RecipeTarget.ANY ? hasIngredients() : !current.equals(target)) {
                return false;
            }
            if (!MeUpgradeRecipeMachineAdapter.super.pushPattern(pattern, inputs)) {
                return false;
            }
            setPatternTarget(target);
            return true;
        }

        private boolean hasIngredients() {
            return mePatternItemInputs().stream().anyMatch(slot -> !slot.isEmpty())
                    || mePatternFluidInputs().stream().anyMatch(tank -> !tank.isEmpty());
        }

        default void finishOrderIfDrained() {
            if (getPatternTarget() == RecipeTarget.ANY || hasIngredients()) {
                return;
            }
            var support = getRecipeAeSupport();
            try {
                if (!support.isPatternBusy() && (HAS_BUFFER == null || !((boolean) HAS_BUFFER.invoke(support)))) {
                    setPatternTarget(RecipeTarget.ANY);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot read ME pattern input buffer", e);
            }
        }
    }

    private static final class Chamber extends SimulationChamberBlockEntity implements Host {
        Chamber(BlockRegistryObject<?, ?> block, BlockPos pos, BlockState state) {
            super(block, pos, state);
            setAeOutputMode(AeOutputMode.ITEMS);
        }

        @Override
        protected boolean onUpdateServer() {
            boolean changed = super.onUpdateServer();
            finishOrderIfDrained();
            return changed;
        }

        @Override
        public List<IInventorySlot> mePatternItemInputs() {
            return List.copyOf(getInputSlots());
        }

        @Override
        public List<IInventorySlot> mePatternItemOutputs() {
            return List.copyOf(getOutputSlots());
        }

        @Override
        public List<IInventorySlot> mePersistentItemInputs() {
            return List.of(getModuleSlot(), getConditionSlot());
        }

        @Override
        public IEnergyContainer meEnergyContainer() {
            return getEnergyContainer();
        }

        @Override
        public boolean meIsBusy() {
            return getActive() || getActiveLaneCount() > 0;
        }
    }

    private static final class Controller extends MekanicalFactoryControllerBlockEntity implements Host {
        private MekanicalFactoryMultiblockData lastStructure;
        private int lastTankCount;

        Controller(BlockPos pos, BlockState state) {
            super(pos, state);
            // The addon's generic default omits fluids. A saved player preference
            // is loaded after construction and takes precedence over this default.
            setAeOutputMode(AeOutputMode.ITEMS_FLUIDS);
        }

        @Override
        protected boolean onUpdateServer() {
            boolean changed = super.onUpdateServer();
            // ME caches port objects, which belong to the formed structure, not the controller.
            var structure = getMultiblock().isFormed() ? getMultiblock() : null;
            int tanks = structure == null ? 0 : structure.getFluidTankCount();
            if (structure != lastStructure || tanks != lastTankCount) {
                getRecipeAeSupport().invalidatePatternIoCache();
                lastStructure = structure;
                lastTankCount = tanks;
            }
            if (structure != null) {
                finishOrderIfDrained();
            }
            return changed;
        }

        @Override
        public boolean isPatternBusy() {
            return !getMultiblock().isFormed();
        }

        @Override
        public List<IInventorySlot> mePatternItemInputs() {
            return getMultiblock().isFormed() ? List.copyOf(getInputSlots()) : List.of();
        }

        @Override
        public List<IInventorySlot> mePatternItemOutputs() {
            return getMultiblock().isFormed() ? getOutputSlots() : List.of();
        }

        @Override
        public List<IInventorySlot> mePersistentItemInputs() {
            return getMultiblock().isFormed() ? getMultiblock().getCatalystSlotsForPort() : List.of();
        }

        @Override
        public List<IExtendedFluidTank> mePatternFluidInputs() {
            return getMultiblock().isFormed() ? getInputFluidTanks() : List.of();
        }

        @Override
        public List<IExtendedFluidTank> mePatternFluidOutputs() {
            return getMultiblock().isFormed() ? getOutputFluidTanks() : List.of();
        }

        @Override
        public IEnergyContainer meEnergyContainer() {
            return getEnergyContainer();
        }

        @Override
        public boolean meIsBusy() {
            return !getMultiblock().isFormed() || getActive();
        }
    }
}
