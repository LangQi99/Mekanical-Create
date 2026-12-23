package io.github.langqi99.mekanicalcreate.content;

import mekanism.common.block.prefab.BlockBasicMultiblock;
import mekanism.common.content.blocktype.BlockTypeTile;
import net.minecraft.world.level.material.MapColor;

public final class BlockMekanicalFactoryController extends BlockBasicMultiblock<MekanicalFactoryControllerBlockEntity> {
    public BlockMekanicalFactoryController(BlockTypeTile<MekanicalFactoryControllerBlockEntity> type) {
        super(type, properties -> properties.mapColor(MapColor.METAL));
    }
}
