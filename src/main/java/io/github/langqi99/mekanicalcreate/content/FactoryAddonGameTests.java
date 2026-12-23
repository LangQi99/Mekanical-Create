package io.github.langqi99.mekanicalcreate.content;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.registry.FactoryAddons;
import io.github.langqi99.mekanicalcreate.registry.ModBlocks;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.api.inventory.IInventorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MekanicalCreate.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactoryAddonGameTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private FactoryAddonGameTests() {
    }

    @GameTest(template = "empty")
    public static void factoryTierLimitsAndPersistence(GameTestHelper helper) {
        var iron = new ItemStack(Items.IRON_INGOT);
        var tool = new ItemStack(Items.IRON_SWORD);
        var tiers = List.of(ModBlocks.SIMULATION_CHAMBER, ModBlocks.BASIC_MEKANICAL_FACTORY,
                ModBlocks.ADVANCED_MEKANICAL_FACTORY, ModBlocks.ELITE_MEKANICAL_FACTORY,
                ModBlocks.ULTIMATE_MEKANICAL_FACTORY);
        for (int i = 0; i < tiers.size(); i++) {
            helper.setBlock(POS, tiers.get(i).getBlock());
            SimulationChamberBlockEntity tile = (SimulationChamberBlockEntity) helper.getBlockEntity(POS);
            GameTestChecks.equal(helper, tile.getParallelProcessCount(), i * 2 + 1, "original lane count");
            GameTestChecks.equal(helper, FactoryAddons.operationsPerLane(tile), 1, "original operations per lane");
            GameTestChecks.equal(helper, tile.getInputSlots().get(0).getLimit(iron), 64, "original input");
            GameTestChecks.equal(helper, tile.getOutputSlots().get(0).getLimit(tool), 1, "original output");
        }
        if (!FactoryAddons.extended().isEmpty()) {
            GameTestChecks.equal(helper, FactoryAddons.extended().size(), 4, "missing Extras tiers");
        }
        for (int i = 0; i < FactoryAddons.extended().size(); i++) {
            helper.setBlock(POS, Blocks.AIR);
            helper.setBlock(POS, FactoryAddons.extended().get(i).block().getBlock());
            SimulationChamberBlockEntity tile = (SimulationChamberBlockEntity) helper.getBlockEntity(POS);
            GameTestChecks.equal(helper, tile.getParallelProcessCount(), 11 + 2 * i, "Extras parallelism");
            int limit = 512 << i;
            for (var slot : tile.getInputSlots()) {
                GameTestChecks.equal(helper, slot.getLimit(iron), limit, "Extras input");
                GameTestChecks.equal(helper, slot.getLimit(tool), 8 << i, "Extras unstackable input");
            }
            for (var slot : tile.getOutputSlots()) {
                GameTestChecks.equal(helper, slot.getLimit(iron), limit, "Extras output");
                GameTestChecks.equal(helper, slot.getLimit(tool), 8 << i, "Extras unstackable output");
            }
            var input = tile.getInputSlots().get(0);
            var output = tile.getOutputSlots().get(3);
            input.setStack(iron.copyWithCount(limit));
            output.setStack(iron.copyWithCount(limit - 1));
            tile.setOutputLocks(OutputLocks.NONE.with(3, Items.IRON_INGOT));
            var tag = tile.saveWithoutMetadata();
            input.setEmpty();
            output.setEmpty();
            tile.load(tag);
            GameTestChecks.equal(helper, input.getCount(), limit, "lost input on reload");
            GameTestChecks.equal(helper, output.getCount(), limit - 1, "lost output on reload");
            if (i + 1 < FactoryAddons.extended().size()) {
                var data = tile.getUpgradeData();
                helper.setBlock(POS, FactoryAddons.extended().get(i + 1).block().getBlock());
                SimulationChamberBlockEntity next = (SimulationChamberBlockEntity) helper.getBlockEntity(POS);
                next.parseUpgradeData(data);
                GameTestChecks.equal(helper, next.getInputSlots().get(0).getCount(), limit, "input after upgrade");
                GameTestChecks.equal(helper, next.getOutputSlots().get(3).getCount(), limit - 1, "output after upgrade");
                GameTestChecks.equal(helper, next.getOutputLocks().get(3), Items.IRON_INGOT, "lock after upgrade");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stackUpgradesChangeBatchSizeOnly(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        GameTestChecks.equal(helper, Upgrade.valueOf("STACK").getMax(), FactorySpeedSchedule.MAX_STACK_CORES, "Extras cap");
        for (int cards = 0; cards <= 6; cards++) {
            int batch = 17 << cards;
            var tile = press(helper, cards, batch + 1);
            GameTestChecks.equal(helper, FactoryAddons.operationsPerLane(tile), 1 << cards, "stack limit");
            runPress(helper, tile, 100, batch, 128);
            GameTestChecks.equal(helper, inputs(tile), 1, "extra input consumed");
        }
        var tile = press(helper, 6, 1);
        runPress(helper, tile, 100, 1, 128);
        tile = press(helper, 6, 1088);
        tile.getComponent().addUpgrades(Upgrade.SPEED, 8);
        tile.getComponent().addUpgrades(Upgrade.ENERGY, 8);
        runPress(helper, tile, 10, 1088, 1280);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stackUpgradesRespectLocksPowerAndMaterials(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        var tile = press(helper, 6, 1088);
        tile.setOutputLocks(OutputLocks.NONE.with(2, AllItems.IRON_SHEET.asItem()));
        tile.getOutputSlots().get(2).setStack(AllItems.IRON_SHEET.asStack(3264));
        var energy = tile.getEnergyContainer();
        tile.onUpdateServer();
        GameTestChecks.equal(helper, inputs(tile), 1088, "consumed without power");
        runPress(helper, tile, 100, 832, 128);
        GameTestChecks.equal(helper, tile.getOutputSlots().get(2).getCount(), 4096, "locked slot not filled");
        GameTestChecks.equal(helper, inputs(tile), 256, "wrong consumption at capacity");
        long blocked = energy.getEnergy().longValue();
        tile.onUpdateServer();
        GameTestChecks.equal(helper, energy.getEnergy().longValue(), blocked, "blocked cycle consumed energy");
        GameTestChecks.equal(helper, inputs(tile), 256, "blocked cycle consumed material");
        tile.getOutputSlots().get(2).setEmpty();
        runPress(helper, tile, 100, 256, 128);
        GameTestChecks.equal(helper, inputs(tile), 0, "remaining materials were not consumed");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void partiallyPoweredStackDoesNotGainFreeWork(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        var tile = press(helper, 6, 1024);
        var energy = tile.getEnergyContainer();
        for (int tick = 0; tick < 100; tick++) {
            energy.setEnergy(mekanism.api.math.FloatingLong.create(3 * 128 + 1));
            tile.onUpdateServer();
            GameTestChecks.equal(helper, energy.getEnergy().longValue(), 1L, "only three operations are powered");
        }
        GameTestChecks.equal(helper, outputs(tile), 3, "underpowered batch");
        GameTestChecks.equal(helper, inputs(tile), 1021, "underpowered consumption");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stackingChangesApplyToTheNextBatch(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        var tile = press(helper, 0, 300);
        var energy = tile.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        for (int tick = 0; tick < 100; tick++) {
            if (tick == 25) {
                tile.getComponent().addUpgrades(Upgrade.valueOf("STACK"), 6);
            }
            tile.onUpdateServer();
        }
        GameTestChecks.equal(helper, outputs(tile), 17, "upgraded an already paid cycle");
        GameTestChecks.equal(helper, energy.getMaxEnergy().longValue() - energy.getEnergy().longValue(), 17L * 128 * 100, "original cost");
        tile.getOutputSlots().get(0).setEmpty();
        runPress(helper, tile, 100, 283, 128);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void speedUpgradeCannotBillAnExistingBatchTwice(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        var tile = press(helper, 6, 256);
        var energy = tile.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        tile.onUpdateServer();
        GameTestChecks.equal(helper, energy.getMaxEnergy().longValue() - energy.getEnergy().longValue(), 256L * 128, "initial batch");
        // Rounding the old 1/100 progress onto 10 ticks gives zero again.
        tile.getComponent().addUpgrades(Upgrade.SPEED, 8);
        runPress(helper, tile, 10, 256, 12_800);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stackedRecipesRespectWholeOutputsAndInputRatios(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        var tile = press(helper, 6, 1);
        tile.getInputSlots().get(0).setStack(new ItemStack(Items.GOLD_INGOT, 456));
        tile.getModuleSlot().setStack(AllBlocks.MECHANICAL_CRAFTER.asStack());
        tile.setOutputLocks(OutputLocks.NONE.with(3, Items.GOLD_NUGGET));
        finishOneCycle(helper, tile);
        GameTestChecks.equal(helper, tile.getOutputSlots().get(3).getCount(), 4095, "partial nine-nugget result");
        GameTestChecks.equal(helper, inputs(tile), 1, "insufficient space for final result");
        tile.getOutputSlots().get(3).setEmpty();
        tile.getInputSlots().get(0).setStack(new ItemStack(Items.GOLD_INGOT, 4096));
        tile.getInputSlots().get(1).setStack(new ItemStack(Items.GOLD_INGOT, 4096));
        tile.setOutputLocks(OutputLocks.NONE.with(3, Items.GOLD_BLOCK));
        finishOneCycle(helper, tile);
        GameTestChecks.equal(helper, tile.getOutputSlots().get(3).getCount(), 910, "nine-to-one recipe");
        GameTestChecks.equal(helper, inputs(tile), 2, "wrong remainder across slots");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fansUseTheExpandedSlotsOnce(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        var tile = press(helper, 6, 1);
        tile.getInputSlots().get(0).setStack(new ItemStack(Items.RAW_IRON, 256));
        tile.setOutputLocks(OutputLocks.NONE.with(0, Items.IRON_INGOT));
        tile.getModuleSlot().setStack(AllBlocks.ENCASED_FAN.asStack());
        tile.getConditionSlot().setStack(new ItemStack(Items.LAVA_BUCKET));
        var energy = tile.getEnergyContainer();
        energy.setEnergy(energy.getMaxEnergy());
        int ticks = FanProcessingPolicy.batchDuration(256);
        for (int tick = 1; tick <= ticks; tick++) {
            tile.onUpdateServer();
            if (tick < ticks) {
                GameTestChecks.equal(helper, outputs(tile), 0, "accelerated fan batch");
            }
        }
        GameTestChecks.equal(helper, outputs(tile), 256, "fan did not use enlarged output");
        GameTestChecks.equal(helper, inputs(tile), 0, "fan consumed only one vanilla stack");
        helper.succeed();
    }

    private static void finishOneCycle(GameTestHelper helper, SimulationChamberBlockEntity tile) {
        for (int tick = 0; tick < 600 && outputs(tile) == 0; tick++) {
            tile.getEnergyContainer().setEnergy(tile.getEnergyContainer().getMaxEnergy());
            tile.onUpdateServer();
        }
        helper.assertTrue(outputs(tile) > 0, "recipe never completed");
    }

    private static SimulationChamberBlockEntity press(GameTestHelper helper, int cards, int count) {
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS, FactoryAddons.extended().get(3).block().getBlock());
        SimulationChamberBlockEntity tile = (SimulationChamberBlockEntity) helper.getBlockEntity(POS);
        if (cards > 0) {
            tile.getComponent().addUpgrades(Upgrade.valueOf("STACK"), cards);
        }
        for (var slot : tile.getInputSlots()) {
            int amount = Math.min(count, 4096);
            slot.setStack(new ItemStack(Items.IRON_INGOT, amount));
            count -= amount;
            if (count == 0) {
                break;
            }
        }
        tile.getModuleSlot().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
        return tile;
    }

    private static void runPress(GameTestHelper helper, SimulationChamberBlockEntity tile,
                                 int ticks, int expected, long unitEnergy) {
        var energy = tile.getEnergyContainer();
        int initial = inputs(tile);
        int stored = outputs(tile);
        for (int tick = 1; tick <= ticks; tick++) {
            energy.setEnergy(energy.getMaxEnergy());
            tile.onUpdateServer();
            GameTestChecks.equal(helper, energy.getMaxEnergy().longValue() - energy.getEnergy().longValue(), expected * unitEnergy, "J per tick");
            if (tick < ticks) {
                GameTestChecks.equal(helper, outputs(tile), stored, "stack upgrades shortened the cycle");
                GameTestChecks.equal(helper, inputs(tile), initial, "consumed before completion");
            }
        }
        GameTestChecks.equal(helper, outputs(tile) - stored, expected, "wrong batch size");
        GameTestChecks.equal(helper, inputs(tile), initial - expected, "input/output imbalance");
    }

    private static int inputs(SimulationChamberBlockEntity tile) {
        return tile.getInputSlots().stream().mapToInt(IInventorySlot::getCount).sum();
    }

    private static int outputs(SimulationChamberBlockEntity tile) {
        return tile.getOutputSlots().stream().mapToInt(IInventorySlot::getCount).sum();
    }
}
