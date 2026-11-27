
package de.larper.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class LarperClient implements ClientModInitializer {

    private static KeyMapping openMenu;

    public static boolean coordinates = true;
    public static boolean fps = true;
    public static boolean chunkBorders = false;
    public static boolean waypoints = true;

    @Override
    public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(
            new KeyMapping(
                "key.larper.open_menu",
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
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

        private void addToggle(String name, int y, int id) {
            boolean enabled = switch (id) {
                case 0 -> coordinates;
                case 1 -> fps;
                case 2 -> chunkBorders;
                default -> waypoints;
            };

            String status = enabled ? "ON" : "OFF";

            addRenderableWidget(Button.builder(
                Component.literal(name + "  [" + status + "]"),
                button -> {
                    switch (id) {
                        case 0 -> coordinates = !coordinates;
                        case 1 -> fps = !fps;
                        case 2 -> chunkBorders = !chunkBorders;
                        case 3 -> waypoints = !waypoints;
                    }
                    minecraft.setScreen(new LarperScreen());
                }
            ).bounds(width / 2 - 100, y, 200, 24).build());
        }

        @Override
        protected void init() {
            addToggle("Coordinates HUD", height / 2 - 65, 0);
            addToggle("FPS HUD", height / 2 - 35, 1);
            addToggle("Chunk Borders", height / 2 - 5, 2);
            addToggle("Waypoints", height / 2 + 25, 3);

            addRenderableWidget(Button.builder(
                Component.literal("Schliessen"),
                button -> onClose()
            ).bounds(width / 2 - 100, height / 2 + 65, 200, 24).build());
        }

        @Override
        public void render(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float delta
        ) {
            renderBackground(graphics, mouseX, mouseY, delta);

            graphics.fill(
                width / 2 - 120,
                height / 2 - 105,
                width / 2 + 120,
                height / 2 + 105,
                0xEE101522
            );

            graphics.drawCenteredString(
                font,
                "LARPER CLIENT",
                width / 2,
                height / 2 - 95,
                0x3399FF
            );

            super.render(graphics, mouseX, mouseY, delta);
        }
    }
}
