package net.susu609.the8dungeon.replay;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.susu609.the8dungeon.client.gui.widget.character.CharacterTheme;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/**
 * Asks for the new name of a recording.
 */
final class ReplayRenameScreen extends Screen {
    private static final int WIDTH = 220;
    private static final int HEIGHT = 78;
    private static final int PAD = 8;
    private static final int MAX_LENGTH = 64;

    private final Screen parent;
    private final Consumer<String> onRename;
    private final String oldName;
    private EditBox box;
    private Button done;

    ReplayRenameScreen(Screen parent,
                       String oldName,
                       Consumer<String> onRename) {
        super(Component.translatable(
                "screen.susu609.replay.rename" +
                        ".title"));
        this.parent = parent;
        this.oldName = oldName;
        this.onRename = onRename;
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2 + PAD;
        int y = (height - HEIGHT) / 2;
        int half = (WIDTH - PAD * 2 - 4) / 2;
        String text = box == null ? oldName :
                box.getValue();   // keep
        // what was typed on a resize
        box = addRenderableWidget(
                new EditBox(font, x + 1, y + 22,
                        WIDTH - PAD * 2 - 2, 18,
                        title));
        box.setMaxLength(MAX_LENGTH);
        done = addRenderableWidget(
                Button.builder(
                                CommonComponents.GUI_DONE,
                                b -> accept())
                        .bounds(x, y + HEIGHT -
                                        PAD - 20, half,
                                20).build());
        addRenderableWidget(Button.builder(
                        CommonComponents.GUI_CANCEL,
                        b -> onClose())
                .bounds(x + half + 4,
                        y + HEIGHT - PAD - 20,
                        half, 20).build());
        box.setResponder(name -> done.active =
                !name.isBlank() && !name.trim()
                        .equals(oldName));
        box.setValue(text);
        setInitialFocus(box);
    }

    private void accept() {
        onRename.accept(box.getValue().trim());
        onClose();
    }

    @Override
    public boolean keyPressed(int key,
                              int scanCode,
                              int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER &&
                done.active &&
                getFocused() == box) {
            accept();
            return true;
        }
        return super.keyPressed(key, scanCode,
                modifiers);
    }

    @Override
    public void tick() {
        box.tick();
    }

    @Override
    public void render(@NotNull GuiGraphics g,
                       int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        CharacterTheme.panel(g, x, y, WIDTH,
                HEIGHT);
        g.drawString(font, title, x + PAD,
                y + 9, CharacterTheme.TEXT,
                false);
        super.render(g, mouseX, mouseY,
                partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
