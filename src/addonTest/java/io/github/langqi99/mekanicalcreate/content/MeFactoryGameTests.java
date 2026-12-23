package io.github.langqi99.mekanicalcreate.content;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost;
import com.beipuo.mekenergistics.blockentity.api.MeUpgradeableMachine;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllFluids;
import com.simibubi.create.AllItems;
import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.registry.FactoryAddons;
import io.github.langqi99.mekanicalcreate.registry.ModBlocks;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Recipes are dispatched through the provider and must reach an actual AE storage cell. */
@GameTestHolder(MekanicalCreate.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MeFactoryGameTests {
    private static final BlockPos POS = new BlockPos(1, 2, 1);
    private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
    private static final AEItemKey SHEET = AEItemKey.of(AllItems.IRON_SHEET.asItem());

    private MeFactoryGameTests() {
    }

    private static MeUpgradeableMachine provider(GameTestHelper helper) {
        return (MeUpgradeableMachine) helper.getBlockEntity(POS);
    }

    private static void network(GameTestHelper helper, BlockPos power) {
        helper.setBlock(power, AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(power.above(), AEBlocks.DRIVE.block());
        DriveBlockEntity drive = helper.getBlockEntity(power.above());
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_1K.stack());
    }

    private static ItemStack encode(AEItemKey input, int quantity, AEKey output, int count) {
        return PatternDetailsHelper.encodeProcessingPattern(
                List.of(new GenericStack(input, quantity)), List.of(new GenericStack(output, count)));
    }

    private static void install(GameTestHelper helper, ItemStack pattern) {
        TileEntityMekanism tile = helper.getBlockEntity(POS);
        Upgrade card = Upgrade.valueOf("ME_PATTERN_PROVIDER");
        helper.assertTrue(tile.getSupportedUpgrade().contains(card), "No provider upgrade slot");
        tile.getComponent().addUpgrades(card, 1);
        var machine = provider(helper);
        helper.assertTrue(machine.isMeUpgradeActive(), "ME provider inactive");
        machine.getPatternSlots().getFirst().setStack(pattern);
        helper.assertValueEqual(machine.getAvailablePatterns().size(), 1, "Pattern not published");
    }

    private static IPatternDetails find(GameTestHelper helper, AEKey output) {
        return provider(helper).getAvailablePatterns().stream()
                .filter(pattern -> pattern.getPrimaryOutput().what().equals(output)).findFirst().orElseThrow();
    }

    private static void send(GameTestHelper helper, AEItemKey input, AEKey output) {
        send(helper, input, output, 1);
    }

    private static void send(GameTestHelper helper, AEItemKey input, AEKey output, int amount) {
        var keys = new KeyCounter();
        keys.add(input, amount);
        helper.assertTrue(provider(helper).pushPattern(find(helper, output), new KeyCounter[]{keys}), "Order rejected");
        var target = ((OutputLockHost) helper.getBlockEntity(POS)).getPatternTarget();
        var tag = new CompoundTag();
        target.save(tag, helper.getLevel().registryAccess());
        helper.assertValueEqual(RecipeTarget.load(tag, helper.getLevel().registryAccess()), target, "Order reload");
    }

    private static long stored(GameTestHelper helper, AEKey output) {
        return provider(helper).getMainNode().getNode().getGrid().getStorageService().getCachedInventory().get(output);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void patternSurvivesInstallersAndReturnsOutputToGrid(GameTestHelper helper) {
        helper.setBlock(POS, ModBlocks.ULTIMATE_MEKANICAL_FACTORY.get());
        network(helper, POS.west());
        helper.startSequence().thenExecuteAfter(3, () -> {
            SimulationChamberBlockEntity tile = helper.getBlockEntity(POS);
            tile.getModuleSlot().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
            tile.setOutputLocks(OutputLocks.NONE.with(3, AllItems.IRON_SHEET.asItem()));
            tile.getEnergyContainer().setEnergy(500_000);
            var host = (IMePatternAutomationHost) tile;
            helper.assertValueEqual(host.mePatternItemInputs().size(), 16, "ME inputs");
            helper.assertValueEqual(host.mePatternItemOutputs().size(), 4, "ME outputs");
            install(helper, encode(IRON, 1, SHEET, 1));
        }).thenExecuteAfter(40, () -> {
            var player = helper.makeMockPlayer(GameType.CREATIVE);
            player.setShiftKeyDown(true);
            BlockPos at = helper.absolutePos(POS);
            player.setPos(at.getCenter());
            for (var tier : FactoryAddons.extended()) {
                String name = tier.block().getId().getPath().replace("_mekanical_factory", "_tier_installer");
                var installer = new ItemStack(BuiltInRegistries.ITEM.get(
                        ResourceLocation.fromNamespaceAndPath("mekanism_extras", name)));
                player.setItemInHand(InteractionHand.MAIN_HAND, installer);
                var hit = new BlockHitResult(at.getCenter(), Direction.UP, at, false);
                var context = new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, installer, hit);
                helper.assertTrue(installer.useOn(context).consumesAction(), "Installer rejected");
                helper.assertTrue(provider(helper).isMeUpgradeActive(), "Lost ME upgrade " + name);
                helper.assertTrue(!provider(helper).getPatternSlots().getFirst().isEmpty(), "Lost ME pattern " + name);
            }
            if (!FactoryAddons.extended().isEmpty()) {
                SimulationChamberBlockEntity tile = helper.getBlockEntity(POS);
                tile.getComponent().addUpgrades(Upgrade.valueOf("STACK"), 8);
            }
        }).thenExecuteAfter(55, () -> send(helper, IRON, SHEET))
                .thenWaitUntil(() -> helper.assertValueEqual(stored(helper, SHEET), 1L, "Missing sheet"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void stackedPatternReturnsEverySheetToTheCell(GameTestHelper helper) {
        if (FactoryAddons.extended().isEmpty()) {
            helper.succeed();
            return;
        }
        helper.setBlock(POS, FactoryAddons.extended().getLast().block().get());
        network(helper, POS.west());
        SimulationChamberBlockEntity tile = helper.getBlockEntity(POS);
        helper.startSequence().thenExecuteAfter(5, () -> {
            tile.getModuleSlot().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
            tile.setOutputLocks(OutputLocks.NONE.with(3, AllItems.IRON_SHEET.asItem()));
            tile.getComponent().addUpgrades(Upgrade.valueOf("STACK"), 8);
            tile.getEnergyContainer().setEnergy(tile.getEnergyContainer().getMaxEnergy());
            install(helper, encode(IRON, 256, SHEET, 256));
        }).thenExecuteAfter(55, () -> {
            var keys = new KeyCounter();
            keys.add(IRON, 256);
            helper.assertTrue(provider(helper).pushPattern(find(helper, SHEET), new KeyCounter[]{keys}),
                    "Stacked dispatch rejected");
        }).thenWaitUntil(() -> helper.assertValueEqual(stored(helper, SHEET), 256L, "Missing stacked output"))
                .thenExecuteAfter(15, () -> {
                    helper.assertValueEqual(stored(helper, SHEET), 256L, "Duplicate stacked output");
                    helper.assertTrue(tile.getInputSlots().stream().allMatch(slot -> slot.isEmpty()), "Unconsumed ME inputs");
                    helper.assertTrue(tile.getOutputSlots().stream().allMatch(slot -> slot.isEmpty()), "Unsent ME outputs");
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void formedControllerAcceptsPatterns(GameTestHelper helper) {
        for (var pos : BlockPos.betweenClosed(new BlockPos(0, 1, 1), new BlockPos(2, 3, 3))) {
            if (!pos.equals(POS.south())) {
                helper.setBlock(pos, ModBlocks.MEKANICAL_FACTORY_CASING.get());
            }
        }
        var stackCore = ModBlocks.MEKANICAL_FACTORY_STACK_CORE;
        stackCore.ifPresent(core -> helper.setBlock(POS.south(), core.get()));
        int copies = stackCore.isPresent() ? 2 : 1;
        long volume = 250L * copies;
        helper.setBlock(POS.south(2), ModBlocks.MEKANICAL_FACTORY_PORT.get());
        helper.setBlock(POS, ModBlocks.FLUID_MEKANICAL_FACTORY.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        network(helper, POS.north());
        MekanicalFactoryControllerBlockEntity tile = helper.getBlockEntity(POS);
        var bottle = AEItemKey.of(Items.HONEY_BOTTLE);
        var glass = AEItemKey.of(Items.GLASS_BOTTLE);
        var honey = AEFluidKey.of(AllFluids.HONEY.get().getSource());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(tile.getMultiblock().isFormed(), "Unformed"))
                .thenExecute(() -> {
                    tile.getCatalystSlots().getFirst().setStack(AllBlocks.ITEM_DRAIN.asStack());
                    tile.getEnergyContainer().setEnergy(500_000);
                    var host = (IMePatternAutomationHost) tile;
                    helper.assertTrue(!host.mePatternFluidInputs().isEmpty() && !host.mePatternFluidOutputs().isEmpty(),
                            "No fluid ports");
                    install(helper, PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(bottle, copies)),
                            List.of(new GenericStack(honey, volume), new GenericStack(glass, copies))));
                }).thenExecuteAfter(55, () -> send(helper, bottle, honey, copies))
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(stored(helper, honey), volume, "Missing honey");
                    helper.assertValueEqual(stored(helper, glass), (long) copies, "Incorrect number of empty bottles");
                }).thenExecute(() -> {
                    tile.getCatalystSlots().getFirst().setStack(AllBlocks.SPOUT.asStack());
                    provider(helper).getPatternSlots().get(1).setStack(PatternDetailsHelper.encodeProcessingPattern(
                            List.of(new GenericStack(glass, copies), new GenericStack(honey, volume)),
                            List.of(new GenericStack(bottle, copies))));
                }).thenExecuteAfter(5, () -> {
                    var container = new KeyCounter();
                    var fluid = new KeyCounter();
                    container.add(glass, copies);
                    fluid.add(honey, volume);
                    helper.assertTrue(provider(helper).pushPattern(find(helper, bottle),
                            new KeyCounter[]{container, fluid}), "Fluid order rejected");
                }).thenWaitUntil(() -> helper.assertValueEqual(stored(helper, bottle), (long) copies, "Honey bottle not filled"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 540)
    public static void dispatchedNuggetsOverrideBlockLockUntilBatchDrains(GameTestHelper helper) {
        helper.setBlock(POS, ModBlocks.ULTIMATE_MEKANICAL_FACTORY.get());
        network(helper, POS.west());
        SimulationChamberBlockEntity tile = helper.getBlockEntity(POS);
        var ingot = AEItemKey.of(Items.GOLD_INGOT);
        var block = AEItemKey.of(Items.GOLD_BLOCK);
        var nuggets = AEItemKey.of(Items.GOLD_NUGGET);
        helper.startSequence().thenExecuteAfter(5, () -> {
            tile.getModuleSlot().setStack(AllBlocks.MECHANICAL_CRAFTER.asStack());
            tile.setOutputLocks(OutputLocks.NONE.with(0, Items.GOLD_BLOCK));
            tile.getEnergyContainer().setEnergy(1_000_000);
            install(helper, encode(ingot, 1, nuggets, 9));
            provider(helper).getPatternSlots().get(1).setStack(encode(ingot, 9, block, 1));
        }).thenExecuteAfter(55, () -> {
            for (int i = 0; i < 9; i++) {
                send(helper, ingot, nuggets);
            }
            helper.assertValueEqual(tile.getPatternTarget().item(), Items.GOLD_NUGGET, "Dispatch target");
            var more = new KeyCounter();
            more.add(ingot, 9);
            helper.assertFalse(provider(helper).pushPattern(find(helper, block), new KeyCounter[]{more}),
                    "Conflicting order entered batch");
            helper.assertValueEqual(more.get(ingot), 9L, "Rejected order lost ingots");
        }).thenWaitUntil(() -> {
            helper.assertValueEqual(stored(helper, block), 0L, "Lock overrode order");
            helper.assertValueEqual(stored(helper, nuggets), 81L, "Wrong quantity of nuggets");
            helper.assertTrue(tile.getPatternTarget() == RecipeTarget.ANY, "Order remained active");
        }).thenExecute(() -> {
            helper.assertValueEqual(tile.getOutputLocks().get(0), Items.GOLD_BLOCK, "Order changed lock");
            tile.getInputSlots().getFirst().setStack(new ItemStack(Items.GOLD_INGOT, 9));
        }).thenWaitUntil(() -> helper.assertValueEqual(stored(helper, block), 1L, "Manual craft ignored original lock"))
                .thenSucceed();
    }
}
