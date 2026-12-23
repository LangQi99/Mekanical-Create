package io.github.langqi99.mekanicalcreate.content;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllFluids;
import com.simibubi.create.AllItems;
import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.registry.ModBlocks;
import java.util.List;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MekanicalCreate.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactoryStackCoreGameTests {
    private FactoryStackCoreGameTests() {
    }

    @GameTest(template = "empty")
    public static void stackCoreRegistrationAndCraftingFollowExtras(GameTestHelper helper) {
        var id = ResourceLocation.fromNamespaceAndPath(MekanicalCreate.MOD_ID, "mekanical_factory_stack_core");
        boolean loaded = ModList.get().isLoaded("mekanism_extras");
        var level = helper.getLevel();
        helper.assertValueEqual(BuiltInRegistries.BLOCK.getOptional(id).isPresent(), loaded, "Block");
        helper.assertValueEqual(BuiltInRegistries.ITEM.getOptional(id).isPresent(), loaded, "Item");
        helper.assertValueEqual(BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(id).isPresent(), loaded, "Block entity");
        helper.assertValueEqual(level.getRecipeManager().byKey(id).isPresent(), loaded, "Recipe");
        if (loaded) {
            var core = ModBlocks.MEKANICAL_FACTORY_STACK_CORE.orElseThrow().get();
            var alloy = BuiltInRegistries.ITEM.get(ResourceLocation.parse("mekanism:alloy_atomic"));
            var card = BuiltInRegistries.ITEM.get(ResourceLocation.parse("mekanism_extras:upgrade_stack"));
            var input = CraftingInput.of(3, 3, List.of(
                    new ItemStack(alloy), new ItemStack(card), new ItemStack(alloy),
                    new ItemStack(card), AllItems.PRECISION_MECHANISM.asStack(), new ItemStack(card),
                    new ItemStack(alloy), new ItemStack(card), new ItemStack(alloy)));
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
            var crafted = recipe.value().assemble(input, level.registryAccess());
            helper.assertTrue(crafted.is(core.asItem()) && crafted.getCount() == 1, "Wrong core recipe");
            helper.assertTrue(core.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE), "Pickaxe tag");
            var drops = Block.getDrops(core.defaultBlockState(), level, helper.absolutePos(BlockPos.ZERO), null);
            helper.assertTrue(drops.size() == 1 && ItemStack.matches(drops.getFirst(), crafted), "Core drop");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "stack_core")
    public static void formedStackCoreFactoryConservesEnergyAndProducts(GameTestHelper helper) {
        if (ModBlocks.MEKANICAL_FACTORY_STACK_CORE.isEmpty()) {
            helper.succeed();
            return;
        }
        BlockPos front = new BlockPos(2, 3, 1);
        for (var pos : BlockPos.betweenClosed(new BlockPos(0, 1, 1), new BlockPos(4, 5, 5))) {
            if (pos.getX() == 0 || pos.getX() == 4 || pos.getY() == 1 || pos.getY() == 5
                    || pos.getZ() == 1 || pos.getZ() == 5) {
                helper.setBlock(pos, ModBlocks.MEKANICAL_FACTORY_CASING.get());
            }
        }
        int i = 0;
        for (var pos : BlockPos.betweenClosed(new BlockPos(1, 2, 2), new BlockPos(3, 4, 4))) {
            if (i == 23) {
                break;
            }
            helper.setBlock(pos, i < 9 ? ModBlocks.MEKANICAL_FACTORY_STACK_CORE.orElseThrow().get()
                    : i < 18 ? ModBlocks.MEKANICAL_FACTORY_SPEED_CORE.get()
                    : i < 21 ? ModBlocks.MEKANICAL_FACTORY_ENERGY_CORE.get()
                    : ModBlocks.MEKANICAL_FACTORY_FLUID_CORE.get());
            i++;
        }
        helper.setBlock(front.south(4), ModBlocks.MEKANICAL_FACTORY_PORT.get());
        helper.setBlock(front, ModBlocks.FLUID_MEKANICAL_FACTORY.get());
        MekanicalFactoryControllerBlockEntity tile = helper.getBlockEntity(front);
        helper.startSequence().thenIdle(20)
                .thenWaitUntil(() -> helper.assertTrue(tile.getMultiblock().isFormed(), "Unformed stack factory"))
                .thenExecute(() -> {
                    var data = tile.getMultiblock();
                    helper.assertValueEqual(data.getStackCoreCount(), 8, "Ninth core must have no effect");
                    helper.assertValueEqual(data.getSpeedCoreCount(), 9, "Speed core count");
                    helper.assertValueEqual(data.getEnergyCapacity(), 400_000L, "Energy cores");
                    press(helper, tile, 1, 1, OutputLocks.NONE);
                    press(helper, tile, 257, 256, OutputLocks.NONE);
                    press(helper, tile, 256, 64, OutputLocks.NONE.with(2, AllItems.IRON_SHEET.asItem()));
                    helper.assertValueEqual(tile.getOutputSlots().get(2).getCount(), 64, "Wrong locked destination");
                    helper.assertValueEqual(tick(helper, tile, 400_000), 0L, "Blocked output spent energy");
                    checkLowPower(helper, tile);
                    checkFluids(helper, tile);
                    checkFan(helper, tile);
                    reset(tile);
                    tile.getEnergyContainer().setEnergy(0);
                    for (var pos : BlockPos.betweenClosed(new BlockPos(1, 2, 2), new BlockPos(3, 4, 4))) {
                        if (helper.getBlockState(pos).is(ModBlocks.MEKANICAL_FACTORY_ENERGY_CORE.get())) {
                            helper.setBlock(pos, Blocks.AIR);
                        }
                    }
                }).thenIdle(20)
                .thenWaitUntil(() -> helper.assertTrue(tile.getMultiblock().isFormed()
                        && tile.getMultiblock().getEnergyCapacity() == 100_000L, "Did not rebuild at base capacity"))
                .thenExecute(() -> checkBaseCapacity(helper, tile))
                .thenSucceed();
    }

    private static void reset(MekanicalFactoryControllerBlockEntity tile) {
        tile.setOutputLocks(OutputLocks.NONE);
        tile.getCatalystSlots().forEach(IInventorySlot::setEmpty);
        tile.getInputSlots().forEach(IInventorySlot::setEmpty);
        tile.getOutputSlots().forEach(IInventorySlot::setEmpty);
        tile.getInputFluidTanks().forEach(IExtendedFluidTank::setEmpty);
        tile.getOutputFluidTanks().forEach(IExtendedFluidTank::setEmpty);
    }

    private static long tick(GameTestHelper helper, MekanicalFactoryControllerBlockEntity tile, long joules) {
        tile.getEnergyContainer().setEnergy(joules);
        tile.getMultiblock().tick(helper.getLevel());
        long used = joules - tile.getEnergyContainer().getEnergy();
        helper.assertValueEqual(tile.getEnergyPerTick(), used, "Reported J/t");
        return used;
    }

    private static int count(List<? extends IInventorySlot> slots) {
        return slots.stream().mapToInt(IInventorySlot::getCount).sum();
    }

    private static void press(GameTestHelper helper, MekanicalFactoryControllerBlockEntity tile, int input,
                              int copies, OutputLocks locks) {
        reset(tile);
        tile.setOutputLocks(locks);
        for (int used = 0; used < input; used += 64) {
            tile.getInputSlots().get(used / 64).setStack(new ItemStack(Items.IRON_INGOT, Math.min(input - used, 64)));
        }
        tile.getCatalystSlots().getFirst().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
        for (int t = 0; t < 10; t++) {
            helper.assertValueEqual(count(tile.getInputSlots()), input, "Early consumption");
            helper.assertValueEqual(count(tile.getOutputSlots()), 0, "Batch accelerated one cycle");
            helper.assertValueEqual(tick(helper, tile, 400_000), copies * 1_280L, "Press J/t");
        }
        helper.assertValueEqual(count(tile.getOutputSlots()), copies, "Sheet count");
        helper.assertValueEqual(count(tile.getInputSlots()), input - copies, "Ingot count");
    }

    private static void checkBaseCapacity(GameTestHelper helper, MekanicalFactoryControllerBlockEntity tile) {
        for (int slot = 0; slot < 4; slot++) {
            tile.getInputSlots().get(slot).setStack(new ItemStack(Items.IRON_INGOT, 64));
        }
        tile.getCatalystSlots().getFirst().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
        // The 100 kJ buffer can fund three 32,768 J steps per tick. Step 100 is alone.
        for (int t = 0; t < 33; t++) {
            helper.assertValueEqual(tick(helper, tile, 100_000), 98_304L, "Base buffer throughput");
            helper.assertValueEqual(count(tile.getOutputSlots()), 0, "Ignored base capacity");
        }
        helper.assertValueEqual(tick(helper, tile, 100_000), 32_768L, "Last step");
        helper.assertValueEqual(count(tile.getOutputSlots()), 256, "Lost sheets when power limited");
    }

    private static void checkFan(GameTestHelper helper, MekanicalFactoryControllerBlockEntity tile) {
        reset(tile);
        tile.setOutputLocks(OutputLocks.NONE.with(0, Items.IRON_INGOT));
        tile.getInputSlots().getFirst().setStack(new ItemStack(Items.RAW_IRON, 32));
        tile.getCatalystSlots().getFirst().setStack(AllBlocks.ENCASED_FAN.asStack());
        tile.getCatalystSlots().get(1).setStack(new ItemStack(Items.LAVA_BUCKET));
        int duration = FanProcessingPolicy.batchDuration(32);
        for (int step = 0; step < duration; step += 10) {
            helper.assertValueEqual(count(tile.getOutputSlots()), 0, "Stack bonus shortened a fan batch");
            tick(helper, tile, 400_000);
        }
        helper.assertValueEqual(count(tile.getOutputSlots()), 32, "Fan batch changed");
        helper.assertValueEqual(tile.getCatalystSlots().get(1).getCount(), 1, "Consumed fan condition");
    }

    private static void checkLowPower(GameTestHelper helper, MekanicalFactoryControllerBlockEntity tile) {
        reset(tile);
        tile.getInputSlots().getFirst().setStack(new ItemStack(Items.IRON_INGOT, 8));
        tile.getCatalystSlots().getFirst().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
        helper.assertValueEqual(tick(helper, tile, 3 * 128), 384L, "Start three copies with one step");
        helper.assertValueEqual(tick(helper, tile, 383), 0L, "Do not shrink a paid batch");
        for (int t = 0; t < 9; t++) {
            helper.assertValueEqual(tick(helper, tile, 400_000), 3_840L, "Restored power widened the batch");
        }
        helper.assertValueEqual(count(tile.getOutputSlots()), 0, "Finished before 100 steps");
        helper.assertValueEqual(tick(helper, tile, 9 * 384), 3_456L, "Remaining nine steps");
        helper.assertValueEqual(count(tile.getOutputSlots()), 3, "Unexpected batch size");
        helper.assertValueEqual(count(tile.getInputSlots()), 5, "Unexpected input consumption");
    }

    private static void checkFluids(GameTestHelper helper, MekanicalFactoryControllerBlockEntity tile) {
        reset(tile);
        var honey = AllFluids.HONEY.get().getSource();
        var tanks = tile.getOutputFluidTanks();
        helper.assertValueEqual(tanks.size(), 3, "Fluid cores");
        tanks.get(1).setStack(new FluidStack(honey, 19_500));
        tanks.get(2).setStack(new FluidStack(Fluids.LAVA, 20_000));
        var results = List.of(new FluidStack(honey, 250), new FluidStack(Fluids.WATER, 20_000));
        var space = new FactoryOutputReservation(OutputLocks.NONE, 1, tile.getOutputSlots(), tanks);
        helper.assertTrue(space.reserve(List.of(), results), "Mixed fluids should fit");
        FactoryOutputReservation.insertFluids(tanks, results);
        helper.assertValueEqual(tanks.get(0).getFluidAmount(), 20_000, "Lost water");
        helper.assertValueEqual(tanks.get(1).getFluidAmount(), 19_750, "Did not top up honey");
        tanks.get(1).setStack(new FluidStack(honey, 19_500));
        tile.getInputSlots().getFirst().setStack(new ItemStack(Items.HONEY_BOTTLE, 4));
        tile.getCatalystSlots().getFirst().setStack(AllBlocks.ITEM_DRAIN.asStack());
        for (int i = 0; i < 30 && count(tile.getOutputSlots()) == 0; i++) {
            tick(helper, tile, 400_000);
        }
        helper.assertValueEqual(tanks.get(1).getFluidAmount(), 20_000, "Lost honey");
        helper.assertValueEqual(count(tile.getInputSlots()), 2, "Fluid capacity must limit consumption");
        helper.assertValueEqual(count(tile.getOutputSlots()), 2, "Missing empty bottles");
        helper.assertValueEqual(tick(helper, tile, 400_000), 0L, "Full tanks spent energy");

        reset(tile);
        tile.getInputFluidTanks().get(0).setStack(new FluidStack(honey, 375));
        tile.getInputFluidTanks().get(1).setStack(new FluidStack(honey, 375));
        tile.getInputSlots().getFirst().setStack(new ItemStack(Items.GLASS_BOTTLE, 5));
        tile.getCatalystSlots().getFirst().setStack(AllBlocks.SPOUT.asStack());
        for (int i = 0; i < 30 && count(tile.getOutputSlots()) == 0; i++) {
            tick(helper, tile, 400_000);
        }
        helper.assertTrue(tile.getInputFluidTanks().stream().allMatch(IExtendedFluidTank::isEmpty), "Leftover honey");
        helper.assertValueEqual(count(tile.getInputSlots()), 2, "Glass inputs");
        helper.assertValueEqual(count(tile.getOutputSlots()), 3, "Bottles spanning two tanks");
    }
}
