package io.github.langqi99.mekanicalcreate.registry;

import com.jerry.mekextras.api.ExtraUpgrade;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeTier;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeUpgradeable;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraUpgradeUtils;
import io.github.langqi99.mekanicalcreate.ModLang;
import io.github.langqi99.mekanicalcreate.content.ModBlockShapes;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import java.util.ArrayList;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.api.tier.BaseTier;
import mekanism.common.block.attribute.AttributeUpgradeSupport;
import mekanism.common.content.blocktype.Machine;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registries.MekanismSounds;
import net.minecraft.network.chat.Component;

/** Wire the Extras installers into the existing Mekanism upgrade-data path. */
final class ExtraFactories {
    private ExtraFactories() {
    }

    static Upgrade stackUpgrade() {
        return ExtraUpgrade.STACK;
    }

    static List<Component> stackInfo(SimulationChamberBlockEntity tile) {
        return ExtraUpgradeUtils.getExpScaledInfo(new ArrayList<>(), tile, ExtraUpgrade.STACK);
    }

    static List<FactoryAddons.Extended> register() {
        List<FactoryAddons.Extended> factories = new ArrayList<>();
        Machine<SimulationChamberBlockEntity> previous = ModBlocks.ULTIMATE_MEKANICAL_FACTORY_TYPE;
        for (ExtraFactoryTier tier : ExtraFactoryTier.values()) {
            int index = factories.size();
            long capacity = SimulationChamberBlockEntity.getBaseEnergyCapacity(BaseTier.ULTIMATE) << (index + 1);
            Machine<SimulationChamberBlockEntity> type = Machine.MachineBuilder
                    .createMachine(() -> FactoryAddons.extended().get(index).tile(), ModLang.DESCRIPTION_SIMULATION_CHAMBER)
                    .withGui(() -> ModMenus.SIMULATION_CHAMBER)
                    .withSound(MekanismSounds.ENRICHMENT_CHAMBER)
                    .withEnergyConfig(SimulationChamberBlockEntity::getBaseEnergyUsage, () -> capacity)
                    .with(new ExtraAttributeTier<>(tier), AttributeUpgradeSupport.create(
                            Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING, ExtraUpgrade.STACK))
                    .withSideConfig(TransmissionType.ITEM, TransmissionType.ENERGY)
                    .withCustomShape(ModBlockShapes.SIMULATION_CHAMBER)
                    .build();
            var block = ModBlocks.registerMachine(tier.getAdvanceTier().getLowerName() + "_mekanical_factory", type);
            previous.add(new ExtraAttributeUpgradeable(() -> block));
            factories.add(new FactoryAddons.Extended(block, ModBlockEntities.registerMachine(block),
                    tier.processes, 8 << tier.ordinal()));
            previous = type;
        }
        return List.copyOf(factories);
    }
}
