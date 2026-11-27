
package de.larper.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class LarperClient implements ClientModInitializer {

    private static KeyMapping openMenu;

    public static boolean showFPS = true;
    public static boolean showCoordinates = true;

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
                if (client.screen instanceof LarperScreen) {
                    client.setScreen(null);
                } else if (client.screen == null) {
                    client.setScreen(new LarperScreen());
                }
            }
        });

        HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath("larper_client", "hud"),
            (graphics, deltaTracker) -> {
                Minecraft mc = Minecraft.getInstance();

                if (mc.player == null) return;

                if (showFPS) {
                    graphics.drawString(
                        mc.font,
                        "FPS: " + mc.getFps(),
                        8, 8, 0xFF55B5FF
                    );
                }

                if (showCoordinates) {
                    String xyz = String.format(
                        "XYZ: %.1f, %.1f, %.1f",
                        mc.player.getX(),
                        mc.player.getY(),
                        mc.player.getZ()
                    );

                    graphics.drawString(
                        mc.font,
                        xyz,
                        8, 20, 0xFF55B5FF
                    );
                }
            }
        );
    }

    private static class Module {
        String name;
        String category;
        boolean enabled;
        boolean implemented;

        Module(String name, String category,
               boolean enabled, boolean implemented) {
            this.name = name;
            this.category = category;
            this.enabled = enabled;
            this.implemented = implemented;
        }
    }

    private static class LarperScreen extends Screen {

        private final List<Module> modules = new ArrayList<>();
        private String category = "HUD";
        private Module selected = null;

        private final String[] categories = {
            "Home", "Base Finder", "Player",
            "Visuals", "Combat", "HUD", "Settings"
        };

        LarperScreen() {
            super(Component.literal("LARPER CLIENT"));

            modules.add(new Module(
                "FPS HUD", "HUD", true, true
            ));
            modules.add(new Module(
                "Coordinates HUD", "HUD", true, true
            ));

            modules.add(new Module(
                "Storage Finder", "Base Finder", false, false
            ));
            modules.add(new Module(
                "Block Analyzer", "Base Finder", false, false
            ));
            modules.add(new Module(
                "Chunk Analyzer", "Base Finder", false, false
            ));
            modules.add(new Module(
                "Chest Counter", "Base Finder", false, false
            ));

            modules.add(new Module(
                "Player Tracers", "Player", false, false
            ));
            modules.add(new Module(
                "Nametags", "Player", false, false
            ));

            modules.add(new Module(
                "Fullbright", "Visuals", false, false
            ));
            modules.add(new Module(
                "Chunk Borders", "Visuals", false, false
            ));
            modules.add(new Module(
                "Waypoints", "Visuals", false, false
            ));

            modules.add(new Module(
                "Combat HUD", "Combat", false, false
            ));
            modules.add(new Module(
                "Mace Cooldown Display", "Combat", false, false
            ));
        }

        @Override
        public void render(
            GuiGraphics g,
            int mouseX,
            int mouseY,
            float delta
        ) {
            g.fill(0, 0, width, height, 0xCC050914);

            int left = Math.max(12, (width - 820) / 2);
            int top = Math.max(12, (height - 510) / 2);

            // Main window
            g.fill(left, top, left + 820, top + 510, 0xFF101A2B);
            g.renderOutline(left, top, 820, 510, 0xFF168DFF);

            // Header
            g.fill(left, top, left + 820, top + 65, 0xFF080F1D);
            g.drawCenteredString(
                font, "LARPER CLIENT",
                left + 410, top + 18, 0xFF35A9FF
            );
            g.drawString(
                font, "FABRIC 1.21.11",
                left + 690, top + 27, 0xFF8299B8
            );

            // Sidebar
            g.fill(left + 8, top + 75, left + 175, top + 500,
                0xFF0B1423);

            for (int i = 0; i < categories.length; i++) {
                int y = top + 90 + i * 48;
                boolean active = category.equals(categories[i]);

                if (active) {
                    g.fill(left + 15, y - 5, left + 166, y + 30,
                        0xFF124A83);
                    g.renderOutline(
                        left + 15, y - 5, 151, 35, 0xFF168DFF
                    );
                }

                g.drawString(
                    font, categories[i],
                    left + 28, y + 5,
                    active ? 0xFFFFFFFF : 0xFF9BB2D1
                );
            }

            // Module area
            g.drawString(
                font, category.toUpperCase(),
                left + 195, top + 85, 0xFF55B5FF
            );

            int index = 0;

            for (Module module : modules) {
                if (!module.category.equals(category)) continue;

                int col = index % 2;
                int row = index / 2;

                int x = left + 195 + col * 205;
                int y = top + 115 + row * 65;

                g.fill(x, y, x + 192, y + 54, 0xFF18263B);
                g.renderOutline(
                    x, y, 192, 54,
                    selected == module
                        ? 0xFF35A9FF : 0xFF294766
                );

                g.drawString(
                    font, module.name,
                    x + 10, y + 10, 0xFFFFFFFF
                );

                String status = module.implemented
                    ? (module.enabled ? "ON" : "OFF")
                    : "SOON";

                int color = module.implemented
                    ? (module.enabled ? 0xFF35B8FF : 0xFF8293A9)
                    : 0xFFFFB45C;

                g.drawString(
                    font, status,
                    x + 145, y + 10, color
                );

                g.drawString(
                    font,
                    module.implemented
                        ? "Right-click: Settings"
                        : "Not implemented yet",
                    x + 10, y + 32, 0xFF8293A9
                );

                index++;
            }

            // Settings panel
            int sx = left + 615;
            int sy = top + 115;

            g.fill(sx, sy, sx + 190, top + 475, 0xFF0A1424);
            g.renderOutline(
                sx, sy, 190, 360, 0xFF168DFF
            );

            g.drawString(
                font, "MODULE SETTINGS",
                sx + 12, sy + 15, 0xFF55B5FF
            );

            if (selected == null) {
                g.drawString(
                    font, "Right-click a module",
                    sx + 12, sy + 55, 0xFFFFFFFF
                );
                g.drawString(
                    font, "to open its settings.",
                    sx + 12, sy + 72, 0xFF9BB2D1
                );
            } else {
                g.drawString(
                    font, selected.name,
                    sx + 12, sy + 55, 0xFFFFFFFF
                );

                g.drawString(
                    font,
                    selected.implemented
                        ? "This module is available."
                        : "This module is not ready yet.",
                    sx + 12, sy + 82, 0xFF9BB2D1
                );
            }

            g.drawString(
                font, "RIGHT SHIFT  -  CLOSE",
                left + 20, top + 480, 0xFF55B5FF
            );

            super.render(g, mouseX, mouseY, delta);
        }

        @Override
        public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
        ) {
            double mx = event.x();
            double my = event.y();

            int left = Math.max(12, (width - 820) / 2);
            int top = Math.max(12, (height - 510) / 2);

            // Category selection
            for (int i = 0; i < categories.length; i++) {
                int y = top + 90 + i * 48;

                if (mx >= left + 15 && mx <= left + 166
                    && my >= y - 5 && my <= y + 30) {
                    category = categories[i];
                    selected = null;
                    return true;
                }
            }

            // Module clicks
            int index = 0;

            for (Module module : modules) {
                if (!module.category.equals(category)) continue;

                int col = index % 2;
                int row = index / 2;

                int x = left + 195 + col * 205;
                int y = top + 115 + row * 65;

                if (mx >= x && mx <= x + 192
                    && my >= y && my <= y + 54) {

                    if (event.button() == 1) {
                        selected = module;
                    } else if (event.button() == 0
                        && module.implemented) {

                        module.enabled = !module.enabled;

                        if (module.name.equals("FPS HUD")) {
                            showFPS = module.enabled;
                        }

                        if (module.name.equals("Coordinates HUD")) {
                            showCoordinates = module.enabled;
                        }
                    }

                    return true;
                }

                index++;
            }

            return super.mouseClicked(event, doubleClick);
        }
    }
}

