package io.github.langqi99.mekanicalcreate.content;

import com.simibubi.create.AllBlocks;
import io.github.langqi99.mekanicalcreate.content.SimulationRecipeResolver.ExecutionPlan;
import io.github.langqi99.mekanicalcreate.registry.FactoryAddons;
import io.github.langqi99.mekanicalcreate.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.FloatingLong;
import mekanism.api.providers.IBlockProvider;
import mekanism.api.tier.BaseTier;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.sync.SyncableBoolean;
import mekanism.common.inventory.container.sync.SyncableFloatingLong;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registries.MekanismSounds;
import mekanism.common.tier.FactoryTier;
import mekanism.common.tile.component.ITileComponent;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.upgrade.MachineUpgradeData;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SimulationChamberBlockEntity extends TileEntityConfigurableMachine implements KineticMachine, OutputLockHost {
    private OutputLocks outputLocks = OutputLocks.NONE;
    public static final int INPUT_COUNT = 16;
    public static final int OUTPUT_COUNT = OutputLocks.COUNT;
    private static final long BASE_ENERGY_CAPACITY = 100_000L;
    private static final long BASE_ENERGY_USAGE = 100L;
    private static final int DEFAULT_DURATION = 100;

    private MachineEnergyContainer<SimulationChamberBlockEntity> energyContainer;
    private EnergyInventorySlot energySlot;
    private BasicInventorySlot moduleSlot;
    private BasicInventorySlot conditionSlot;
    private List<InputInventorySlot> inputSlots;
    private List<BasicInventorySlot> outputSlots;
    private int slotMultiplier;

    private int progress;
    private int duration = DEFAULT_DURATION;
    private int activeLaneCount;
    private int runningLaneCount;
    private boolean energyStarved;
    private boolean planDirty = true;
    private boolean schedulingNeeded = true;
    private boolean consumingPlanInputs;
    private long observedRecipeEpoch = SimulationRecipeResolver.cacheEpoch();
    private final RecipeLookupThrottle lookupThrottle = new RecipeLookupThrottle();
    private final List<LaneState> lanes = new ArrayList<>();
    private final MachineShaft shaft = new MachineShaft(this);

    public SimulationChamberBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlocks.SIMULATION_CHAMBER, pos, state);
    }

    public SimulationChamberBlockEntity(IBlockProvider blockProvider, BlockPos pos, BlockState state) {
        super(blockProvider, pos, state);

        configComponent = new TileComponentConfig(this, TransmissionType.ITEM, TransmissionType.ENERGY);
        configComponent.setupItemIOConfig(List.copyOf(inputSlots), List.copyOf(outputSlots), energySlot, false);
        ConfigInfo itemConfig = configComponent.getConfig(TransmissionType.ITEM);
        if (itemConfig != null) {
            itemConfig.addSlotInfo(DataType.EXTRA,
                    new InventorySlotInfo(true, true, List.of(moduleSlot, conditionSlot)));
            for (RelativeSide side : RelativeSide.values()) {
                itemConfig.setDataType(DataType.INPUT, side);
            }
            itemConfig.setDataType(DataType.OUTPUT, RelativeSide.RIGHT);
            itemConfig.setDataType(DataType.EXTRA, RelativeSide.BOTTOM);
            itemConfig.setDataType(DataType.ENERGY, RelativeSide.BACK);
        }
        ConfigInfo energyConfig = configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer);
        if (energyConfig != null) {
            for (RelativeSide side : RelativeSide.values()) {
                energyConfig.setDataType(DataType.INPUT, side);
            }
        }

        ejectorComponent = new TileComponentEjector(this);
        ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM);
    }

    public static FloatingLong getBaseEnergyCapacity() {
        return getBaseEnergyCapacity(null);
    }

    public static FloatingLong getBaseEnergyUsage() {
        return getBaseEnergyUsage(null);
    }

    public static FloatingLong getBaseEnergyCapacity(@Nullable BaseTier tier) {
        return FloatingLong.create(BASE_ENERGY_CAPACITY * getTierMultiplier(tier));
    }

    public static FloatingLong getBaseEnergyUsage(@Nullable BaseTier tier) {
        // Factory tiers add process lanes. They do not make every individual
        // operation intrinsically more expensive; running lanes are summed at
        // runtime just like Mekanism's own factories.
        return FloatingLong.create(BASE_ENERGY_USAGE);
    }

    private static long getTierMultiplier(@Nullable BaseTier tier) {
        if (tier == null) {
            return 1;
        }
        return switch (tier) {
            case BASIC -> 2;
            case ADVANCED -> 4;
            case ELITE -> 8;
            case ULTIMATE, CREATIVE -> 16;
        };
    }

    @NotNull
    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this::getDirection, this::getConfig);
        builder.addContainer(energyContainer = MachineEnergyContainer.input(this, listener));
        return builder.build();
    }

    // The shadow inventory must use the same limits as the real machine. Otherwise
    // shrinking an oversized stack during reservation can discard most of the copy.
    private InputInventorySlot inputSlot(IContentsListener listener, int x, int y) {
        if (slotMultiplier == 1) {
            return InputInventorySlot.at(listener, x, y);
        }
        return new InputInventorySlot(stack -> true, stack -> true, listener, x, y) {
            @Override
            public int getLimit(ItemStack stack) {
                return super.getLimit(stack) * slotMultiplier;
            }
        };
    }

    private BasicInventorySlot outputSlot(IContentsListener listener, int x, int y) {
        if (slotMultiplier == 1) {
            return OutputInventorySlot.at(listener, x, y);
        }
        return new BasicInventorySlot((stack, automation) -> true, (stack, automation) -> automation == AutomationType.INTERNAL,
                stack -> true, listener, x, y) {
            {
                setSlotType(ContainerSlotType.OUTPUT);
            }

            @Override
            public int getLimit(ItemStack stack) {
                return super.getLimit(stack) * slotMultiplier;
            }
        };
    }

    @NotNull
    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        slotMultiplier = FactoryAddons.extended().stream()
                .filter(factory -> getBlockType() == factory.block().getBlock())
                .mapToInt(FactoryAddons.Extended::slotMultiplier).findFirst().orElse(1);
        inputSlots = new ArrayList<>(INPUT_COUNT);
        outputSlots = new ArrayList<>(OUTPUT_COUNT);

        IContentsListener configurationListener = () -> {
            listener.onContentsChanged();
            lookupThrottle.clear();
            invalidatePlan();
        };
        IContentsListener inputListener = () -> {
            listener.onContentsChanged();
            onInputsChanged();
        };

        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this::getDirection, this::getConfig);
        moduleSlot = builder.addSlot(new BasicInventorySlot(1,
                BasicInventorySlot.alwaysTrueBi,
                BasicInventorySlot.alwaysTrueBi,
                this::isSupportedModule,
                configurationListener, 25, 24) {
        });
        conditionSlot = builder.addSlot(new BasicInventorySlot(1,
                (stack, automation) -> true,
                (stack, automation) -> isConditionModuleInstalled(),
                stack -> SimulationRecipeResolver.isCompatibleCondition(
                        moduleSlot.getStack(), stack),
                configurationListener, 25, 42) {
            @Override
            public InventoryContainerSlot createContainerSlot() {
                return new InventoryContainerSlot(this, 25, 42, ContainerSlotType.NORMAL,
                        null, null, this::setStackUnchecked) {
                    @Override
                    public boolean isActive() {
                        // Keep a populated slot reachable so the player can always
                        // remove its marker after changing the module.
                        return isConditionModuleInstalled() || !isEmpty();
                    }
                };
            }
        });

        for (int input = 0; input < INPUT_COUNT; input++) {
            int x = 51 + (input % 4) * 18;
            int y = 24 + (input / 4) * 18;
            inputSlots.add(builder.addSlot(inputSlot(inputListener, x, y)));
        }
        for (int output = 0; output < OUTPUT_COUNT; output++) {
            outputSlots.add(builder.addSlot(outputSlot(outputListener(listener), 154, 24 + output * 18)));
        }
        energySlot = builder.addSlot(EnergyInventorySlot.fillOrConvert(
                energyContainer, this::getLevel, listener, 6, 80));
        return builder.build();
    }

    @Override
    protected void onUpdateServer() {
        shaft.tick();
        super.onUpdateServer();
        energySlot.fillContainerOrConvert();
        shaft.charge(energyContainer);
        Level level = getLevel();
        if (level == null || !MekanismUtils.canFunction(this)) {
            runningLaneCount = 0;
            energyStarved = false;
            setActive(false);
            return;
        }

        ensureLaneCount();
        long recipeEpoch = SimulationRecipeResolver.cacheEpoch();
        if (observedRecipeEpoch != recipeEpoch) {
            observedRecipeEpoch = recipeEpoch;
            lookupThrottle.clear();
            lookupThrottle.deferUntil(level.getGameTime()
                    + Math.floorMod(getBlockPos().hashCode(), 5));
            invalidatePlan();
        }

        boolean waitedForLookup = scheduleLanes(level);
        boolean didWork = processLanes(level);
        updateClientLaneState();
        setActive(didWork);
        if (didWork || activeLaneCount > 0 || waitedForLookup) {
            markForSave();
        }
    }

    private boolean scheduleLanes(Level level) {
        boolean needsReservation = planDirty || hasEmptyLane() && schedulingNeeded;
        InputReservation reservation = null;
        if (needsReservation) {
            reservation = createInputReservation();
            validateLaneReservations(reservation);
            planDirty = false;
        }

        boolean waitedForLookup = false;
        if (hasEmptyLane() && schedulingNeeded) {
            if (lookupThrottle.shouldWait(level.getGameTime())) {
                waitedForLookup = true;
                if (lookupThrottle.isExplicitWait(level.getGameTime())) {
                    SimulationRecipeResolver.recordReloadDeferral();
                } else {
                    SimulationRecipeResolver.recordDebounceDeferral();
                }
            } else {
                if (reservation == null) {
                    reservation = createInputReservation();
                    validateLaneReservations(reservation);
                }
                fillEmptyLanes(level, reservation);
                lookupThrottle.resolved();
                schedulingNeeded = false;
            }
        }

        return waitedForLookup;
    }

    private void ensureLaneCount() {
        int target = getParallelProcessCount();
        while (lanes.size() < target) {
            lanes.add(new LaneState());
            schedulingNeeded = true;
        }
        while (lanes.size() > target) {
            lanes.remove(lanes.size() - 1);
            planDirty = true;
            schedulingNeeded = true;
        }
    }

    private boolean hasEmptyLane() {
        for (LaneState lane : lanes) {
            if (lane.plan == null) {
                return true;
            }
        }
        return false;
    }

    private InputReservation createInputReservation() {
        IContentsListener ignored = () -> {
        };
        List<BasicInventorySlot> items = new ArrayList<>(inputSlots.size());
        for (IInventorySlot inputSlot : inputSlots) {
            BasicInventorySlot snapshot = inputSlot(ignored, 0, 0);
            snapshot.setStack(inputSlot.getStack().copy());
            items.add(snapshot);
        }
        return new InputReservation(items);
    }

    private void validateLaneReservations(InputReservation reservation) {
        boolean[] valid = FactoryLanePolicy.reserveInOrder(lanes,
                lane -> {
                    ExecutionPlan reserved = lane.completionPlan != null
                            ? lane.completionPlan : lane.plan;
                    return reserved == null || reservation.reserve(reserved);
                });
        for (int lane = 0; lane < lanes.size(); lane++) {
            if (!valid[lane]) {
                lanes.get(lane).clear();
            }
        }
    }

    private IContentsListener outputListener(IContentsListener listener) {
        return () -> {
            listener.onContentsChanged();
            if (outputLocks != null && outputLocks.enabled()) {
                schedulingNeeded = true;
            }
        };
    }

    private void fillEmptyLanes(Level level, InputReservation reservation) {
        if (isFanModuleInstalled() && lanes.stream()
                .anyMatch(lane -> lane.plan != null && lane.plan.isFanProcessing())) {
            // A fan lane is already one whole batch. Do not let factory-tier
            // parallel lanes claim a fifth output group in the same cycle.
            return;
        }
        // Capacity belongs to the whole factory. Earlier lanes claim space first.
        FactoryOutputReservation space = outputLocks.enabled() ? outputReservation() : null;
        if (space != null) {
            for (LaneState lane : lanes) {
                ExecutionPlan pending = lane.completionPlan != null ? lane.completionPlan : lane.plan;
                if (pending != null) {
                    space.reserve(pending.itemResults(), pending.fluidResults());
                }
            }
        }
        for (LaneState lane : lanes) {
            if (lane.plan != null) {
                continue;
            }
            ExecutionPlan plan = null;
            if (space == null && lane.repeatPlan != null) {
                plan = lane.repeatPlan.repeat(level, reservation.items, List.of())
                        .orElse(null);
            }
            lane.repeatPlan = null;
            if (plan == null) {
                plan = SimulationRecipeResolver.resolve(
                        level, moduleSlot.getStack(), conditionSlot.getStack(),
                        reservation.items, List.of(), false, outputLocks, space).orElse(null);
            }
            if (plan == null || !reservation.reserve(plan)) {
                // Every later lane sees the same remaining pool, so another
                // full resolver pass cannot discover additional work.
                break;
            }
            if (space != null) {
                space.reserve(plan.itemResults(), plan.fluidResults());
            }
            lane.start(plan, adjustedDuration(plan), adjustedEnergy(plan));
            if (plan.isFanProcessing()) {
                break;
            }
        }
    }

    private boolean processLanes(Level level) {
        int operationLimit = FactoryAddons.operationsPerLane(this);
        InputReservation remaining = null;
        FactoryOutputReservation outputReservation = outputReservation();
        List<LaneState> runnable = new ArrayList<>(lanes.size());
        FloatingLong requestedEnergy = FloatingLong.ZERO;
        FloatingLong availableEnergy = energyContainer.getEnergy();
        boolean starved = false;
        for (int laneIndex = 0; laneIndex < lanes.size(); laneIndex++) {
            LaneState lane = lanes.get(laneIndex);
            if (lane.plan == null) {
                lane.status = LaneStatus.IDLE;
                continue;
            }
            // Allocate the shared energy pool in stable lane order, but do not
            // let one expensive lane prevent a later, cheaper independent lane
            // from using energy that is actually available.
            FloatingLong energy = lane.energyPerTick;
            boolean hasEnergy = !availableEnergy.smallerThan(energy);
            boolean finishing = lane.progress + 1 >= lane.duration;
            ExecutionPlan executionPlan = lane.completionPlan != null
                    ? lane.completionPlan : lane.plan;
            if (hasEnergy && FanProcessingPolicy.shouldSnapshotAtCompletion(
                    lane.plan.isFanProcessing(), finishing,
                    lane.completionPlan != null)) {
                executionPlan = SimulationRecipeResolver.resolveFanCompletion(
                        level, moduleSlot.getStack(), conditionSlot.getStack(),
                        inputSlots, outputReservation.itemStacks(), false, outputLocks).orElse(null);
                if (executionPlan == null) {
                    lane.clear();
                    planDirty = true;
                    schedulingNeeded = true;
                    continue;
                }
                // Lock the completion snapshot. If outputs are blocked, the
                // same rolls and capacity-bounded input amount are retried.
                lane.completionPlan = executionPlan;
            }
            if (!hasEnergy) {
                requestedEnergy = requestedEnergy.add(energy);
                lane.status = LaneStatus.ENERGY_STARVED;
                starved = true;
                continue;
            }
            boolean stacking = operationLimit > 1 && !lane.plan.isFanProcessing();
            if ((stacking || lane.plan.operations() > 1 || FanProcessingPolicy.shouldReserveOutputsBeforeProgress(
                    lane.plan.isFanProcessing(), finishing))
                    && !outputReservation.reserve(
                    executionPlan.itemResults(), executionPlan.fluidResults())) {
                lane.progress = FanProcessingPolicy.progressAfterOutputBlock(
                        lane.plan.isFanProcessing(), lane.progress);
                lane.status = LaneStatus.OUTPUT_BLOCKED;
                continue;
            }
            // Each physical lane already owns its first operation. Add copies only
            // from unclaimed inputs, once, when the lane can actually start.
            if (stacking && !lane.started && availableEnergy.divideToInt(energy) >= 2) {
                if (remaining == null) {
                    remaining = createInputReservation();
                    validateLaneReservations(remaining);
                }
                int limit = (int) Math.min(operationLimit, availableEnergy.divideToInt(energy));
                lane.plan = lane.plan.stack(level, remaining.items, List.of(), limit, outputReservation);
                energy = energy.multiply(lane.plan.operations());
                lane.energyPerTick = energy;
            }
            requestedEnergy = requestedEnergy.add(energy);
            lane.status = LaneStatus.RUNNING;
            runnable.add(lane);
            availableEnergy = availableEnergy.subtract(energy);
        }

        boolean didWork = false;
        for (LaneState lane : runnable) {
            FloatingLong energy = lane.energyPerTick;
            if (energyContainer.extract(energy, Action.SIMULATE,
                    AutomationType.INTERNAL).smallerThan(energy)) {
                lane.status = LaneStatus.ENERGY_STARVED;
                starved = true;
                continue;
            }
            energyContainer.extract(energy, Action.EXECUTE, AutomationType.INTERNAL);
            lane.started = true;
            lane.progress++;
            didWork = true;
            if (lane.progress < lane.duration) {
                continue;
            }
            ExecutionPlan completed = lane.completionPlan != null
                    ? lane.completionPlan : lane.plan;
            List<? extends IExtendedFluidTank> fluids = List.of();
            if (!completed.stillValid(inputSlots, fluids)
                    || !outputReservation().canFit(completed.itemResults(), completed.fluidResults())) {
                lane.clear();
                planDirty = true;
                continue;
            }
            consumingPlanInputs = true;
            try {
                completed.consume(inputSlots, fluids);
            } finally {
                consumingPlanInputs = false;
            }
            outputLocks.insert(outputSlots, completed.itemResults());
            lane.complete(completed);
            planDirty = true;
            lookupThrottle.clear();
        }
        energyStarved = starved;
        energyContainer.setEnergyPerTick(requestedEnergy.isZero() ? adjustedIdleEnergyUsage() : requestedEnergy);
        return didWork;
    }

    private int adjustedDuration(ExecutionPlan plan) {
        return Math.max(1, MekanismUtils.getTicks(this, plan.duration()));
    }

    private FloatingLong adjustedEnergy(ExecutionPlan plan) {
        FloatingLong adjusted = MekanismUtils.getEnergyPerTick(this,
                FloatingLong.create(Math.max(1, plan.energyPerTick())));
        return adjusted.isZero() ? FloatingLong.ONE : adjusted;
    }

    private FloatingLong adjustedIdleEnergyUsage() {
        FloatingLong adjusted = MekanismUtils.getEnergyPerTick(this,
                FloatingLong.create(BASE_ENERGY_USAGE));
        return adjusted.isZero() ? FloatingLong.ONE : adjusted;
    }

    private void updateClientLaneState() {
        activeLaneCount = 0;
        runningLaneCount = 0;
        LaneState display = null;
        double bestProgress = 0;
        for (LaneState lane : lanes) {
            if (lane.plan == null) {
                continue;
            }
            activeLaneCount++;
            if (lane.status == LaneStatus.RUNNING) {
                runningLaneCount++;
            }
            double scaled = lane.duration <= 0 ? 0 : lane.progress / (double) lane.duration;
            if (display == null || scaled > bestProgress) {
                display = lane;
                bestProgress = scaled;
            }
        }
        if (display == null) {
            progress = 0;
            duration = DEFAULT_DURATION;
            if (!energyContainer.getEnergyPerTick().equals(adjustedIdleEnergyUsage())) {
                resetEnergyUsage();
            }
        } else {
            progress = display.progress;
            duration = display.duration;
        }
    }

    private FactoryOutputReservation outputReservation() {
        return new FactoryOutputReservation(outputLocks, slotMultiplier, outputSlots,
                List.of());
    }

    private void invalidatePlan() {
        for (LaneState lane : lanes) {
            lane.clear();
        }
        planDirty = true;
        schedulingNeeded = true;
        progress = 0;
        duration = DEFAULT_DURATION;
        activeLaneCount = 0;
        runningLaneCount = 0;
        energyStarved = false;
        resetEnergyUsage();
        if (getLevel() != null) {
            markForSave();
        }
    }

    private void onInputsChanged() {
        planDirty = true;
        schedulingNeeded = true;
        for (LaneState lane : lanes) {
            lane.repeatPlan = null;
            if (!consumingPlanInputs && lane.plan != null) {
                lane.reselectAfterCompletion = true;
            }
        }
        Level level = getLevel();
        if (level != null) {
            lookupThrottle.inputChanged(level.getGameTime());
        }
    }

    private void resetEnergyUsage() {
        energyContainer.setEnergyPerTick(adjustedIdleEnergyUsage());
    }

    public boolean isFanModuleInstalled() {
        return moduleSlot.getStack().is(AllBlocks.ENCASED_FAN.asItem());
    }

    public boolean isConditionModuleInstalled() {
        return isFanModuleInstalled()
                || CreateSifterCompat.isSifterModule(moduleSlot.getStack());
    }

    public BasicInventorySlot getModuleSlot() {
        return moduleSlot;
    }

    public BasicInventorySlot getConditionSlot() {
        return conditionSlot;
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
                lookupThrottle.clear();
                invalidatePlan();
            }
        }
    }

    @Override
    public List<BasicInventorySlot> getOutputSlots() {
        return List.copyOf(outputSlots);
    }

    public List<InputInventorySlot> getInputSlots() {
        return List.copyOf(inputSlots);
    }

    public MachineEnergyContainer<SimulationChamberBlockEntity> getEnergyContainer() {
        return energyContainer;
    }

    public int getParallelProcessCount() {
        for (FactoryAddons.Extended factory : FactoryAddons.extended()) {
            if (getBlockType() == factory.block().getBlock()) {
                return factory.processes();
            }
        }
        return processCountFor(Attribute.getTier(getBlockType(), FactoryTier.class));
    }

    static int processCountFor(@Nullable FactoryTier tier) {
        return FactoryLanePolicy.processCount(tier == null ? 0 : tier.processes);
    }

    public int getActiveLaneCount() {
        return activeLaneCount;
    }

    public int getRunningLaneCount() {
        return runningLaneCount;
    }

    public double getScaledProgress() {
        return duration <= 0 ? 0 : progress / (double) duration;
    }

    public boolean isEnergyStarved() {
        return energyStarved;
    }

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        trackOutputLocks(container);
        container.track(SyncableInt.create(() -> progress, value -> progress = value));
        container.track(SyncableInt.create(() -> duration, value -> duration = value));
        container.track(SyncableInt.create(() -> activeLaneCount, value -> activeLaneCount = value));
        container.track(SyncableInt.create(() -> runningLaneCount, value -> runningLaneCount = value));
        container.track(SyncableBoolean.create(() -> energyStarved, value -> energyStarved = value));
        container.track(SyncableFloatingLong.create(energyContainer::getEnergyPerTick,
                energyContainer::setEnergyPerTick));
    }

    @Override
    public List<Component> getInfo(Upgrade upgrade) {
        return FactoryAddons.upgradeInfo(this, upgrade, super.getInfo(upgrade));
    }

    @Override
    public void recalculateUpgrades(Upgrade upgrade) {
        super.recalculateUpgrades(upgrade);
        if (upgrade != Upgrade.SPEED && upgrade != Upgrade.ENERGY) {
            return;
        }
        for (LaneState lane : lanes) {
            if (lane.plan == null) {
                continue;
            }
            if (upgrade == Upgrade.SPEED) {
                int oldDuration = lane.duration;
                int newDuration = adjustedDuration(lane.plan);
                lane.progress = oldDuration <= 0 ? 0 : Math.min(newDuration - 1,
                        (int) Math.floor(lane.progress * (double) newDuration / oldDuration));
                lane.duration = newDuration;
            }
            FloatingLong unitCost = adjustedEnergy(lane.plan);
            if (lane.plan.operations() > 1 && unitCost.multiply(lane.plan.operations()).greaterThan(energyContainer.getMaxEnergy())) {
                // If energy upgrades were removed, the previous batch may no longer fit the buffer.
                lane.clear();
                planDirty = true;
                schedulingNeeded = true;
            } else {
                lane.energyPerTick = unitCost.multiply(lane.plan.operations());
            }
        }
        updateClientLaneState();
    }

    @Override
    public MachineShaft shaft() {
        return shaft;
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        shaft.setLevel(level);
    }

    @Override
    public void setBlockState(BlockState state) {
        shaft.updateBlockState(state);
        super.setBlockState(state);
    }

    @Override
    public void onChunkUnloaded() {
        shaft.onChunkUnloaded();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        shaft.setRemoved();
        super.setRemoved();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        shaft.clearRemoved();
    }

    @Override
    protected void onUpdateClient() {
        super.onUpdateClient();
        shaft.tick();
    }

    @Override
    public CompoundTag getReducedUpdateTag() {
        CompoundTag tag = super.getReducedUpdateTag();
        shaft.saveToMachine(tag, true);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        shaft.loadFromMachine(tag, true);
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        outputLocks.save(tag);
        tag.putInt("Progress", progress);
        tag.putInt("Duration", duration);
        shaft.saveToMachine(tag, false);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        outputLocks = OutputLocks.load(tag);
        shaft.loadFromMachine(tag, false);
        // Active plans are deliberately ephemeral. Re-resolve after a reload so a
        // datapack recipe change can never finish an old operation.
        progress = 0;
        duration = DEFAULT_DURATION;
        lanes.clear();
        activeLaneCount = 0;
        runningLaneCount = 0;
        energyStarved = false;
        planDirty = true;
        schedulingNeeded = true;
        lookupThrottle.clear();
        resetEnergyUsage();
    }

    @NotNull
    @Override
    public MachineUpgradeData getUpgradeData() {
        List<IInventorySlot> storedInputs = new ArrayList<>(INPUT_COUNT + 2);
        storedInputs.add(moduleSlot);
        storedInputs.add(conditionSlot);
        storedInputs.addAll(inputSlots);
        List<IInventorySlot> storedOutputs = new ArrayList<>(outputSlots);
        return new SimulationChamberUpgradeData(redstone, getControlType(), energyContainer,
                new int[]{progress}, energySlot, storedInputs, storedOutputs, getComponents(), outputLocks);
    }

    @Override
    public void parseUpgradeData(@NotNull IUpgradeData upgradeData) {
        if (!(upgradeData instanceof SimulationChamberUpgradeData data)
                || data.inputSlotData.size() != INPUT_COUNT + 2
                || data.outputSlotData.size() != OUTPUT_COUNT) {
            super.parseUpgradeData(upgradeData);
            return;
        }
        outputLocks = data.outputLocks;
        redstone = data.redstone;
        setControlType(data.controlType);
        energySlot.deserializeNBT(data.energySlotData);
        moduleSlot.deserializeNBT(data.inputSlotData.get(0));
        conditionSlot.deserializeNBT(data.inputSlotData.get(1));
        for (int index = 0; index < INPUT_COUNT; index++) {
            inputSlots.get(index).deserializeNBT(data.inputSlotData.get(index + 2));
        }
        for (int index = 0; index < OUTPUT_COUNT; index++) {
            outputSlots.get(index).deserializeNBT(data.outputSlotData.get(index));
        }
        for (ITileComponent component : getComponents()) {
            component.read(data.components);
        }
        energyContainer.setEnergy(data.storedEnergy);
        progress = 0;
        duration = DEFAULT_DURATION;
        lanes.clear();
        activeLaneCount = 0;
        runningLaneCount = 0;
        energyStarved = false;
        planDirty = true;
        schedulingNeeded = true;
        lookupThrottle.clear();
        resetEnergyUsage();
        Level level = getLevel();
        if (level != null && !level.isClientSide()) {
            level.playSound(null, getBlockPos(), MekanismSounds.HYDRAULIC.get(),
                    SoundSource.BLOCKS, 0.8F, 1.0F);
        }
    }

    private record InputReservation(List<BasicInventorySlot> items) {
        private boolean reserve(ExecutionPlan plan) {
            if (!plan.stillValid(items, List.of())) {
                return false;
            }
            plan.consume(items, List.of());
            return true;
        }
    }

    private enum LaneStatus {
        IDLE,
        RUNNING,
        OUTPUT_BLOCKED,
        ENERGY_STARVED
    }

    private static final class LaneState {
        @Nullable
        private ExecutionPlan plan;
        @Nullable
        private ExecutionPlan repeatPlan;
        @Nullable
        private ExecutionPlan completionPlan;
        private boolean reselectAfterCompletion;
        // Speed changes can round positive progress down to zero. Only a new
        // operation may reserve a batch and multiply the per-operation cost.
        private boolean started;
        private int progress;
        private int duration = DEFAULT_DURATION;
        private FloatingLong energyPerTick = FloatingLong.create(BASE_ENERGY_USAGE);
        private LaneStatus status = LaneStatus.IDLE;

        private void start(ExecutionPlan plan, int duration, FloatingLong energyPerTick) {
            this.plan = plan;
            this.completionPlan = null;
            this.started = false;
            this.progress = 0;
            this.duration = duration;
            this.energyPerTick = energyPerTick;
            this.status = LaneStatus.RUNNING;
        }

        private void complete(ExecutionPlan completed) {
            repeatPlan = reselectAfterCompletion ? null : completed;
            clearActive();
        }

        private void clear() {
            clearActive();
            repeatPlan = null;
        }

        private void clearActive() {
            plan = null;
            completionPlan = null;
            reselectAfterCompletion = false;
            progress = 0;
            duration = DEFAULT_DURATION;
            energyPerTick = FloatingLong.create(BASE_ENERGY_USAGE);
            status = LaneStatus.IDLE;
        }
    }

    private boolean isSupportedModule(ItemStack stack) {
        boolean common = stack.is(AllBlocks.DEPLOYER.asItem())
                || stack.is(AllBlocks.MECHANICAL_SAW.asItem())
                || stack.is(AllBlocks.MECHANICAL_PRESS.asItem())
                || stack.is(AllBlocks.MILLSTONE.asItem())
                || stack.is(AllBlocks.CRUSHING_WHEEL.asItem())
                || stack.is(AllBlocks.ENCASED_FAN.asItem())
                || stack.is(AllBlocks.MECHANICAL_CRAFTER.asItem());
        Level level = getLevel();
        return common || level != null
                && SimulationRecipeResolver.isSupportedModule(level, stack, false);
    }

}
