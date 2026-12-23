package io.github.langqi99.mekanicalcreate.registry;

import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryCasingBlockEntity;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryControllerBlockEntity;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryPortBlockEntity;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryUpgradeCoreBlockEntity;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import java.util.Optional;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeDeferredRegister;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import mekanism.common.tile.base.TileEntityMekanism;
import net.neoforged.bus.api.IEventBus;

public final class ModBlockEntities {
    private static final TileEntityTypeDeferredRegister TYPES = new TileEntityTypeDeferredRegister(MekanicalCreate.MOD_ID);

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> SIMULATION_CHAMBER =
            registerMachine(ModBlocks.SIMULATION_CHAMBER);

    public static final TileEntityTypeRegistryObject<MekanicalFactoryControllerBlockEntity> FLUID_MEKANICAL_FACTORY = TYPES
            .mekBuilder(ModBlocks.FLUID_MEKANICAL_FACTORY, FactoryAddons::controller)
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .without(Capabilities.ITEM.block())
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryCasingBlockEntity> MEKANICAL_FACTORY_CASING = TYPES
            .mekBuilder(ModBlocks.MEKANICAL_FACTORY_CASING, MekanicalFactoryCasingBlockEntity::new)
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .without(Capabilities.ITEM.block())
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryPortBlockEntity> MEKANICAL_FACTORY_PORT = TYPES
            .mekBuilder(ModBlocks.MEKANICAL_FACTORY_PORT, MekanicalFactoryPortBlockEntity::new)
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .withSimple(Capabilities.CONFIGURABLE)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_SPEED_CORE = TYPES
            .mekBuilder(ModBlocks.MEKANICAL_FACTORY_SPEED_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_SPEED_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    static final Optional<TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity>> MEKANICAL_FACTORY_STACK_CORE =
            ModBlocks.MEKANICAL_FACTORY_STACK_CORE.map(block -> TYPES
                    .mekBuilder(block, (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(block, pos, state))
                    .clientTicker(TileEntityMekanism::tickClient)
                    .serverTicker(TileEntityMekanism::tickServer)
                    .build());

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_ENERGY_CORE = TYPES
            .mekBuilder(ModBlocks.MEKANICAL_FACTORY_ENERGY_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_ENERGY_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_FLUID_CORE = TYPES
            .mekBuilder(ModBlocks.MEKANICAL_FACTORY_FLUID_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_FLUID_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_CATALYST_CORE = TYPES
            .mekBuilder(ModBlocks.MEKANICAL_FACTORY_CATALYST_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_CATALYST_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> BASIC_MEKANICAL_FACTORY =
            registerMachine(ModBlocks.BASIC_MEKANICAL_FACTORY);

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> ADVANCED_MEKANICAL_FACTORY =
            registerMachine(ModBlocks.ADVANCED_MEKANICAL_FACTORY);

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> ELITE_MEKANICAL_FACTORY =
            registerMachine(ModBlocks.ELITE_MEKANICAL_FACTORY);

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> ULTIMATE_MEKANICAL_FACTORY =
            registerMachine(ModBlocks.ULTIMATE_MEKANICAL_FACTORY);

    static TileEntityTypeRegistryObject<SimulationChamberBlockEntity> registerMachine(BlockRegistryObject<?, ?> block) {
        return TYPES.mekBuilder(block, (pos, state) -> FactoryAddons.machine(block, pos, state))
                .clientTicker(TileEntityMekanism::tickClient)
                .serverTicker(TileEntityMekanism::tickServer)
                .withSimple(Capabilities.CONFIG_CARD)
                .build();
    }

    private ModBlockEntities() {
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
