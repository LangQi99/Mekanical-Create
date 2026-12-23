package io.github.langqi99.mekanicalcreate.registry;

import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.content.FactoryStressPortBlock;
import io.github.langqi99.mekanicalcreate.content.FactoryStressPortBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Keep the original inline stress gauge and its inventory item loadable in existing saves. */
public final class ModStress {
    public static final String STRESS_PORT_ID = "mekanical_factory_stress_port";

    private static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, MekanicalCreate.MOD_ID);
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, MekanicalCreate.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MekanicalCreate.MOD_ID);

    public static final RegistryObject<FactoryStressPortBlock> STRESS_PORT = BLOCKS.register(
            STRESS_PORT_ID,
            () -> new FactoryStressPortBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final RegistryObject<BlockItem> STRESS_PORT_ITEM =
            ITEMS.register(STRESS_PORT_ID, () -> new BlockItem(STRESS_PORT.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<?>> STRESS_PORT_BE =
            BLOCK_ENTITIES.register(STRESS_PORT_ID, () -> BlockEntityType.Builder
                    .of(FactoryStressPortBlockEntity::new, STRESS_PORT.get())
                    .build(null));

    private ModStress() {
    }

    @SuppressWarnings("unchecked")
    public static BlockEntityType<FactoryStressPortBlockEntity> stressPortType() {
        return (BlockEntityType<FactoryStressPortBlockEntity>) STRESS_PORT_BE.get();
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }
}
