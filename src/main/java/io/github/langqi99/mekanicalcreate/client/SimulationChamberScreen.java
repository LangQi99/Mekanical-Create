package io.github.langqi99.mekanicalcreate.client;

import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryGuiLayout;
import io.github.langqi99.mekanicalcreate.content.SimulationChamberBlockEntity;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.tile.component.config.DataType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class SimulationChamberScreen extends AbstractSimulationChamberScreen<SimulationChamberBlockEntity> {
    public SimulationChamberScreen(MekanismTileContainer<SimulationChamberBlockEntity> menu,
                                   Inventory inventory, Component title) {
        super(menu, inventory, title);
    }
}

abstract class AbstractSimulationChamberScreen<TILE extends SimulationChamberBlockEntity>
        extends GuiConfigurableTile<TILE, MekanismTileContainer<TILE>> {
    protected AbstractSimulationChamberScreen(MekanismTileContainer<TILE> menu,
                                              Inventory inventory, Component title) {
        super(menu, inventory, title);
        if (menu.getTileEntity().supportsFluids()) {
            imageWidth += 92;
            inventoryLabelX += 46;
        }
        imageHeight += 36;
        inventoryLabelY += 36;
        imageWidth += MekanicalFactoryGuiLayout.OUTPUT_LOCK_WIDTH;
        inventoryLabelX += MekanicalFactoryGuiLayout.OUTPUT_LOCK_WIDTH / 2;
        dynamicSlots = true;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        OutputLockWidget.add(this, menu, tile, this::addRenderableWidget);
        addRenderableWidget(new GuiVerticalPowerBar(this, tile.getEnergyContainer(), 11, 24))
                .warning(WarningType.NOT_ENOUGH_ENERGY, tile::isEnergyStarved);
        int progressX;
        if (tile.supportsFluids()) {
            for (int tank = 0; tank < 2; tank++) {
                int index = tank;
                addRenderableWidget(new GuiFluidGauge(
                        () -> tile.getInputFluidTanks().get(index),
                        () -> tile.getFluidTanks(null),
                        GaugeType.SMALL.with(DataType.INPUT), this, 128 + tank * 20, 24));
                addRenderableWidget(new GuiFluidGauge(
                        () -> tile.getOutputFluidTanks().get(index),
                        () -> tile.getFluidTanks(null),
                        GaugeType.SMALL.with(DataType.OUTPUT), this, 202 + tank * 20, 24));
            }
            progressX = 170;
        } else {
            progressX = 123;
        }
        addRenderableWidget(new GuiProgress(tile::getScaledProgress,
                ProgressType.SMALL_RIGHT, this, progressX, 55) {
            @Override
            public void renderToolTip(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
                int capacity = tile.getParallelProcessCount();
                if (capacity > 1) {
                    graphics.renderTooltip(font(), Component.translatable(
                            "gui.mekanicalcreate.parallel_lanes.tooltip",
                            tile.getActiveLaneCount(), tile.getRunningLaneCount(), capacity),
                            mouseX, mouseY);
                }
            }
        });
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getActive));
    }

    @Override
    protected void renderSlotContents(@NotNull GuiGraphics graphics, @NotNull ItemStack stack,
                                      @NotNull Slot slot, @Nullable String countText) {
        if (countText != null || stack.getCount() < 100 || !(slot instanceof InventoryContainerSlot inventory)
                || inventory.getInventorySlot().getLimit(stack) <= stack.getMaxStackSize()) {
            super.renderSlotContents(graphics, stack, slot, countText);
            return;
        }
        // Keep the full count inside the 16 px icon, including four-digit Extras stacks.
        super.renderSlotContents(graphics, stack, slot, "");
        String count = Integer.toString(stack.getCount());
        int width = font().width(count);
        float scale = Math.min(1F, 15F / width);
        graphics.pose().pushPose();
        graphics.pose().translate(slot.x + 16, slot.y + 16, 200);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font(), count, -width, -font().lineHeight, 0xFFFFFF, true);
        graphics.pose().popPose();
    }

    @Override
    protected void drawForegroundText(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        renderTitleText(graphics);
        renderInventoryText(graphics);
        super.drawForegroundText(graphics, mouseX, mouseY);
    }
}
