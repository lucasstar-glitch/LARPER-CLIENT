
package de.larper.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class LarperClient implements ClientModInitializer {

    private static KeyMapping openMenu;

    @Override
    public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(
            new KeyMapping(
                "key.larper.open",
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
            )
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new LarperScreen());
                }
            }
        });
    }

    static class Module {
        final String name;
        final String description;
        boolean enabled;

        Module(String name, String description) {
            this.name = name;
            this.description = description;
        }
    }

    static class Category {
        final String name;
        final List<Module> modules = new ArrayList<>();

        Category(String name) {
            this.name = name;
        }

        void add(String name, String description) {
            modules.add(new Module(name, description));
        }
    }

    static class LarperScreen extends Screen {

        private final List<Category> categories = new ArrayList<>();
        private int selectedCategory = 0;
        private Module selectedModule;

        private final int panelWidth = 490;
        private final int panelHeight = 310;

        LarperScreen() {
            super(Component.literal("LARPER CLIENT"));
            setupCategories();
        }

        private void setupCategories() {
            Category base = new Category("Base Finder");
            base.add("Storage Finder", "Finds storage in loaded areas");
            base.add("Chest Counter", "Counts nearby storage blocks");
            base.add("Amethyst Scanner", "Finds amethyst structures");
            base.add("Chunk Analyzer", "Analyzes scanned chunks");
            base.add("Sus Chunks", "Local block-pattern hints");

            Category visuals = new Category("Visuals");
            visuals.add("Chunk Borders", "Chunk boundary display");
            visuals.add("Waypoints", "Local waypoint manager");
            visuals.add("Block ESP", "Local block highlighting");

            Category player = new Category("Player");
            player.add("Player Tracers", "Visible players only");
            player.add("Nametags", "Visible player names");

            Category crystal = new Category("Crystal");
            crystal.add("Crystal HUD", "Crystal information display");
            crystal.add("Crystal Timer", "Manual placement interval");

            Category mace = new Category("Mace");
            mace.add("Mace Status", "Mace status display");
            mace.add("Fall Height", "Fall distance display");
            mace.add("Elytra Status", "Elytra status display");
            mace.add("Timing Helper", "Manual timing information");

            Category inventory = new Category("Inventory");
            inventory.add("Totem Counter", "Counts carried totems");
            inventory.add("Inventory Helper", "Inventory information");

            categories.add(base);
            categories.add(visuals);
            categories.add(player);
            categories.add(crystal);
            categories.add(mace);
            categories.add(inventory);
        }

        @Override
        public void render(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float delta
        ) {
            int x = (width - panelWidth) / 2;
            int y = (height - panelHeight) / 2;

            graphics.fill(0, 0, width, height, 0x55000000);

            // Main window
            graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xFF101018);
            graphics.fill(x, y, x + panelWidth, y + 34, 0xFF191526);
            graphics.fill(x, y + 33, x + panelWidth, y + 35, 0xFF8A55FF);

            // Title
            graphics.drawString(
                font,
                "LARPER CLIENT",
                x + 14,
                y + 12,
                0xFFFFFFFF
            );

            graphics.drawString(
                font,
                "1.21.11",
                x + panelWidth - 55,
                y + 12,
                0xFFAA91FF
            );

            // Sidebar
            graphics.fill(
                x + 8,
                y + 44,
                x + 122,
                y + panelHeight - 10,
                0xFF171720
            );

            for (int i = 0; i < categories.size(); i++) {
                int cy = y + 53 + i * 31;
                boolean selected = i == selectedCategory;

                if (selected) {
                    graphics.fill(
                        x + 13,
                        cy - 5,
                        x + 117,
                        cy + 19,
                        0xFF493078
                    );
                    graphics.fill(
                        x + 13,
                        cy - 5,
                        x + 16,
                        cy + 19,
                        0xFFAA77FF
                    );
                }

                graphics.drawString(
                    font,
                    categories.get(i).name,
                    x + 23,
                    cy + 2,
                    selected ? 0xFFFFFFFF : 0xFFAAAAB8
                );
            }

            // Module area
            Category category = categories.get(selectedCategory);

            graphics.drawString(
                font,
                category.name.toUpperCase(),
                x + 140,
                y + 48,
                0xFFB99AFF
            );

            int moduleY = y + 70;

            for (int i = 0; i < category.modules.size(); i++) {
                Module module = category.modules.get(i);
                int mx = x + 137 + (i % 2) * 163;
                int my = moduleY + (i / 2) * 55;

                boolean hovered =
                    mouseX >= mx && mouseX <= mx + 153 &&
                    mouseY >= my && mouseY <= my + 45;

                int background = module.enabled
                    ? 0xFF392653
                    : hovered ? 0xFF292936 : 0xFF20202B;

                graphics.fill(mx, my, mx + 153, my + 45, background);

                graphics.drawString(
                    font,
                    module.name,
                    mx + 9,
                    my + 9,
                    0xFFFFFFFF
                );

                graphics.drawString(
                    font,
                    module.enabled ? "ON" : "OFF",
                    mx + 9,
                    my + 27,
                    module.enabled ? 0xFFB68CFF : 0xFF777785
                );

                graphics.fill(
                    mx + 126,
                    my + 17,
                    mx + 143,
                    my + 27,
                    module.enabled ? 0xFFB477FF : 0xFF555560
                );
            }

            // Footer
            graphics.drawString(
                font,
                "RIGHT SHIFT  |  CLOSE MENU",
                x + 140,
                y + panelHeight - 19,
                0xFF777785
            );
        }

        @Override
        public boolean mouseClicked(
            net.minecraft.client.input.MouseButtonEvent event,
            boolean doubleClick
        ) {
            int x = (width - panelWidth) / 2;
            int y = (height - panelHeight) / 2;

            double mouseX = event.x();
            double mouseY = event.y();

            // Category selection
            for (int i = 0; i < categories.size(); i++) {
                int cy = y + 48 + i * 31;

                if (mouseX >= x + 8 && mouseX <= x + 122
                    && mouseY >= cy && mouseY <= cy + 25) {
                    selectedCategory = i;
                    return true;
                }
            }

            // Module toggles
            Category category = categories.get(selectedCategory);

            for (int i = 0; i < category.modules.size(); i++) {
                int mx = x + 137 + (i % 2) * 163;
                int my = y + 70 + (i / 2) * 55;

                if (mouseX >= mx && mouseX <= mx + 153
                    && mouseY >= my && mouseY <= my + 45) {
                    Module module = category.modules.get(i);
                    module.enabled = !module.enabled;
                    selectedModule = module;
                    return true;
                }
            }

            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
