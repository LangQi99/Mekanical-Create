package io.github.langqi99.mekanicalcreate.registry;

import com.jerry.mekanism_extras.api.ExtraUpgrade;
import com.jerry.mekanism_extras.common.block.attribute.ExtraAttributeTier;
import com.jerry.mekanism_extras.common.block.attribute.ExtraAttributeUpgradeable;
import com.jerry.mekanism_extras.common.tier.ExtraFactoryTier;
import com.jerry.mekanism_extras.common.util.ExtraUpgradeUtils;
import io.github.langqi99.mekanicalcreate.ModLang;
import io.github.langqi99.mekanicalcreate.content.ModBlockShapes;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.api.tier.BaseTier;
import mekanism.common.block.attribute.AttributeStateFacing;
import mekanism.common.block.attribute.Attributes;
import mekanism.common.content.blocktype.BlockTypeTile;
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
        return ExtraUpgradeUtils.getMultScaledInfo(new ArrayList<>(), tile, ExtraUpgrade.STACK);
    }

    static List<FactoryAddons.Extended> register() {
        List<FactoryAddons.Extended> factories = new ArrayList<>();
        BlockTypeTile<SimulationChamberBlockEntity> previous = ModBlocks.ULTIMATE_MEKANICAL_FACTORY_TYPE;
        for (ExtraFactoryTier tier : ExtraFactoryTier.values()) {
            int index = factories.size();
            var capacity = SimulationChamberBlockEntity.getBaseEnergyCapacity(BaseTier.ULTIMATE).multiply(2L << index);
            BlockTypeTile<SimulationChamberBlockEntity> type = BlockTypeTile.BlockTileBuilder
                    .createBlock(() -> FactoryAddons.extended().get(index).tile(), ModLang.DESCRIPTION_SIMULATION_CHAMBER)
                    .withGui(() -> ModMenus.SIMULATION_CHAMBER)
                    .withSound(MekanismSounds.ENRICHMENT_CHAMBER)
                    .withEnergyConfig(SimulationChamberBlockEntity::getBaseEnergyUsage, () -> capacity)
                    .with(Attributes.ACTIVE_LIGHT, new AttributeStateFacing(), Attributes.INVENTORY,
                            Attributes.SECURITY, Attributes.REDSTONE, Attributes.COMPARATOR, new ExtraAttributeTier<>(tier))
                    .withSupportedUpgrades(EnumSet.of(Upgrade.SPEED, Upgrade.ENERGY, Upgrade.MUFFLING, ExtraUpgrade.STACK))
                    .withCustomShape(ModBlockShapes.SIMULATION_CHAMBER)
                    .build();
            var block = ModBlocks.registerFactory(tier.getAdvanceTier().getLowerName() + "_mekanical_factory", type);
            previous.add(new ExtraAttributeUpgradeable(() -> block));
            factories.add(new FactoryAddons.Extended(block, ModBlockEntities.registerMachine(block),
                    tier.processes, 8 << tier.ordinal()));
            previous = type;
        }
        return List.copyOf(factories);
    }
}
