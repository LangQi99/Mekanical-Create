package io.github.langqi99.mekanicalcreate.client;

import io.github.langqi99.mekanicalcreate.content.MekanicalFactoryGuiLayout;
import io.github.langqi99.mekanicalcreate.content.OutputLockHost;
import io.github.langqi99.mekanicalcreate.content.OutputLockPayload;
import java.util.function.Consumer;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.jei.interfaces.IJEIGhostTarget;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.util.MekanismUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

/** The widget's bounds are the real output slot, so JEI drops land on the slot itself. */
final class OutputLockWidget extends GuiElement implements IJEIGhostTarget {
    private static final int BUTTON_WIDTH = MekanicalFactoryGuiLayout.OUTPUT_LOCK_WIDTH;
    private static final int SLOT_SIZE = MekanicalFactoryGuiLayout.SLOT_SIZE;
    private static final ResourceLocation OPEN_LOCK =
            MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "public.png");
    private static final ResourceLocation CLOSED_LOCK =
            MekanismUtils.getResource(MekanismUtils.ResourceType.GUI, "private.png");
    private final MekanismTileContainer<?> menu;
    private final OutputLockHost host;
    private final InventoryContainerSlot output;
    private final int index;
    private boolean marking;

    static void add(IGuiWrapper gui, MekanismTileContainer<?> menu, OutputLockHost host,
                    Consumer<OutputLockWidget> addWidget) {
        var outputs = host.getOutputSlots();
        for (var slot : menu.slots) {
            if (slot instanceof InventoryContainerSlot inventorySlot) {
                int index = outputs.indexOf(inventorySlot.getInventorySlot());
                if (index >= 0) {
                    addWidget.accept(new OutputLockWidget(gui, menu, host, inventorySlot, index));
                }
            }
        }
    }

    private OutputLockWidget(IGuiWrapper gui, MekanismTileContainer<?> menu, OutputLockHost host,
                             InventoryContainerSlot output, int index) {
        super(gui, output.x, output.y, 16, 16);
        this.menu = menu;
        this.host = host;
        this.output = output;
        this.index = index;
    }

    private Item filter() {
        return host.getOutputLocks().get(index);
    }

    private void mark(Item item) {
        if (item == Items.AIR || !output.hasItem() || output.getItem().is(item)) {
            marking = false;
            OutputLockPayload.send(new OutputLockPayload(
                    menu.containerId, index, BuiltInRegistries.ITEM.getKey(item)));
        }
    }

    private boolean overLock(double x, double y) {
        int left = getX() + SLOT_SIZE - 1;
        int top = getY() - 1;
        return x >= left && x < left + BUTTON_WIDTH && y >= top && y < top + SLOT_SIZE;
    }

    @Override
    public boolean isMouseOver(double x, double y) {
        // Do not obstruct normal extraction, shift-clicks or tooltips on real stacks.
        return visible && (overLock(x, y) || marking && !menu.getCarried().isEmpty() && super.isMouseOver(x, y));
    }

    @Override
    public GuiElement mouseClickedNested(double x, double y, int button) {
        if (button != 0 || !isMouseOverCheckWindows(x, y)) {
            return null;
        }
        playClickSound(() -> net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value());
        if (!overLock(x, y)) {
            mark(menu.getCarried().getItem());
        } else if (filter() != Items.AIR) {
            mark(Items.AIR);
        } else if (output.hasItem()) {
            mark(output.getItem().getItem());
        } else {
            marking = !marking;
        }
        return this;
    }

    @Override
    public int borderSize() {
        return 0;
    }

    @Override
    public IGhostItemConsumer getGhostHandler() {
        return ingredient -> {
            if (ingredient instanceof ItemStack stack && !stack.isEmpty()) {
                mark(stack.getItem());
            }
        };
    }

    @Override
    public void drawBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = getRelativeX();
        int y = getRelativeY();
        Item item = filter();
        boolean locked = item != Items.AIR;
        boolean hover = overLock(mouseX, mouseY) && checkWindows(mouseX, mouseY);
        if (locked && !output.hasItem()) {
            graphics.renderFakeItem(new ItemStack(item), x, y);
            graphics.fill(x, y, x + 16, y + 16, 200, 0x66949494);
        }
        // Raised while open. A pressed button with an open shackle awaits a mark.
        boolean pressed = locked || marking;
        int left = x + SLOT_SIZE - 1;
        int top = y - 1;
        int right = left + BUTTON_WIDTH;
        int bottom = top + SLOT_SIZE;
        int face = pressed ? (hover ? 0xFFA8A8A8 : 0xFF929292) : (hover ? 0xFFEAEAEA : 0xFFCECECE);
        int light = 0xFFFFFFFF;
        int shadow = 0xFF606060;
        graphics.fill(left, top, right, bottom, pressed ? light : shadow);
        graphics.fill(left, top, right - 1, bottom - 1, pressed ? shadow : light);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, face);
        // Crop only the transparent sides of Mekanism's square security-tab icons.
        graphics.blit(locked ? CLOSED_LOCK : OPEN_LOCK, left, top, (SLOT_SIZE - BUTTON_WIDTH) / 2, 0,
                BUTTON_WIDTH, SLOT_SIZE, SLOT_SIZE, SLOT_SIZE);
    }

    @Override
    public void renderToolTip(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        Item item = filter();
        Component text = item != Items.AIR
                ? Component.translatable("gui.mekanicalcreate.output_lock.clear", item.getDescription())
                : Component.translatable("gui.mekanicalcreate.output_lock."
                        + (output.hasItem() ? "current" : marking ? "mark" : "open"));
        graphics.renderTooltip(net.minecraft.client.Minecraft.getInstance().font, text, mouseX, mouseY);
    }
}
