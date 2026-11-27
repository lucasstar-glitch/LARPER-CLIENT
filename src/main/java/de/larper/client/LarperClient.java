
package de.larper.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class LarperClient implements ClientModInitializer {

    private static KeyMapping openMenu;

    @Override
    public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(
            new KeyMapping(
                "key.larper.open_menu",
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.larper"
            )
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new LarperScreen());
                } else if (client.screen instanceof LarperScreen) {
                    client.setScreen(null);
                }
            }
        });
    }

    private static class LarperScreen extends Screen {

        protected LarperScreen() {
            super(Component.literal("LARPER CLIENT"));
        }

        @Override
        protected void init() {
            addRenderableWidget(
                net.minecraft.client.gui.components.Button.builder(
                    Component.literal("Schließen"),
                    button -> onClose()
                ).bounds(width / 2 - 60, height / 2 + 25, 120, 25).build()
            );
        }

        @Override
        public void render(
            net.minecraft.client.gui.GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float delta
        ) {
            renderBackground(graphics, mouseX, mouseY, delta);

            graphics.drawCenteredString(
                font,
                "LARPER CLIENT",
                width / 2,
                height / 2 - 35,
                0x3399FF
            );

            graphics.drawCenteredString(
                font,
                "Version 1.0",
                width / 2,
                height / 2 - 15,
                0xFFFFFF
            );

            super.render(graphics, mouseX, mouseY, delta);
        }
    }
}
