package io.github.langqi99.mekanicalcreate.registry;

import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryCasingBlockEntity;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryControllerBlockEntity;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryPortBlockEntity;
import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryUpgradeCoreBlockEntity;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import java.util.Optional;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeDeferredRegister;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraftforge.eventbus.api.IEventBus;

public final class ModBlockEntities {
    private static final TileEntityTypeDeferredRegister TYPES = new TileEntityTypeDeferredRegister(MekanicalCreate.MOD_ID);

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> SIMULATION_CHAMBER = TYPES
            .builder(ModBlocks.SIMULATION_CHAMBER, SimulationChamberBlockEntity::new)
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryControllerBlockEntity> FLUID_MEKANICAL_FACTORY = TYPES
            .builder(ModBlocks.FLUID_MEKANICAL_FACTORY, MekanicalFactoryControllerBlockEntity::new)
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryCasingBlockEntity> MEKANICAL_FACTORY_CASING = TYPES
            .builder(ModBlocks.MEKANICAL_FACTORY_CASING, MekanicalFactoryCasingBlockEntity::new)
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryPortBlockEntity> MEKANICAL_FACTORY_PORT = TYPES
            .builder(ModBlocks.MEKANICAL_FACTORY_PORT, MekanicalFactoryPortBlockEntity::new)
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_SPEED_CORE = TYPES
            .builder(ModBlocks.MEKANICAL_FACTORY_SPEED_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_SPEED_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_ENERGY_CORE = TYPES
            .builder(ModBlocks.MEKANICAL_FACTORY_ENERGY_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_ENERGY_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_FLUID_CORE = TYPES
            .builder(ModBlocks.MEKANICAL_FACTORY_FLUID_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_FLUID_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity> MEKANICAL_FACTORY_CATALYST_CORE = TYPES
            .builder(ModBlocks.MEKANICAL_FACTORY_CATALYST_CORE,
                    (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(
                            ModBlocks.MEKANICAL_FACTORY_CATALYST_CORE, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> BASIC_MEKANICAL_FACTORY = TYPES
            .builder(ModBlocks.BASIC_MEKANICAL_FACTORY,
                    (pos, state) -> new SimulationChamberBlockEntity(ModBlocks.BASIC_MEKANICAL_FACTORY, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> ADVANCED_MEKANICAL_FACTORY = TYPES
            .builder(ModBlocks.ADVANCED_MEKANICAL_FACTORY,
                    (pos, state) -> new SimulationChamberBlockEntity(ModBlocks.ADVANCED_MEKANICAL_FACTORY, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> ELITE_MEKANICAL_FACTORY = TYPES
            .builder(ModBlocks.ELITE_MEKANICAL_FACTORY,
                    (pos, state) -> new SimulationChamberBlockEntity(ModBlocks.ELITE_MEKANICAL_FACTORY, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    public static final TileEntityTypeRegistryObject<SimulationChamberBlockEntity> ULTIMATE_MEKANICAL_FACTORY = TYPES
            .builder(ModBlocks.ULTIMATE_MEKANICAL_FACTORY,
                    (pos, state) -> new SimulationChamberBlockEntity(ModBlocks.ULTIMATE_MEKANICAL_FACTORY, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .build();

    static final Optional<TileEntityTypeRegistryObject<MekanicalFactoryUpgradeCoreBlockEntity>> MEKANICAL_FACTORY_STACK_CORE =
            ModBlocks.MEKANICAL_FACTORY_STACK_CORE.map(block -> TYPES.builder(block,
                            (pos, state) -> new MekanicalFactoryUpgradeCoreBlockEntity(block, pos, state))
                    .clientTicker(TileEntityMekanism::tickClient)
                    .serverTicker(TileEntityMekanism::tickServer)
                    .build());

    static TileEntityTypeRegistryObject<SimulationChamberBlockEntity> registerMachine(BlockRegistryObject<?, ?> block) {
        return TYPES.builder(block, (pos, state) -> new SimulationChamberBlockEntity(block, pos, state))
                .clientTicker(TileEntityMekanism::tickClient)
                .serverTicker(TileEntityMekanism::tickServer)
                .build();
    }

    private ModBlockEntities() {
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
