package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.EventChoiceView;
import net.susu609.the8dungeon.network.ServerboundEventChoicePacket;
import net.susu609.the8dungeon.world.level.block.entity.event.EventResolution;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class EventScreen extends Screen {

    private final int entityId;
    private final List<EventChoiceView> choices;
    private boolean waiting;
    private EventResolution result;

    public EventScreen(
            int entityId,
            String title,
            List<EventChoiceView> choices) {

        super(Component.literal(title));

        this.entityId = entityId;
        this.choices = List.copyOf(choices);
    }

    public int entityId() {
        return this.entityId;
    }
    private void select(String choiceId) {

        if (waiting || result != null) {
            return;
        }

        waiting = true;

        rebuildWidgets();

        Susu609Mod.PACKET_HANDLER.sendToServer(
                new ServerboundEventChoicePacket(
                        entityId,
                        choiceId
                )
        );
    }

    public void showResult(
            EventResolution result) {

        if (!waiting) return;

        this.waiting = false;
        this.result = result;

        rebuildWidgets();
    }
    @Override
    public void render(
            @NotNull GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick) {

        renderBackground(graphics);

        graphics.drawCenteredString(
                font,
                title,
                width / 2,
                height / 2 - 65,
                0xFFFFFF
        );
        if (waiting) {

            graphics.drawCenteredString(
                    font,
                    "Waiting for server...",
                    width / 2,
                    height / 2,
                    0xFFFFFF
            );
        }

        if (result != null) {

            graphics.drawCenteredString(
                    font,
                    result.name(),
                    width / 2,
                    height / 2,
                    result ==
                            EventResolution.SUCCESS
                            ? 0x55FF55
                            : 0xFF5555
            );
        }
        super.render(
                graphics,
                mouseX,
                mouseY,
                partialTick
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        if (result != null) {

            addRenderableWidget(
                    Button.builder(
                                    Component.literal(
                                            "Continue"),
                                    button -> onClose()
                            )
                            .bounds(
                                    width / 2 -
                                            90,
                                    height / 2 +
                                            30,
                                    180,
                                    20
                            )
                            .build()
            );

            return;
        }

        if (waiting) {
            return;
        }
        int buttonWidth = 180;
        int x = (width - buttonWidth) / 2;
        int y = height / 2 - 30;

        for (EventChoiceView choice : choices) {

            int percent = (int) Math.round(
                    choice.chance() * 100
            );

            Component label = Component.literal(
                    choice.id() + " - " +
                            percent + "%"
            );

            addRenderableWidget(
                    Button.builder(
                                    label,
                                    button -> select(
                                            choice.id())
                            )
                            .bounds(x, y,
                                    buttonWidth,
                                    20)
                            .build()
            );

            y += 24;
        }

        addRenderableWidget(
                Button.builder(
                                Component.literal(
                                        "Leave"),
                                button -> onClose()
                        )
                        .bounds(x, y + 8,
                                buttonWidth, 20)
                        .build()
        );
    }

}