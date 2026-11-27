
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
import net.minecraft.world.item.Items;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class LarperClient implements ClientModInitializer {

    private static KeyMapping openMenu;

    private static final int BLUE = 0xFF2196FF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8296B3;
    private static final int PANEL = 0xFF101725;
    private static final int CARD = 0xFF19263A;

    private static final List<Module> MODULES = new ArrayList<>();

    private static void add(
        String name,
        String category,
        String description,
        boolean implemented,
        boolean enabled
    ) {
        MODULES.add(new Module(
            name, category, description, implemented, enabled
        ));
    }

    private static Module find(String name) {
        for (Module m : MODULES) {
            if (m.name.equals(name)) return m;
        }
        return null;
    }

    private static boolean enabled(String name) {
        Module m = find(name);
        return m != null && m.enabled && m.implemented;
    }

    @Override
    public void onInitializeClient() {

        // BASE FINDER
        add("Storage Finder", "Base Finder",
            "Finds storage in locally accessible areas.", false, false);

        add("Chest Counter", "Base Finder",
            "Counts locally accessible chests.", false, false);

        add("Amethyst Scanner", "Base Finder",
            "Local amethyst discovery.", false, false);

        add("Chunk Analyzer", "Base Finder",
            "Analyzes locally accessible chunks.", false, false);

        // VISUALS
        add("Block ESP", "Visuals",
            "Highlights selected blocks in accessible areas.", false, false);

        add("Chunk Borders", "Visuals",
            "Displays chunk boundaries.", false, false);

        add("Waypoints", "Visuals",
            "Custom waypoint system.", false, false);

        // PLAYER
        add("Player Tracers", "Player",
            "Markers for visible players.", false, false);

        add("Nametags", "Player",
            "Enhanced nametags for visible players.", false, false);

        // CRYSTAL
        add("Crystal HUD / Counter", "Crystal",
            "Displays end crystal inventory count.", true, true);

        add("Crystal Cooldown", "Crystal",
            "Crystal cooldown information. Vanilla has no standard crystal cooldown.", false, false);

        add("Crystal Range Display", "Crystal",
            "Manual range information.", false, false);

        add("Crystal Placement Helper", "Crystal",
            "Manual placement assistance.", false, false);

        add("Crystal Training Mode", "Crystal",
            "Manual timing and training assistance.", false, false);

        // MACE
        add("Mace Status", "Mace",
            "Detects whether a mace is held.", true, true);

        add("Mace Cooldown", "Mace",
            "Displays attack recovery.", true, true);

        add("Fallhöhe-Anzeige", "Mace",
            "Displays current fall distance.", true, true);

        add("Treffer-Timing-Hilfe", "Mace",
            "Displays attack recovery for manual training.", true, true);

        add("Elytra-Status", "Mace",
            "Displays Elytra flight status.", true, true);

        add("Mace Training Mode", "Mace",
            "Manual mace training status.", false, false);

        // INVENTORY
        add("Totem-Anzeige", "Inventory",
            "Counts totems in your inventory.", true, true);

        add("Inventarhilfe", "Inventory",
            "Warns when no totem is available.", true, true);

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

                int y = 8;

                if (enabled("Crystal HUD / Counter")) {
                    int count = mc.player.getInventory()
                        .countItem(Items.END_CRYSTAL);

                    graphics.drawString(
                        mc.font,
                        "CRYSTALS  " + count,
                        8, y, 0xFFB78CFF
                    );
                    y += 12;
                }

                if (enabled("Mace Status")) {
                    boolean holding =
                        mc.player.getMainHandItem().is(Items.MACE)
                        || mc.player.getOffhandItem().is(Items.MACE);

                    graphics.drawString(
                        mc.font,
                        holding ? "MACE EQUIPPED" : "MACE NOT EQUIPPED",
                        8, y, holding ? BLUE : MUTED
                    );
                    y += 12;
                }

                if (enabled("Mace Cooldown")
                    || enabled("Treffer-Timing-Hilfe")) {

                    int cooldown = Math.round(
                        mc.player.getAttackStrengthScale(0.0F) * 100
                    );

                    graphics.drawString(
                        mc.font,
                        "ATTACK RECOVERY  " + cooldown + "%",
                        8, y, BLUE
                    );
                    y += 12;
                }

                if (enabled("Fallhöhe-Anzeige")) {
                    graphics.drawString(
                        mc.font,
                        String.format(
                            "FALL DISTANCE  %.1f",
                            mc.player.fallDistance
                        ),
                        8, y, WHITE
                    );
                    y += 12;
                }

                if (enabled("Elytra-Status")) {
                    graphics.drawString(
                        mc.font,
                        mc.player.isFallFlying()
                            ? "ELYTRA  FLYING"
                            : "ELYTRA  NOT FLYING",
                        8, y, BLUE
                    );
                    y += 12;
                }

                if (enabled("Totem-Anzeige")
                    || enabled("Inventarhilfe")) {

                    int totems = mc.player.getInventory()
                        .countItem(Items.TOTEM_OF_UNDYING);

                    graphics.drawString(
                        mc.font,
                        "TOTEMS  " + totems,
                        8, y,
                        totems > 0 ? 0xFF55DD99 : 0xFFFF7777
                    );
                }
            }
        );
    }

    private static class Module {

        String name;
        String category;
        String description;
        boolean implemented;
        boolean enabled;

        Module(
            String name,
            String category,
            String description,
            boolean implemented,
            boolean enabled
        ) {
            this.name = name;
            this.category = category;
            this.description = description;
            this.implemented = implemented;
            this.enabled = enabled;
        }
    }

    private static class LarperScreen extends Screen {

        private final String[] categories = {
            "Base Finder",
            "Visuals",
            "Player",
            "Crystal",
            "Mace",
            "Inventory"
        };

        private String category = "Crystal";
        private Module selected;

        private int left;
        private int top;
        private int panelWidth;
        private int panelHeight;
        private int sidebarWidth;
        private int settingsWidth;

        LarperScreen() {
            super(Component.literal("LARPER CLIENT"));
        }

        private void layout() {

            panelWidth = Math.max(300, Math.min(760, width - 16));
            panelHeight = Math.max(240, Math.min(500, height - 16));

            left = (width - panelWidth) / 2;
            top = (height - panelHeight) / 2;

            sidebarWidth = panelWidth < 540 ? 100 : 125;
            settingsWidth = panelWidth < 540 ? 0 : 160;
        }

        @Override
        public void render(
            GuiGraphics g,
            int mouseX,
            int mouseY,
            float delta
        ) {

            layout();

            g.fill(0, 0, width, height, 0xB9000000);

            // Main window
            g.fill(
                left, top,
                left + panelWidth,
                top + panelHeight,
                PANEL
            );

            g.renderOutline(
                left, top,
                panelWidth, panelHeight,
                BLUE
            );

            // Header
            g.fill(
                left, top,
                left + panelWidth,
                top + 44,
                0xFF080D17
            );

            g.fill(
                left, top,
                left + 3,
                top + panelHeight,
                BLUE
            );

            g.drawString(
                font,
                "LARPER",
                left + 15,
                top + 12,
                BLUE
            );

            g.drawString(
                font,
                "CLIENT",
                left + 67,
                top + 12,
                WHITE
            );

            g.drawString(
                font,
                "1.21.11",
                left + panelWidth - 65,
                top + 15,
                MUTED
            );

            // Sidebar
            int sideX = left + 8;
            int sideY = top + 52;

            g.fill(
                sideX, sideY,
                sideX + sidebarWidth,
                top + panelHeight - 10,
                0xFF0B1320
            );

            g.drawString(
                font,
                "CATEGORIES",
                sideX + 10,
                sideY + 8,
                MUTED
            );

            for (int i = 0; i < categories.length; i++) {

                int y = sideY + 27 + i * 36;
                boolean active = category.equals(categories[i]);

                if (active) {
                    g.fill(
                        sideX + 5, y - 4,
                        sideX + sidebarWidth - 5,
                        y + 22,
                        0xFF123C68
                    );

                    g.fill(
                        sideX + 5, y - 4,
                        sideX + 8,
                        y + 22,
                        BLUE
                    );
                }

                g.drawString(
                    font,
                    categories[i],
                    sideX + 14,
                    y + 4,
                    active ? WHITE : MUTED
                );
            }

            // Module area
            int contentX = left + sidebarWidth + 18;
            int contentY = top + 61;

            int contentRight =
                left + panelWidth - settingsWidth - 12;

            if (settingsWidth == 0) {
                contentRight = left + panelWidth - 12;
            }

            int availableWidth = contentRight - contentX;

            g.drawString(
                font,
                category.toUpperCase(),
                contentX,
                contentY,
                BLUE
            );

            g.drawString(
                font,
                "MODULES",
                contentX,
                contentY + 17,
                MUTED
            );

            int cardY = contentY + 38;
            int gap = 7;

            int columns = availableWidth > 350 ? 2 : 1;

            int cardWidth = Math.max(
                80,
                (availableWidth - (columns - 1) * gap) / columns
            );

            int index = 0;

            for (Module module : MODULES) {

                if (!module.category.equals(category)) continue;

                int col = index % columns;
                int row = index / columns;

                int x = contentX + col * (cardWidth + gap);
                int y = cardY + row * 49;

                g.fill(
                    x, y,
                    x + cardWidth,
                    y + 42,
                    CARD
                );

                g.renderOutline(
                    x, y,
                    cardWidth, 42,
                    selected == module ? BLUE : 0xFF293C55
                );

                g.drawString(
                    font,
                    module.name,
                    x + 7,
                    y + 7,
                    WHITE
                );

                String status = module.implemented
                    ? (module.enabled ? "ON" : "OFF")
                    : "NOT READY";

                int color = module.implemented
                    ? (module.enabled ? BLUE : MUTED)
                    : 0xFFFFB45C;

                g.drawString(
                    font,
                    status,
                    x + 7,
                    y + 25,
                    color
                );

                index++;
            }

            // Settings
            if (settingsWidth > 0) {

                int sx = left + panelWidth - settingsWidth - 8;
                int sy = top + 58;

                g.fill(
                    sx, sy,
                    sx + settingsWidth,
                    top + panelHeight - 12,
                    0xFF0A1220
                );

                g.renderOutline(
                    sx, sy,
                    settingsWidth,
                    panelHeight - 70,
                    0xFF293C55
                );

                g.drawString(
                    font,
                    "MODULE INFO",
                    sx + 10,
                    sy + 12,
                    BLUE
                );

                if (selected == null) {

                    g.drawString(
                        font,
                        "Select a module",
                        sx + 10,
                        sy + 45,
                        WHITE
                    );

                    g.drawString(
                        font,
                        "for details.",
                        sx + 10,
                        sy + 60,
                        MUTED
                    );

                } else {

                    g.drawString(
                        font,
                        selected.name,
                        sx + 10,
                        sy + 45,
                        WHITE
                    );

                    g.drawString(
                        font,
                        selected.description,
                        sx + 10,
                        sy + 68,
                        MUTED
                    );

                    g.drawString(
                        font,
                        selected.implemented
                            ? "IMPLEMENTED"
                            : "NOT IMPLEMENTED",
                        sx + 10,
                        sy + 120,
                        selected.implemented ? BLUE : 0xFFFFB45C
                    );
                }
            }

            g.drawString(
                font,
                "RIGHT SHIFT  -  CLOSE",
                left + 14,
                top + panelHeight - 17,
                MUTED
            );

            super.render(g, mouseX, mouseY, delta);
        }

        @Override
        public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
        ) {

            layout();

            double mx = event.x();
            double my = event.y();

            int sideX = left + 8;
            int sideY = top + 52;

            // Categories
            for (int i = 0; i < categories.length; i++) {

                int y = sideY + 27 + i * 36;

                if (mx >= sideX + 5
                    && mx <= sideX + sidebarWidth - 5
                    && my >= y - 4
                    && my <= y + 22) {

                    category = categories[i];
                    selected = null;
                    return true;
                }
            }

            // Module cards
            int contentX = left + sidebarWidth + 18;

            int contentRight =
                left + panelWidth - settingsWidth - 12;

            if (settingsWidth == 0) {
                contentRight = left + panelWidth - 12;
            }

            int availableWidth = contentRight - contentX;

            int gap = 7;
            int columns = availableWidth > 350 ? 2 : 1;

            int cardWidth = Math.max(
                80,
                (availableWidth - (columns - 1) * gap) / columns
            );

            int cardY = top + 61 + 38;
            int index = 0;

            for (Module module : MODULES) {

                if (!module.category.equals(category)) continue;

                int col = index % columns;
                int row = index / columns;

                int x = contentX + col * (cardWidth + gap);
                int y = cardY + row * 49;

                if (mx >= x && mx <= x + cardWidth
                    && my >= y && my <= y + 42) {

                    selected = module;

                    if (event.button() == 0 && module.implemented) {
                        module.enabled = !module.enabled;
                    }

                    return true;
                }

                index++;
            }

            return super.mouseClicked(event, doubleClick);
        }
    }
}
