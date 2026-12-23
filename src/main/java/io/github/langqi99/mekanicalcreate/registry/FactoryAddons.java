package io.github.langqi99.mekanicalcreate.registry;

import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryControllerBlockEntity;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/** Keep optional API types out of the base machines' class signatures. */
public final class FactoryAddons {
    public record Extended(BlockRegistryObject<?, ?> block,
                           TileEntityTypeRegistryObject<SimulationChamberBlockEntity> tile, int processes, int slotMultiplier) {
    }

    private static List<Extended> extended = List.of();
    private static Upgrade stack;
    private static boolean patterns;

    private FactoryAddons() {
    }

    static void register() {
        if (ModList.get().isLoaded("mekanism_extras")) {
            extended = ExtraFactories.register();
            stack = ExtraFactories.stackUpgrade();
        }
        if (ModList.get().isLoaded("mekenergistics") && hasPatternApi()) {
            MeFactories.register();
            patterns = true;
        }
    }

    public static boolean patternsEnabled() {
        return patterns;
    }

    private static boolean hasPatternApi() {
        // Older releases use replacement blocks and do not provide the host SPI.
        try {
            Class.forName("com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost",
                    false, FactoryAddons.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public static List<Extended> extended() {
        return extended;
    }

    public static List<Component> upgradeInfo(SimulationChamberBlockEntity tile, Upgrade upgrade, List<Component> info) {
        return stack != null && upgrade == stack ? ExtraFactories.stackInfo(tile) : info;
    }

    public static int operationsPerLane(SimulationChamberBlockEntity tile) {
        return stack == null || !tile.getSupportedUpgrade().contains(stack) ? 1
                : 1 << Math.min(stack.getMax(), tile.getComponent().getUpgrades(stack));
    }

    static SimulationChamberBlockEntity machine(BlockRegistryObject<?, ?> block, BlockPos pos, BlockState state) {
        return patterns ? MeFactories.machine(block, pos, state) : new SimulationChamberBlockEntity(block, pos, state);
    }

    static MekanicalFactoryControllerBlockEntity controller(BlockPos pos, BlockState state) {
        return patterns ? MeFactories.controller(pos, state) : new MekanicalFactoryControllerBlockEntity(pos, state);
    }
}
