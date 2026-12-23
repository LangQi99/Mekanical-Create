package io.github.langqi99.mekanicalcreate.gametest;

import com.simibubi.create.AllBlocks;
import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.content.OutputLocks;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import io.github.langqi99.mekanicalcreate.registry.FactoryAddons;
import io.github.langqi99.mekanicalcreate.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registries.MekanismItems;
import mekanism.common.upgrade.IUpgradeData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MekanicalCreate.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactoryUpgradeGameTests {
    private FactoryUpgradeGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void tierInstallersPreserveEveryMachineInventory(GameTestHelper helper) {
        checkTierInstallers(helper, 2, false);
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void tierInstallersPreserveFullyChargedUpgradedBuffer(GameTestHelper helper) {
        checkTierInstallers(helper, Upgrade.ENERGY.getMax(), true);
    }

    private static void checkTierInstallers(GameTestHelper helper, int energyCards, boolean fillBeforeEachUpgrade) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.SIMULATION_CHAMBER.get());
        helper.runAfterDelay(2, () -> {
            SimulationChamberBlockEntity original = helper.getBlockEntity(pos);
            List<mekanism.api.inventory.IInventorySlot> slots = original.getInventorySlots(null);
            slots.get(0).setStack(AllBlocks.ENCASED_FAN.asStack());
            slots.get(1).setStack(new ItemStack(Items.WATER_BUCKET, 1));
            for (int input = 0; input < SimulationChamberBlockEntity.INPUT_COUNT; input++) {
                slots.get(input + 2).setStack(new ItemStack(Items.BARRIER, input + 1));
            }
            for (int output = 0; output < SimulationChamberBlockEntity.OUTPUT_COUNT; output++) {
                slots.get(output + 18).setStack(new ItemStack(Items.STRUCTURE_VOID, output + 11));
            }
            original.setOutputLocks(OutputLocks.NONE.with(2, Items.STRUCTURE_VOID));
            original.getEnergyContainer().setEnergy(12_345);
            original.getComponent().addUpgrades(Upgrade.SPEED, 3);
            original.getComponent().addUpgrades(Upgrade.ENERGY, energyCards);

            var player = helper.makeMockPlayer(GameType.CREATIVE);
            player.setShiftKeyDown(true);
            player.setPos(helper.absolutePos(pos).getCenter());
            List<ItemStack> installers = new ArrayList<>(List.of(
                    MekanismItems.BASIC_TIER_INSTALLER.asStack(),
                    MekanismItems.ADVANCED_TIER_INSTALLER.asStack(),
                    MekanismItems.ELITE_TIER_INSTALLER.asStack(),
                    MekanismItems.ULTIMATE_TIER_INSTALLER.asStack()));
            List<BlockRegistryObject<?, ?>> expectedBlocks = new ArrayList<>(List.of(
                    ModBlocks.BASIC_MEKANICAL_FACTORY,
                    ModBlocks.ADVANCED_MEKANICAL_FACTORY,
                    ModBlocks.ELITE_MEKANICAL_FACTORY,
                    ModBlocks.ULTIMATE_MEKANICAL_FACTORY));
            for (var factory : FactoryAddons.extended()) {
                String installer = factory.block().getId().getPath().replace("_mekanical_factory", "_tier_installer");
                installers.add(new ItemStack(BuiltInRegistries.ITEM.get(
                        ResourceLocation.fromNamespaceAndPath("mekanism_extras", installer))));
                expectedBlocks.add(factory.block());
            }
            for (int tier = 0; tier < installers.size(); tier++) {
                SimulationChamberBlockEntity current = helper.getBlockEntity(pos);
                long capacity = current.getEnergyContainer().getMaxEnergy();
                if (fillBeforeEachUpgrade) {
                    current.getEnergyContainer().setEnergy(capacity);
                }
                ItemStack installer = installers.get(tier);
                player.setItemInHand(InteractionHand.MAIN_HAND, installer);
                BlockPos absolute = helper.absolutePos(pos);
                var hit = new BlockHitResult(absolute.getCenter(), Direction.UP, absolute, false);
                InteractionResult result = installer.useOn(new UseOnContext(helper.getLevel(), player,
                        InteractionHand.MAIN_HAND, installer, hit));
                helper.assertTrue(result.consumesAction(), "factory installer did not apply");
                Block expectedBlock = expectedBlocks.get(tier).get();
                helper.assertTrue(helper.getBlockState(pos).is(expectedBlock),
                        "factory installer created the wrong factory tier");

                SimulationChamberBlockEntity upgraded = helper.getBlockEntity(pos);
                helper.assertValueEqual(upgraded.getParallelProcessCount(), 3 + 2 * tier, "wrong process count");
                helper.assertValueEqual(upgraded.getOutputLocks().get(2), Items.STRUCTURE_VOID, "lost output lock");
                List<mekanism.api.inventory.IInventorySlot> upgradedSlots = upgraded.getInventorySlots(null);
                helper.assertTrue(upgradedSlots.get(0).getStack().is(AllBlocks.ENCASED_FAN.asItem()),
                        "factory installer lost the processing module");
                helper.assertTrue(upgradedSlots.get(1).getStack().is(Items.WATER_BUCKET),
                        "factory installer lost the condition item");
                for (int input = 0; input < SimulationChamberBlockEntity.INPUT_COUNT; input++) {
                    ItemStack stack = upgradedSlots.get(input + 2).getStack();
                    helper.assertTrue(stack.is(Items.BARRIER) && stack.getCount() == input + 1,
                            "factory installer lost input stack " + input);
                }
                for (int output = 0; output < SimulationChamberBlockEntity.OUTPUT_COUNT; output++) {
                    ItemStack stack = upgradedSlots.get(output + 18).getStack();
                    helper.assertTrue(stack.is(Items.STRUCTURE_VOID) && stack.getCount() == output + 11,
                            "factory installer lost output stack " + output);
                }
                if (fillBeforeEachUpgrade) {
                    helper.assertValueEqual(upgraded.getEnergyContainer().getMaxEnergy(), 2 * capacity,
                            "tier did not double the upgraded energy capacity");
                }
                helper.assertValueEqual(upgraded.getEnergyContainer().getEnergy(), fillBeforeEachUpgrade ? capacity : 12_345L,
                        "factory installer lost stored energy");
                helper.assertValueEqual(upgraded.getComponent().getUpgrades(Upgrade.SPEED), 3,
                        "factory installer lost installed upgrades");
                helper.assertValueEqual(upgraded.getComponent().getUpgrades(Upgrade.ENERGY), energyCards,
                        "factory installer lost installed energy upgrades");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void upgradeSnapshotDoesNotDependOnRemovedMachineSlots(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.SIMULATION_CHAMBER.get());
        helper.runAfterDelay(2, () -> {
            SimulationChamberBlockEntity original = helper.getBlockEntity(pos);
            List<mekanism.api.inventory.IInventorySlot> oldSlots = original.getInventorySlots(null);
            oldSlots.get(0).setStack(AllBlocks.MILLSTONE.asStack());
            oldSlots.get(2).setStack(new ItemStack(Items.DIAMOND, 23));
            oldSlots.get(18).setStack(new ItemStack(Items.EMERALD, 17));
            original.getEnergyContainer().setEnergy(54_321);

            IUpgradeData snapshot = original.getUpgradeData(helper.getLevel().registryAccess());
            for (mekanism.api.inventory.IInventorySlot slot : oldSlots) {
                slot.setStack(ItemStack.EMPTY);
            }
            original.getEnergyContainer().setEnergy(0);

            helper.setBlock(pos, ModBlocks.BASIC_MEKANICAL_FACTORY.get());
            SimulationChamberBlockEntity upgraded = helper.getBlockEntity(pos);
            upgraded.parseUpgradeData(helper.getLevel().registryAccess(), snapshot);
            List<mekanism.api.inventory.IInventorySlot> restored = upgraded.getInventorySlots(null);

            helper.assertTrue(restored.get(0).getStack().is(AllBlocks.MILLSTONE.asItem()),
                    "upgrade snapshot retained a live reference to the old module slot");
            helper.assertTrue(restored.get(2).getStack().is(Items.DIAMOND)
                            && restored.get(2).getStack().getCount() == 23,
                    "upgrade snapshot retained a live reference to the old input slot");
            helper.assertTrue(restored.get(18).getStack().is(Items.EMERALD)
                            && restored.get(18).getStack().getCount() == 17,
                    "upgrade snapshot retained a live reference to the old output slot");
            helper.assertValueEqual(upgraded.getEnergyContainer().getEnergy(), 54_321L,
                    "upgrade snapshot retained a live reference to the old energy container");
            helper.succeed();
        });
    }
}
