package io.github.langqi99.mekanicalcreate.content;

import io.github.langqi99.mekanicalcreate.MekanicalCreate;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only a registry key crosses the network. A filter can never supply an item stack. */
public record OutputLockPayload(int containerId, int slot, ResourceLocation itemId) {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MekanicalCreate.MOD_ID, "output_lock"), () -> "1", "1"::equals, "1"::equals);

    public static void register() {
        CHANNEL.messageBuilder(OutputLockPayload.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.containerId);
                    buffer.writeVarInt(message.slot);
                    buffer.writeResourceLocation(message.itemId);
                })
                .decoder(buffer -> new OutputLockPayload(buffer.readVarInt(), buffer.readVarInt(), buffer.readResourceLocation()))
                .consumerMainThread((message, context) -> message.handle(context.get().getSender()))
                .add();
    }

    public static void send(OutputLockPayload message) {
        CHANNEL.sendToServer(message);
    }

    private void handle(ServerPlayer player) {
        if (player == null || player.isSpectator()
                || !(player.containerMenu instanceof MekanismTileContainer<?> menu)
                || containerId != menu.containerId || slot < 0 || slot >= OutputLocks.COUNT
                || !(menu.getTileEntity() instanceof OutputLockHost host)
                || !menu.stillValid(player) || !mekanism.api.security.ISecurityUtils.INSTANCE.canAccess(player, menu.getTileEntity())
                || !player.blockPosition().closerThan(menu.getTileEntity().getBlockPos(), 9)) {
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
