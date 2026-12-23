package io.github.langqi99.mekanicalcreate.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.langqi99.mekanicalcreate.client.SimulationChamberScreen;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fit up to four digits inside an Extras slot. Forge 1.20.1 renders slot contents in a private method. */
@Mixin(AbstractContainerScreen.class)
abstract class FactoryCountMixin {
    @WrapOperation(method = "renderSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
    private void mekanicalcreate$drawCount(GuiGraphics graphics, Font font, ItemStack stack, int x, int y,
            String text, Operation<Void> original, GuiGraphics screenGraphics, Slot slot) {
        if (!((Object) this instanceof SimulationChamberScreen) || text != null || stack.getCount() < 100
                || !(slot instanceof InventoryContainerSlot inventory)
                || inventory.getInventorySlot().getLimit(stack) <= stack.getMaxStackSize()) {
            original.call(graphics, font, stack, x, y, text);
            return;
        }
        original.call(graphics, font, stack, x, y, "");
        String count = Integer.toString(stack.getCount());
        int width = font.width(count);
        float scale = Math.min(1F, 15F / width);
        graphics.pose().pushPose();
        graphics.pose().translate(x + 16, y + 16, 200);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, count, -width, -font.lineHeight, 0xFFFFFF, true);
        graphics.pose().popPose();
    }
}
