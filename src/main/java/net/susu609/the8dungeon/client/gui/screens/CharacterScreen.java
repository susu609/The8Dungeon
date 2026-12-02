package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.susu609.the8dungeon.character.CharacterClass;
import net.susu609.the8dungeon.character.CharacterCreation;
import net.susu609.the8dungeon.client.gui.ScreenUtil;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class CharacterScreen extends Screen {
    private final Screen parent;
    private final Consumer<CharacterClass> onStart;
    private final CharacterCreation creation =
            new CharacterCreation();
    private Button startButton;

    public CharacterScreen(Screen parent, Consumer<CharacterClass> onStart) {
        super(Component.translatable("screen.susu609.character"));
        this.parent = parent;
        this.onStart = onStart;
    }

    @Override
    protected void init() {
        int y = this.height / 4;
        for (CharacterClass c : CharacterClass.values()) {       // mỗi nghề 1 nút
            addRenderableWidget(Button.builder(Component.translatable("class.susu609." + c.id), b -> creation.setSelectedClass(c)).bounds(20, y, 100, 20).build());
            y += 24;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(this.width / 2 - 104, this.height - 30, 100, 20).build());
        startButton = addRenderableWidget(
                Button.builder(
                        Component.translatable("screen.susu609.start"),
                        b -> {
                            if (creation.isValid()
                                    && creation.getSelectedItems().isEmpty()
                                    && creation.getSelectedTraits().isEmpty()) {
                                onStart.accept(creation.getSelectedClass());
                            }
                        }
                ).bounds(
                        width / 2 + 4,
                        height - 30,
                        100,
                        20
                ).build()
        );
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, 15, 0xFFFFFF);
        int remaining = creation.getRemainingPoints();
        int total = creation.getTotalPoints();

        int color = remaining >= 0
                ? 0xFFAA00
                : 0xFF5555;

        g.drawCenteredString(
                font,
                Component.literal(
                        "Creation Points: " + remaining + " / " + total
                ),
                width / 2,
                30,
                color
        );
        g.drawString(font, Component.translatable("class.susu609." + creation.getSelectedClass().id + ".desc"), 140, height / 4, 0xCCCCCC);
        startButton.active = creation.isValid()
                && creation.getSelectedItems().isEmpty()
                && creation.getSelectedTraits().isEmpty();
        super.render(g, mouseX, mouseY, partialTick);           // vẽ nút sau cùng
    }

    @Override
    public void onClose() {
        ScreenUtil.open(parent);
    }
}