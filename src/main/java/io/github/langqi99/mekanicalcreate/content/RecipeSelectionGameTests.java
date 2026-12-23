package io.github.langqi99.mekanicalcreate.content;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.kinetics.mixer.CompactingRecipe;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(MekanicalCreate.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeSelectionGameTests {
    private RecipeSelectionGameTests() {
    }

    @GameTest(template = "empty")
    public static void fanUsesFirstRecipeForTheEntireStack(GameTestHelper helper) {
        Level level = helper.getLevel();
        Ingredient copper = Ingredient.of(Items.RAW_COPPER);
        Ingredient iron = Ingredient.of(Items.RAW_IRON);
        var first = new RecipeHolder<>(id("z_first"), new SmeltingRecipe("",
                CookingBookCategory.MISC, copper, new ItemStack(Items.COPPER_INGOT), 0, 200));
        var second = new RecipeHolder<>(id("a_second"), new SmeltingRecipe("",
                CookingBookCategory.MISC, copper, new ItemStack(Items.GOLD_INGOT), 0, 200));
        var blast = new RecipeHolder<>(id("blast"), new BlastingRecipe("",
                CookingBookCategory.MISC, Ingredient.of(Items.RAW_COPPER, Items.RAW_IRON, Items.RAW_GOLD),
                new ItemStack(Items.IRON_INGOT), 0, 100));
        var custom = new RecipeHolder<>(id("custom"), new SmeltingRecipe("",
                CookingBookCategory.MISC, iron, new ItemStack(Items.NETHERITE_INGOT), 0, 200) {
            @Override
            public boolean matches(SingleRecipeInput input, Level recipeLevel) {
                return input.item().is(Items.RAW_GOLD);
            }
        });
        var smoke = new RecipeHolder<>(id("smoke"), new SmokingRecipe("",
                CookingBookCategory.MISC, Ingredient.of(Items.RAW_GOLD),
                new ItemStack(Items.NETHERITE_INGOT), 0, 100));

        withRecipes(level.getRecipeManager(), List.of(blast, first, second, custom, smoke), () -> {
            var fan = AllBlocks.ENCASED_FAN.asStack();
            var lava = new ItemStack(Items.LAVA_BUCKET);
            var copperInput = slot(Items.RAW_COPPER, 12);
            var otherCopperInput = slot(Items.RAW_COPPER, 6);
            var copperSlots = List.of(copperInput, otherCopperInput);
            var firstVanillaMatch = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING,
                    new SingleRecipeInput(copperInput.getStack()), level).orElseThrow();
            helper.assertValueEqual(firstVanillaMatch.id(), first.id(), "Unexpected vanilla recipe order");

            var plan = SimulationRecipeResolver.resolveFanCompletion(level, fan, lava,
                    copperSlots, List.of(), false).orElseThrow();
            assertOutput(helper, plan, Items.COPPER_INGOT, 18);

            var goldOnly = OutputLocks.NONE.with(1, Items.GOLD_INGOT);
            var existing = List.of(ItemStack.EMPTY, new ItemStack(Items.GOLD_INGOT, 61));
            var filtered = SimulationRecipeResolver.resolveFanCompletion(level, fan, lava,
                    copperSlots, existing, false, goldOnly).orElseThrow();
            assertOutput(helper, filtered, Items.GOLD_INGOT, 3);
            var twoGold = goldOnly.with(3, Items.GOLD_INGOT);
            assertOutput(helper, SimulationRecipeResolver.resolveFanCompletion(level, fan, lava,
                    copperSlots, existing, false, twoGold).orElseThrow(), Items.GOLD_INGOT, 18);
            assertOutput(helper, SimulationRecipeResolver.resolve(level, fan, lava, copperSlots, List.of(),
                    false, OutputLocks.NONE.with(1, Items.DIAMOND)).orElseThrow(), Items.COPPER_INGOT, 18);
            helper.assertTrue(SimulationRecipeResolver.resolveFanCompletion(level, fan, lava, copperSlots,
                    List.of(ItemStack.EMPTY, new ItemStack(Items.GOLD_INGOT, 64)), false, goldOnly).isEmpty(),
                    "Full gold output must not redirect its raw copper to copper ingots");

            var blocked = SimulationRecipeResolver.resolveFanCompletion(level, fan, lava, copperSlots,
                    List.of(new ItemStack(Items.COPPER_INGOT, 64), new ItemStack(Items.GOLD_INGOT),
                            new ItemStack(Items.IRON_INGOT), new ItemStack(Items.STONE)), false).orElseThrow();
            assertOutput(helper, blocked, Items.COPPER_INGOT, 1);
            helper.assertValueEqual(copperInput.getCount(), 12, "Planning changed the inputs");

            var fallback = SimulationRecipeResolver.resolveFanCompletion(level, fan, lava,
                    List.of(slot(Items.RAW_IRON, 4)), List.of(), false).orElseThrow();
            assertOutput(helper, fallback, Items.IRON_INGOT, 4);
            helper.assertTrue(SimulationRecipeResolver.resolveFanCompletion(level, fan, lava,
                    List.of(slot(Items.RAW_GOLD, 4)), List.of(), false).isEmpty(),
                    "Bulk blasting must respect a custom match and suppress its equivalent smoking output");
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void deployerKeepsTheFirstRecipeAcrossOperations(GameTestHelper helper) {
        Level level = helper.getLevel();
        ResourceLocation firstId = id("z_first_deploying");
        ResourceLocation secondId = id("a_second_deploying");
        var first = new RecipeHolder<>(firstId,
                new ItemApplicationRecipe.Builder<>(DeployerApplicationRecipe::new, firstId)
                        .require(Items.COPPER_INGOT).require(Items.STICK).toolNotConsumed()
                        .output(Items.DIAMOND).build());
        var second = new RecipeHolder<>(secondId,
                new ItemApplicationRecipe.Builder<>(DeployerApplicationRecipe::new, secondId)
                        .require(Items.COPPER_INGOT).require(Items.STICK)
                        .output(Items.EMERALD).build());

        withRecipes(level.getRecipeManager(), List.of(first, second), () -> {
            ItemStack module = AllBlocks.DEPLOYER.asStack();
            var copper = slot(Items.COPPER_INGOT, 3);
            var tool = slot(Items.STICK, 3);
            var inputs = List.of(copper, tool);
            long allocations = SimulationRecipeResolver.diagnostics().directItemAllocations();
            var plan = SimulationRecipeResolver.resolve(level, module, ItemStack.EMPTY,
                    inputs, List.of(), false).orElseThrow();
            assertOutput(helper, plan, Items.DIAMOND, 1);
            helper.assertValueEqual(SimulationRecipeResolver.diagnostics().directItemAllocations() - allocations,
                    1L, "Selecting the first recipe only needs one material allocation");

            var reversed = SimulationRecipeResolver.resolve(level, module, ItemStack.EMPTY,
                    inputs.reversed(), List.of(), false).orElseThrow();
            assertOutput(helper, reversed, Items.DIAMOND, 1);
            plan.consume(inputs, List.of());
            assertOutput(helper, plan.repeat(level, inputs, List.of()).orElseThrow(), Items.DIAMOND, 1);
            helper.assertValueEqual(copper.getCount(), 2, "Deployer must consume one input");
            helper.assertValueEqual(tool.getCount(), 3, "First recipe keeps its tool");
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void multiblockMixingUsesTheFirstRecipeWithEnoughFluid(GameTestHelper helper) {
        Level level = helper.getLevel();
        ResourceLocation firstId = id("z_first_mixing");
        ResourceLocation secondId = id("a_second_mixing");
        var first = new RecipeHolder<>(firstId,
                new StandardProcessingRecipe.Builder<>(MixingRecipe::new, firstId)
                        .require(Items.SAND).require(Fluids.WATER, 1_000).output(Items.CLAY).build());
        var second = new RecipeHolder<>(secondId,
                new StandardProcessingRecipe.Builder<>(MixingRecipe::new, secondId)
                        .require(Items.SAND).require(Fluids.WATER, 100).output(Items.GRAVEL).build());
        var modules = List.of(slot(AllBlocks.MECHANICAL_MIXER.asItem(), 1));
        var inputs = List.of(slot(Items.SAND, 4));
        BasicFluidTank tank = BasicFluidTank.input(4_000, fluid -> true, null);
        Supplier<SimulationRecipeResolver.ExecutionPlan> resolve = () -> SimulationRecipeResolver.resolve(
                level, modules, inputs, List.of(tank), true).orElseThrow();

        tank.setStackUnchecked(new FluidStack(Fluids.WATER, 2_000));
        withRecipes(level.getRecipeManager(), List.of(first, second), () -> {
            assertOutput(helper, resolve.get(), Items.CLAY, 1);
            tank.setStackUnchecked(new FluidStack(Fluids.WATER, 200));
            assertOutput(helper, resolve.get(), Items.GRAVEL, 1);
            var clayLock = OutputLocks.NONE.with(0, Items.CLAY);
            helper.assertTrue(SimulationRecipeResolver.resolve(level, modules, inputs, List.of(tank),
                    true, clayLock).isEmpty(), "Save sand and water for locked clay");
            tank.setStackUnchecked(new FluidStack(Fluids.WATER, 2_000));
            assertOutput(helper, resolve.get(), Items.CLAY, 1);
        });
        withRecipes(level.getRecipeManager(), List.of(second, first),
                () -> assertOutput(helper, resolve.get(), Items.GRAVEL, 1));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void craftingChoosesTheLargestMatchAndCachesTheWinner(GameTestHelper helper) {
        Level level = helper.getLevel();
        Ingredient copper = Ingredient.of(Items.COPPER_INGOT);
        Ingredient gold = Ingredient.of(Items.GOLD_INGOT);
        Ingredient iron = Ingredient.of(Items.IRON_INGOT);
        var simple = crafting("simple", Items.COPPER_BLOCK, copper);
        var preferred = crafting("z_complex", Items.DIAMOND, copper, copper, gold);
        var tied = crafting("a_complex", Items.EMERALD, copper, copper, iron);
        List<RecipeHolder<?>> recipes = new ArrayList<>(List.of(simple, preferred, tied));
        Ingredient dirt = Ingredient.of(Items.DIRT);
        for (int index = 0; index < 4_096; index++) {
            recipes.add(crafting("unrelated_" + index, Items.COARSE_DIRT, dirt, dirt));
        }
        withRecipes(level.getRecipeManager(), recipes, () -> {
            var module = AllBlocks.MECHANICAL_CRAFTER.asStack();
            var goldSlot = slot(Items.GOLD_INGOT, 1);
            var ironSlot = slot(Items.IRON_INGOT, 4);
            var inputs = List.of(slot(Items.COPPER_INGOT, 3), slot(Items.COPPER_INGOT, 5), ironSlot, goldSlot);
            long candidatesBefore = SimulationRecipeResolver.diagnostics().candidatesConsidered();
            var plan = SimulationRecipeResolver.resolve(level, module, ItemStack.EMPTY,
                    inputs, List.of(), false).orElseThrow();
            assertOutput(helper, plan, Items.DIAMOND, 1);
            helper.assertValueEqual(SimulationRecipeResolver.diagnostics().candidatesConsidered() - candidatesBefore,
                    3L, "The lookup must only examine recipes indexed by the inputs");

            long searches = SimulationRecipeResolver.diagnostics().fullSearches();
            var cached = SimulationRecipeResolver.resolve(level, module, ItemStack.EMPTY,
                    inputs.reversed(), List.of(), false).orElseThrow();
            assertOutput(helper, cached, Items.DIAMOND, 1);
            helper.assertValueEqual(SimulationRecipeResolver.diagnostics().fullSearches(), searches,
                    "The same material pool must reuse its selected recipe");

            goldSlot.setStack(ItemStack.EMPTY);
            ironSlot.setStack(ItemStack.EMPTY);
            var fallback = SimulationRecipeResolver.resolve(level, module, ItemStack.EMPTY,
                    inputs, List.of(), false).orElseThrow();
            assertOutput(helper, fallback, Items.COPPER_BLOCK, 1);
        });
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 360)
    public static void crafterReconsidersPriorityAfterNewMaterialsArrive(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.SIMULATION_CHAMBER.get());
        SimulationChamberBlockEntity chamber = helper.getBlockEntity(pos);
        var input = chamber.getInputSlots().getFirst();
        chamber.getModuleSlot().setStack(AllBlocks.MECHANICAL_CRAFTER.asStack());
        chamber.getEnergyContainer().setEnergy(100_000);
        helper.startSequence()
                .thenExecuteAfter(20, () -> input.setStack(new ItemStack(Items.GOLD_INGOT)))
                .thenWaitUntil(() -> helper.assertTrue(chamber.getScaledProgress() > 0, "No crafting progress"))
                .thenExecute(() -> input.setStack(new ItemStack(Items.GOLD_INGOT, 19)))
                .thenWaitUntil(() -> {
                    List<ItemStack> stacks = chamber.getInventorySlots(null).stream()
                            .map(slot -> slot.getStack()).filter(stack -> !stack.isEmpty()).toList();
                    helper.assertTrue(stacks.stream().anyMatch(stack -> stack.is(Items.GOLD_BLOCK) && stack.getCount() == 2),
                            "Expected two gold blocks, got " + stacks + ", progress=" + chamber.getScaledProgress()
                                    + ", energy=" + chamber.getEnergyContainer().getEnergy());
                })
                .thenExecute(() -> {
                    helper.assertValueEqual(input.getCount(), 0, "The two blocks must consume 18 ingots");
                    helper.assertTrue(chamber.getInventorySlots(null).stream()
                                    .map(slot -> slot.getStack())
                                    .anyMatch(stack -> stack.is(Items.GOLD_NUGGET) && stack.getCount() == 9),
                            "The original nugget operation must finish once");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 280)
    public static void formedFactoryReconsidersPriorityAfterNewMaterialsArrive(GameTestHelper helper) {
        MekanicalFactoryControllerBlockEntity controller = buildFactory(helper);
        helper.startSequence()
                .thenIdle(20)
                .thenWaitUntil(() -> helper.assertTrue(controller.getMultiblock().isFormed(), "Factory did not form"))
                .thenExecute(() -> {
                    controller.getCatalystSlots().getFirst().setStack(AllBlocks.MECHANICAL_CRAFTER.asStack());
                    controller.getInputSlots().getFirst().setStack(new ItemStack(Items.GOLD_INGOT));
                    controller.getEnergyContainer().setEnergy(100_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(controller.getScaledProgress() > 0, "No crafting progress"))
                .thenExecute(() -> controller.getInputSlots().getFirst().setStack(new ItemStack(Items.GOLD_INGOT, 10)))
                .thenWaitUntil(() -> {
                    List<ItemStack> outputs = controller.getMultiblock().getOutputSlotsForPort().stream()
                            .map(slot -> slot.getStack()).toList();
                    helper.assertTrue(outputs.stream().anyMatch(stack -> stack.is(Items.GOLD_NUGGET) && stack.getCount() == 9)
                                    && outputs.stream().anyMatch(stack -> stack.is(Items.GOLD_BLOCK) && stack.getCount() == 1),
                            "Expected the original nuggets and one gold block, got " + outputs);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void lockedPressWaitsForFourAndNeverSpendsTheLastIngot(GameTestHelper helper) {
        Level level = helper.getLevel();
        var plate = new RecipeHolder<>(id("press_plate"),
                new StandardProcessingRecipe.Builder<>(PressingRecipe::new, id("press_plate"))
                        .require(Items.IRON_INGOT).output(AllItems.IRON_SHEET.get()).build());
        var gear = new RecipeHolder<>(id("press_gear"),
                new StandardProcessingRecipe.Builder<>(CompactingRecipe::new, id("press_gear"))
                        .require(Items.IRON_INGOT).require(Items.IRON_INGOT)
                        .require(Items.IRON_INGOT).require(Items.IRON_INGOT)
                        .output(AllBlocks.COGWHEEL.asItem()).build());
        var block = new RecipeHolder<>(id("press_block"),
                new StandardProcessingRecipe.Builder<>(CompactingRecipe::new, id("press_block"))
                        .require(Items.IRON_INGOT).require(Items.IRON_INGOT).require(Items.IRON_INGOT)
                        .require(Items.IRON_INGOT).require(Items.IRON_INGOT).require(Items.IRON_INGOT)
                        .require(Items.IRON_INGOT).require(Items.IRON_INGOT).require(Items.IRON_INGOT)
                        .output(Items.IRON_BLOCK).build());
        withRecipes(level.getRecipeManager(), List.of(plate, block, gear), () -> {
            var modules = List.of(slot(AllBlocks.MECHANICAL_PRESS.asItem(), 1));
            var iron = slot(Items.IRON_INGOT, 3);
            var inputs = List.of(iron);
            var gearOnly = OutputLocks.NONE.with(2, AllBlocks.COGWHEEL.asItem());
            var both = gearOnly.with(3, AllItems.IRON_SHEET.get());
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true)
                    .orElseThrow(), AllItems.IRON_SHEET.get(), 1);
            helper.assertTrue(SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true, gearOnly)
                    .isEmpty(), "Three ingots must wait for the fourth even with an unlocked cache hit");
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true, both)
                    .orElseThrow(), AllItems.IRON_SHEET.get(), 1);
            iron.setStack(new ItemStack(Items.IRON_INGOT, 9));
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true)
                    .orElseThrow(), Items.IRON_BLOCK, 1);
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true, both)
                    .orElseThrow(), AllBlocks.COGWHEEL.asItem(), 1);
            var reversed = gearOnly.with(0, AllItems.IRON_SHEET.get());
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true, reversed)
                    .orElseThrow(), AllItems.IRON_SHEET.get(), 1);
            for (int run = 0; run < 2; run++) {
                var plan = SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true, gearOnly)
                        .orElseThrow();
                assertOutput(helper, plan, AllBlocks.COGWHEEL.asItem(), 1);
                plan.consume(inputs, List.of());
            }
            helper.assertValueEqual(iron.getCount(), 1, "Two gears should consume exactly eight ingots");
            helper.assertTrue(SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true, gearOnly)
                    .isEmpty(), "Leftover ingot must not turn into a plate");
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sawFiltersMainProductAndKeepsByproducts(GameTestHelper helper) {
        Level level = helper.getLevel();
        var planks = new RecipeHolder<>(id("z_first_saw"),
                new StandardProcessingRecipe.Builder<>(CuttingRecipe::new, id("z_first_saw"))
                        .require(Items.OAK_LOG).output(Items.OAK_PLANKS).build());
        var sticks = new RecipeHolder<>(id("a_second_saw"),
                new StandardProcessingRecipe.Builder<>(CuttingRecipe::new, id("a_second_saw"))
                        .require(Items.OAK_LOG).output(Items.STICK).output(Items.OAK_SAPLING).build());
        withRecipes(level.getRecipeManager(), List.of(planks, sticks), () -> {
            ItemStack saw = AllBlocks.MECHANICAL_SAW.asStack();
            var inputs = List.of(slot(Items.OAK_LOG, 5));
            var stickLock = OutputLocks.NONE.with(1, Items.STICK);
            var byproductLock = OutputLocks.NONE.with(1, Items.OAK_SAPLING);
            for (int i = 0; i < 2; i++) {
                var plan = SimulationRecipeResolver.resolve(level, saw, ItemStack.EMPTY, inputs, List.of(), false)
                        .orElseThrow();
                assertOutput(helper, plan, Items.OAK_PLANKS, 1);
                plan.consume(inputs, List.of());
            }
            assertOutput(helper, SimulationRecipeResolver.resolve(level, saw, ItemStack.EMPTY, inputs,
                    List.of(), false, byproductLock).orElseThrow(), Items.OAK_PLANKS, 1);
            var plan = SimulationRecipeResolver.resolve(level, saw, ItemStack.EMPTY, inputs,
                    List.of(), false, stickLock).orElseThrow();
            helper.assertValueEqual(plan.itemResults().size(), 2, "Both declared outputs should survive");
            var outputs = List.of(slot(Items.STICK, 8), slot(Items.AIR, 0), slot(Items.AIR, 0), slot(Items.AIR, 0));
            stickLock.insert(outputs, plan.itemResults());
            helper.assertValueEqual(outputs.getFirst().getCount(), 8, "Do not top up an unlocked stack of sticks");
            helper.assertTrue(outputs.get(1).getStack().is(Items.STICK), "Stick must go to its lock");
            helper.assertTrue(outputs.get(2).getStack().is(Items.OAK_SAPLING), "Byproduct needs an open slot");
            var full = stickLock.with(0, Items.DIAMOND).with(2, Items.IRON_INGOT).with(3, Items.GOLD_INGOT);
            var simulation = full.simulation();
            helper.assertTrue(!ItemHandlerHelper.insertItemStacked(simulation,
                    new ItemStack(Items.OAK_SAPLING), false).isEmpty(), "Byproduct cannot overwrite a lock");
        });
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 450)
    public static void lockChangesCancelStaleWorkAndFullSlotsBlockWithoutSpilling(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.SIMULATION_CHAMBER.get());
        SimulationChamberBlockEntity chamber = helper.getBlockEntity(pos);
        var input = chamber.getInputSlots().getFirst();
        var output = chamber.getOutputSlots().get(2);
        chamber.getModuleSlot().setStack(AllBlocks.MECHANICAL_CRAFTER.asStack());
        chamber.getEnergyContainer().setEnergy(100_000);
        helper.startSequence()
                .thenExecuteAfter(20, () -> input.setStack(new ItemStack(Items.GOLD_INGOT)))
                .thenWaitUntil(() -> helper.assertTrue(chamber.getScaledProgress() > 0, "No initial progress"))
                .thenExecute(() -> chamber.setOutputLocks(OutputLocks.NONE.with(2, Items.GOLD_BLOCK)))
                .thenExecuteAfter(50, () -> {
                    helper.assertValueEqual(input.getCount(), 1, "The old nugget plan must be cancelled");
                    helper.assertTrue(chamber.getOutputSlots().stream().allMatch(slot -> slot.isEmpty()),
                            "A ghost mark must not create a real stack");
                    output.setStackUnchecked(new ItemStack(Items.GOLD_BLOCK, 64));
                    input.setStack(new ItemStack(Items.GOLD_INGOT, 10));
                })
                .thenExecuteAfter(50, () -> {
                    helper.assertValueEqual(input.getCount(), 10, "A full locked slot must block consumption");
                    helper.assertTrue(chamber.getOutputSlots().getFirst().isEmpty(), "No spill into empty slots");
                    output.setStackUnchecked(ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> helper.assertTrue(output.getCount() == 1, "Expected designated output"))
                .thenExecute(() -> {
                    helper.assertValueEqual(input.getCount(), 1, "One leftover ingot should remain");
                    chamber.setOutputLocks(OutputLocks.NONE);
                })
                .thenWaitUntil(() -> helper.assertTrue(chamber.getOutputSlots().getFirst().getStack().is(Items.GOLD_NUGGET),
                        "Unlocking should allow nuggets again"))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void lockPersistenceAndTierUpgradeKeepGhostItemsSeparate(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.SIMULATION_CHAMBER.get());
        SimulationChamberBlockEntity chamber = helper.getBlockEntity(pos);
        var locks = OutputLocks.NONE.with(0, Items.STICK).with(3, Items.GOLD_BLOCK);
        chamber.setOutputLocks(locks);
        var tag = chamber.saveWithoutMetadata(registry);
        var data = chamber.getUpgradeData(registry);
        chamber.setOutputLocks(OutputLocks.NONE);
        chamber.loadAdditional(tag, registry);
        helper.assertValueEqual(chamber.getOutputLocks(), locks, "Lock save/restore");
        helper.setBlock(pos, ModBlocks.BASIC_MEKANICAL_FACTORY.get());
        SimulationChamberBlockEntity upgraded = helper.getBlockEntity(pos);
        upgraded.parseUpgradeData(registry, data);
        helper.assertValueEqual(upgraded.getOutputLocks(), locks, "Tier upgrade");
        helper.assertTrue(upgraded.getOutputSlots().stream().allMatch(slot -> slot.isEmpty()),
                "Neither saving nor upgrading may turn marks into real stacks");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void combinedRecipeBeatsPlanksUnlessPlanksAreLocked(GameTestHelper helper) {
        Level level = helper.getLevel();
        Ingredient wood = Ingredient.of(Items.OAK_LOG);
        var planks = crafting("first_planks", Items.OAK_PLANKS, wood);
        var chest = crafting("log_with_iron", Items.CHEST, wood, Ingredient.of(Items.IRON_INGOT));
        var charcoal = new RecipeHolder<>(id("fan_charcoal"), new SmeltingRecipe("",
                CookingBookCategory.MISC, wood, new ItemStack(Items.CHARCOAL), 0, 200));
        var cut = new RecipeHolder<>(id("saw_log"),
                new StandardProcessingRecipe.Builder<>(CuttingRecipe::new, id("saw_log"))
                        .require(Items.OAK_LOG).output(Items.STICK).build());
        withRecipes(level.getRecipeManager(), List.of(planks, charcoal, cut, chest), () -> {
            var crafter = AllBlocks.MECHANICAL_CRAFTER.asStack();
            var modules = List.of(slot(AllBlocks.ENCASED_FAN.asItem(), 1), slot(Items.LAVA_BUCKET, 1),
                    slot(AllBlocks.MECHANICAL_SAW.asItem(), 1), slot(crafter.getItem(), 1));
            var woodSlot = slot(Items.OAK_LOG, 16);
            var ironSlot = slot(Items.IRON_INGOT, 1);
            var inputs = List.of(woodSlot, ironSlot);
            var planksOnly = OutputLocks.NONE.with(0, Items.OAK_PLANKS);
            assertOutput(helper, SimulationRecipeResolver.resolve(level, crafter, ItemStack.EMPTY, inputs,
                    List.of(), false).orElseThrow(), Items.CHEST, 1);
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs,
                    List.of(), true, planksOnly).orElseThrow(), Items.OAK_PLANKS, 1);
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true,
                    OutputLocks.NONE.with(1, Items.CHARCOAL)).orElseThrow(), Items.CHARCOAL, 16);
            var plan = SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true).orElseThrow();
            assertOutput(helper, plan, Items.CHEST, 1);
            plan.consume(inputs, List.of());
            helper.assertValueEqual(woodSlot.getCount(), 15, "A full stack must not raise the fan's priority");
            helper.assertValueEqual(ironSlot.getCount(), 0, "Use the extra ingredient");
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs,
                    List.of(), true).orElseThrow(), Items.OAK_PLANKS, 1);
        });
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void complexityAlsoAppliesWithinTheSameProcessingType(GameTestHelper helper) {
        Level level = helper.getLevel();
        var simple = new RecipeHolder<>(id("first_mixing"),
                new StandardProcessingRecipe.Builder<>(MixingRecipe::new, id("first_mixing"))
                        .require(Items.OAK_LOG).output(Items.OAK_PLANKS).build());
        var combined = new RecipeHolder<>(id("combined_mixing"),
                new StandardProcessingRecipe.Builder<>(MixingRecipe::new, id("combined_mixing"))
                        .require(Items.OAK_LOG).require(Items.COPPER_INGOT).output(Items.BARREL).build());
        withRecipes(level.getRecipeManager(), List.of(simple, combined), () -> {
            var modules = List.of(slot(AllBlocks.MECHANICAL_MIXER.asItem(), 1));
            var inputs = List.of(slot(Items.OAK_LOG, 4), slot(Items.COPPER_INGOT, 1));
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true)
                    .orElseThrow(), Items.BARREL, 1);
            assertOutput(helper, SimulationRecipeResolver.resolve(level, modules, inputs, List.of(), true,
                    OutputLocks.NONE.with(0, Items.OAK_PLANKS)).orElseThrow(), Items.OAK_PLANKS, 1);
        });
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 450)
    public static void unrelatedButtonLeavesThePressRunning(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.SIMULATION_CHAMBER.get());
        SimulationChamberBlockEntity chamber = helper.getBlockEntity(pos);
        chamber.getModuleSlot().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
        chamber.setOutputLocks(OutputLocks.NONE.with(0, Items.BIRCH_BUTTON));
        chamber.getEnergyContainer().setEnergy(100_000);
        var iron = chamber.getInputSlots().get(0);
        var outputs = chamber.getOutputSlots();
        helper.startSequence()
                .thenExecuteAfter(20, () -> iron.setStack(new ItemStack(Items.IRON_INGOT, 2)))
                .thenWaitUntil(() -> helper.assertValueEqual(outputs.get(1).getCount(), 2, "Missing iron sheets"))
                .thenExecute(() -> {
                    helper.assertTrue(outputs.get(0).isEmpty() && iron.isEmpty(), "Button slot must stay reserved");
                    helper.assertTrue(outputs.get(1).getStack().is(AllItems.IRON_SHEET.get()), "Wrong output");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 450)
    public static void lockedCapacityLeavesParallelSpaceForGold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.BASIC_MEKANICAL_FACTORY.get());
        SimulationChamberBlockEntity chamber = helper.getBlockEntity(pos);
        chamber.getModuleSlot().setStack(AllBlocks.MECHANICAL_PRESS.asStack());
        chamber.setOutputLocks(OutputLocks.NONE.with(0, AllItems.IRON_SHEET.get()));
        chamber.getEnergyContainer().setEnergy(100_000);
        var iron = chamber.getInputSlots().get(0);
        var gold = chamber.getInputSlots().get(1);
        var outputs = chamber.getOutputSlots();
        outputs.get(0).setStackUnchecked(new ItemStack(AllItems.IRON_SHEET.get(), 63));
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    iron.setStack(new ItemStack(Items.IRON_INGOT, 6));
                    gold.setStack(new ItemStack(Items.GOLD_INGOT, 2));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(outputs.get(1).getCount(), 2, "Gold must not stall"))
                .thenExecute(() -> {
                    helper.assertTrue(outputs.get(1).getStack().is(AllItems.GOLDEN_SHEET.get()), "Wrong sheet");
                    helper.assertValueEqual(outputs.get(0).getCount(), 64, "Only one iron sheet fits");
                    helper.assertValueEqual(iron.getCount(), 5, "Waiting iron was spent");
                    outputs.get(0).setStackUnchecked(ItemStack.EMPTY);
                    chamber.getEnergyContainer().setEnergy(100_000);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(outputs.get(0).getCount(), 5, "Did not resume"))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void missingIngredientProtectsOnlyItsOwnInputs(GameTestHelper helper) {
        Level level = helper.getLevel();
        var locked = crafting("target", Items.CHEST, Ingredient.of(Items.DIAMOND), Ingredient.of(Items.OAK_LOG));
        var wood = crafting("wood", Items.OAK_PLANKS, Ingredient.of(Items.OAK_LOG));
        var safe = crafting("safe", Items.STICK, Ingredient.of(Items.OAK_LOG, Items.BIRCH_LOG));
        var locks = OutputLocks.NONE.with(1, Items.CHEST);
        var crafter = AllBlocks.MECHANICAL_CRAFTER.asStack();
        var oak = slot(Items.OAK_LOG, 2);
        var birch = slot(Items.BIRCH_LOG, 2);
        var inputs = List.of(oak, birch);
        withRecipes(level.getRecipeManager(), List.of(locked, wood, safe), () -> {
            var plan = SimulationRecipeResolver.resolve(level, crafter, ItemStack.EMPTY, inputs,
                    List.of(), false, locks).orElseThrow();
            assertOutput(helper, plan, Items.STICK, 1);
            plan.consume(inputs, List.of());
            var space = new FactoryOutputReservation(locks, 1,
                    List.of(slot(Items.AIR, 0), slot(Items.AIR, 0), slot(Items.AIR, 0), slot(Items.AIR, 0)), List.of());
            var batch = plan.stack(level, inputs, List.of(), 8, space);
            helper.assertValueEqual(batch.operations(), 2, "Stack copies must not switch to protected oak");
            helper.assertValueEqual(oak.getCount(), 2, "Do not touch the waiting logs");
            helper.assertTrue(SimulationRecipeResolver.resolve(level, crafter, ItemStack.EMPTY, inputs,
                    List.of(), false, locks).isEmpty(), "Wait for the missing diamond");
            var ready = List.of(oak, slot(Items.DIAMOND, 1));
            assertOutput(helper, SimulationRecipeResolver.resolve(level, crafter, ItemStack.EMPTY, ready,
                    List.of(), false, locks).orElseThrow(), Items.CHEST, 1);
        });
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 450)
    public static void formedFactorySkipsFullTargetAndResumes(GameTestHelper helper) {
        MekanicalFactoryControllerBlockEntity controller = buildFactory(helper);
        helper.startSequence().thenIdle(20)
                .thenWaitUntil(() -> helper.assertTrue(controller.getMultiblock().isFormed(), "Unformed"))
                .thenExecute(() -> {
                    controller.setOutputLocks(OutputLocks.NONE.with(0, AllItems.IRON_SHEET.get()));
                    controller.getCatalystSlots().get(0).setStack(AllBlocks.MECHANICAL_PRESS.asStack());
                    controller.getOutputSlots().get(0).setStack(new ItemStack(AllItems.IRON_SHEET.get(), 64));
                    controller.getInputSlots().get(0).setStack(new ItemStack(Items.IRON_INGOT));
                    controller.getInputSlots().get(1).setStack(new ItemStack(Items.GOLD_INGOT));
                    controller.getEnergyContainer().setEnergy(100_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(controller.getOutputSlots().get(1).getStack()
                        .is(AllItems.GOLDEN_SHEET.get()), "Independent gold should be pressed"))
                .thenExecuteAfter(10, () -> {
                    helper.assertValueEqual(controller.getInputSlots().get(0).getCount(), 1, "Iron must wait");
                    controller.getOutputSlots().get(0).setStack(ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(controller.getOutputSlots().get(0).getCount(), 1, "Resume"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void parallelLanesShareLockedCapacityAndResumeAfterExtraction(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.BASIC_MEKANICAL_FACTORY.get());
        SimulationChamberBlockEntity chamber = helper.getBlockEntity(pos);
        helper.assertTrue(chamber.getParallelProcessCount() > 1, "Expected a parallel factory");
        var input = chamber.getInputSlots().getFirst();
        var output = chamber.getOutputSlots().get(3);
        chamber.getModuleSlot().setStack(AllBlocks.MECHANICAL_CRAFTER.asStack());
        chamber.setOutputLocks(OutputLocks.NONE.with(3, Items.GOLD_BLOCK));
        chamber.getEnergyContainer().setEnergy(100_000);
        output.setStackUnchecked(new ItemStack(Items.GOLD_BLOCK, 63));
        helper.startSequence()
                .thenExecuteAfter(20, () -> input.setStack(new ItemStack(Items.GOLD_INGOT, 28)))
                .thenWaitUntil(() -> helper.assertValueEqual(output.getCount(), 64, "One free space"))
                .thenExecuteAfter(30, () -> {
                    helper.assertValueEqual(input.getCount(), 19, "Only one lane can fill the last space");
                    helper.assertTrue(chamber.getOutputSlots().subList(0, 3).stream().allMatch(slot -> slot.isEmpty()),
                            "Parallel output must stay inside the marked slot");
                    output.setStackUnchecked(ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(output.getCount(), 2, "Remaining lanes resume"))
                .thenExecute(() -> helper.assertValueEqual(input.getCount(), 1, "Do not craft nuggets"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void formedFactoryRespectsLocksBeforeAndAfterChangingTheTarget(GameTestHelper helper) {
        MekanicalFactoryControllerBlockEntity controller = buildFactory(helper);
        helper.startSequence()
                .thenIdle(20)
                .thenWaitUntil(() -> helper.assertTrue(controller.getMultiblock().isFormed(), "Factory did not form"))
                .thenExecute(() -> {
                    controller.setOutputLocks(OutputLocks.NONE.with(2, Items.GOLD_BLOCK));
                    controller.getCatalystSlots().getFirst().setStack(AllBlocks.MECHANICAL_CRAFTER.asStack());
                    controller.getInputSlots().getFirst().setStack(new ItemStack(Items.GOLD_INGOT, 8));
                    controller.getEnergyContainer().setEnergy(100_000);
                })
                .thenExecuteAfter(35, () -> {
                    helper.assertValueEqual(controller.getEnergyContainer().getEnergy(), 100_000L,
                            "Missing ingredients must not spend energy");
                    helper.assertValueEqual(controller.getInputSlots().getFirst().getCount(), 8,
                            "Wait for the ninth ingot");
                    controller.getInputSlots().getFirst().setStack(new ItemStack(Items.GOLD_INGOT, 10));
                })
                .thenWaitUntil(() -> helper.assertTrue(controller.getOutputSlots().get(2).getStack().is(Items.GOLD_BLOCK),
                        "The locked block should reach the third slot"))
                .thenExecute(() -> {
                    helper.assertValueEqual(controller.getInputSlots().getFirst().getCount(), 1, "One ingot left");
                    controller.setOutputLocks(OutputLocks.NONE.with(1, Items.GOLD_NUGGET));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(controller.getOutputSlots().get(1).getCount(), 9,
                        "The new filter must be applied to the next operation"))
                .thenExecute(() -> helper.assertValueEqual(controller.getOutputSlots().get(2).getCount(), 1,
                        "Changing a filter must not move or erase existing outputs"))
                .thenSucceed();
    }

    private static MekanicalFactoryControllerBlockEntity buildFactory(GameTestHelper helper) {
        BlockPos controllerPos = new BlockPos(1, 2, 1);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 1), new BlockPos(2, 3, 3))) {
            if (!pos.equals(new BlockPos(1, 2, 2))) {
                helper.setBlock(pos, ModBlocks.MEKANICAL_FACTORY_CASING.get());
            }
        }
        helper.setBlock(new BlockPos(1, 2, 3), ModBlocks.MEKANICAL_FACTORY_PORT.get());
        helper.setBlock(controllerPos, ModBlocks.FLUID_MEKANICAL_FACTORY.get());
        return helper.getBlockEntity(controllerPos);
    }

    private static RecipeHolder<ShapelessRecipe> crafting(String path, Item result, Ingredient... ingredients) {
        NonNullList<Ingredient> inputs = NonNullList.create();
        inputs.addAll(List.of(ingredients));
        return new RecipeHolder<>(id(path), new ShapelessRecipe("", CraftingBookCategory.MISC,
                new ItemStack(result), inputs));
    }

    private static void assertOutput(GameTestHelper helper, SimulationRecipeResolver.ExecutionPlan plan,
                                     Item item, int count) {
        helper.assertValueEqual(plan.itemResults().size(), 1, "Expected one output item type");
        ItemStack result = plan.itemResults().getFirst();
        helper.assertTrue(result.is(item), "Unexpected output: " + result);
        helper.assertValueEqual(result.getCount(), count, "Unexpected output count");
    }

    private static BasicInventorySlot slot(Item item, int count) {
        BasicInventorySlot slot = BasicInventorySlot.at(null, 0, 0);
        slot.setStack(new ItemStack(item, count));
        return slot;
    }

    private static void withRecipes(RecipeManager manager, List<RecipeHolder<?>> recipes, Runnable test) {
        List<RecipeHolder<?>> original = List.copyOf(manager.getOrderedRecipes());
        manager.replaceRecipes(recipes);
        SimulationRecipeResolver.invalidateRecipeData(manager);
        try {
            test.run();
        } finally {
            manager.replaceRecipes(original);
            SimulationRecipeResolver.invalidateRecipeData(manager);
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MekanicalCreate.MOD_ID, path);
    }
}
