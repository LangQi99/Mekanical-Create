package io.github.langqi99.mekanicalcreate.registry;

import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import java.util.List;
import mekanism.api.Upgrade;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.resource.PathPackResources;

/** Keep optional API types out of the base machines' class signatures. */
public final class FactoryAddons {
    public record Extended(BlockRegistryObject<?, ?> block,
                           TileEntityTypeRegistryObject<SimulationChamberBlockEntity> tile, int processes, int slotMultiplier) {
    }

    private static List<Extended> extended = List.of();
    private static Upgrade stack;

    private FactoryAddons() {
    }

    static void register(IEventBus bus) {
        if (ModList.get().isLoaded("mekanism_extras")) {
            bus.addListener(FactoryAddons::addExtrasData);
            extended = ExtraFactories.register();
            stack = ExtraFactories.stackUpgrade();
        }
    }

    // Forge 1.20.1 ignores top-level loot table conditions. Only load the
    // drops when the corresponding blocks and items actually exist.
    private static void addExtrasData(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.SERVER_DATA) {
            var file = ModList.get().getModFileById(MekanicalCreate.MOD_ID).getFile();
            event.addRepositorySource(consumer -> {
                var pack = Pack.readMetaAndCreate("mekanicalcreate:extras", Component.literal("Mekanical Create · Extras"),
                        true, id -> new PathPackResources(id, true, file.findResource("extras")),
                        PackType.SERVER_DATA, Pack.Position.BOTTOM, PackSource.BUILT_IN);
                if (pack != null) {
                    consumer.accept(pack);
                }
            });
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
}
