package io.github.langqi99.mekanicalcreate.content;

import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/** Only a registry key crosses the network. A filter can never supply an item stack. */
public record OutputLockPayload(int containerId, int slot, ResourceLocation itemId) implements CustomPacketPayload {
    private static final Type<OutputLockPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MekanicalCreate.MOD_ID, "output_lock"));
    private static final StreamCodec<RegistryFriendlyByteBuf, OutputLockPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OutputLockPayload::containerId,
            ByteBufCodecs.VAR_INT, OutputLockPayload::slot,
            ResourceLocation.STREAM_CODEC, OutputLockPayload::itemId, OutputLockPayload::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, OutputLockPayload::handle);
    }

    @Override
    public @NotNull Type<OutputLockPayload> type() {
        return TYPE;
    }

    private void handle(IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()
                || !(player.containerMenu instanceof MekanismTileContainer<?> menu)
                || containerId != menu.containerId || slot < 0 || slot >= OutputLocks.COUNT
                || !(menu.getTileEntity() instanceof OutputLockHost host)
                || !menu.stillValid(player) || !menu.canPlayerAccess(player)) {
            return;
        }
        var outputs = host.getOutputSlots();
        if (slot >= outputs.size()) {
            return;
        }
        Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
        ItemStack stored = outputs.get(slot).getStack();
        if (item != null && (item == Items.AIR || stored.isEmpty() || stored.is(item))) {
            host.setOutputLocks(host.getOutputLocks().with(slot, item));
        }
    }
}
