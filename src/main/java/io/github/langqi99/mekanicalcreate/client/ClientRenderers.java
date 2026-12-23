package io.github.langqi99.mekanicalcreate.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import io.github.langqi99.mekanicalcreate.registry.FactoryAddons;
import io.github.langqi99.mekanicalcreate.registry.ModBlockEntities;
import io.github.langqi99.mekanicalcreate.registry.ModStress;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** Renderer registration in a dedicated MOD-bus client subscriber (Create addon pattern). */
@EventBusSubscriber(modid = MekanicalCreate.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientRenderers {
    static final PartialModel SHAFT_BEARING = PartialModel.of(
            new ResourceLocation(MekanicalCreate.MOD_ID, "block/machine_shaft_bearing"));

    private ClientRenderers() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModStress.stressPortType(), StressInterfaceRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SIMULATION_CHAMBER.get(),
                MachineShaftHubRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BASIC_MEKANICAL_FACTORY.get(),
                MachineShaftHubRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ADVANCED_MEKANICAL_FACTORY.get(),
                MachineShaftHubRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ELITE_MEKANICAL_FACTORY.get(),
                MachineShaftHubRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ULTIMATE_MEKANICAL_FACTORY.get(),
                MachineShaftHubRenderer::new);
        FactoryAddons.extended().forEach(factory -> event.registerBlockEntityRenderer(
                factory.tile().get(), MachineShaftHubRenderer::new));
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_MEKANICAL_FACTORY.get(),
                MachineShaftHubRenderer::new);
    }
}
