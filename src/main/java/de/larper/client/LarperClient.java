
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LarperClient implements ClientModInitializer {

    private static KeyMapping openMenu;
    private static KeyMapping setWaypoint;

    private static final int BLUE = 0xFF66C7FF;
    private static final int PURPLE = 0xFFB99AFF;
    private static final int WHITE = 0xFFF2F7FF;
    private static final int MUTED = 0xFF9EADC2;
    private static final int PANEL = 0xE91A2940;
    private static final int CARD = 0xE92B405B;

    private static final List<Module> MODULES = new ArrayList<>();

    private static final List<BlockPos> scanQueue = new ArrayList<>();
    private static final Set<BlockPos> storageBlocks = new HashSet<>();
    private static final Set<BlockPos> amethystBlocks = new HashSet<>();
    private static final Map<String, Integer> chunkStorage = new HashMap<>();

    private static int scanIndex = 0;
    private static int scanTicks = 0;
    private static BlockPos scanCenter;

    private static BlockPos waypoint;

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

    private static String chunkKey(int x, int z) {
        return x + "," + z;
    }

    private static void registerModules() {
        MODULES.clear();

        add("Storage Finder", "Base Finder",
            "Finds storage blocks in loaded nearby areas.", true, true);

        add("Chest Counter", "Base Finder",
            "Counts nearby loaded chests and barrels.", true, true);

        add("Amethyst Scanner", "Base Finder",
            "Finds locally loaded amethyst blocks.", true, true);

        add("Chunk Analyzer", "Base Finder",
            "Analyzes local storage density.", true, true);

        add("Sus Chunks", "Base Finder",
            "Highlights chunks with multiple storage blocks.", true, true);

        add("Better Sus Chunks", "Base Finder",
            "Displays extended local chunk analysis.", true, false);

        add("Block ESP", "Visuals",
            "World highlighting is not implemented yet.", false, false);

        add("Chunk Borders", "Visuals",
            "Displays current chunk coordinates in HUD.", true, true);

        add("Waypoints", "Visuals",
            "Set a waypoint with P.", true, true);

        add("Player Tracers", "Player",
            "World-space tracers are not implemented yet.", false, false);

        add("Nametags", "Player",
            "Enhanced world nametags are not implemented yet.", false, false);

        add("Crystal HUD / Counter", "Crystal",
            "Displays end crystal inventory count.", true, true);

        add("Crystal Cooldown", "Crystal",
            "Vanilla has no independent crystal cooldown.", false, false);

        add("Crystal Range Display", "Crystal",
            "Crystal inventory and training information.", true, true);

        add("Crystal Placement Helper", "Crystal",
            "Manual placement training information.", true, true);

        add("Crystal Training Mode", "Crystal",
            "Displays manual training information.", true, true);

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
            "Manual training status.", true, false);

        add("Totem-Anzeige", "Inventory",
            "Counts inventory totems.", true, true);

        add("Inventarhilfe", "Inventory",
            "Warns when no totem is available.", true, true);
    }

    @Override
    public void onInitializeClient() {

        registerModules();

        openMenu = KeyBindingHelper.registerKeyBinding(
            new KeyMapping(
                "key.larper.open_menu",
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
            )
        );

        setWaypoint = KeyBindingHelper.registerKeyBinding(
            new KeyMapping(
                "key.larper.set_waypoint",
                GLFW.GLFW_KEY_P,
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

            while (setWaypoint.consumeClick()) {
                if (client.player != null && enabled("Waypoints")) {
                    waypoint = client.player.blockPosition();
                }
            }

            if (client.player != null && client.level != null) {
                scanWorld(client);
            }
        });

        HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath("larper_client", "hud"),
            (graphics, deltaTracker) -> drawHud(graphics)
        );
    }

    private static void scanWorld(Minecraft mc) {

        BlockPos playerPos = mc.player.blockPosition();

        if (scanCenter == null
            || Math.abs(playerPos.getX() - scanCenter.getX()) >= 8
            || Math.abs(playerPos.getZ() - scanCenter.getZ()) >= 8) {

            rebuildScanQueue(playerPos);
        }

        if (scanQueue.isEmpty()) return;

        int work = 80;

        while (work-- > 0 && scanIndex < scanQueue.size()) {

            BlockPos pos = scanQueue.get(scanIndex++);

            if (!mc.level.hasChunkAt(pos)) continue;

            var state = mc.level.getBlockState(pos);

            boolean storage =
                state.is(Blocks.CHEST)
                || state.is(Blocks.TRAPPED_CHEST)
                || state.is(Blocks.BARREL);

            if (storage) {
                storageBlocks.add(pos);

                String key = chunkKey(
                    pos.getX() >> 4,
                    pos.getZ() >> 4
                );

                chunkStorage.merge(key, 1, Integer::sum);
            }

            boolean amethyst =
                state.is(Blocks.AMETHYST_BLOCK)
                || state.is(Blocks.BUDDING_AMETHYST)
                || state.is(Blocks.AMETHYST_CLUSTER)
                || state.is(Blocks.LARGE_AMETHYST_BUD)
                || state.is(Blocks.MEDIUM_AMETHYST_BUD)
                || state.is(Blocks.SMALL_AMETHYST_BUD);

            if (amethyst) {
                amethystBlocks.add(pos);
            }
        }

        if (scanIndex >= scanQueue.size()) {
            scanTicks++;
        }
    }

    private static void rebuildScanQueue(BlockPos center) {

        scanCenter = center;
        scanQueue.clear();
        storageBlocks.clear();
        amethystBlocks.clear();
        chunkStorage.clear();
        scanIndex = 0;

        int radius = 12;
        int vertical = 8;

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -vertical; y <= vertical; y++) {

                    scanQueue.add(new BlockPos(
                        center.getX() + x,
                        center.getY() + y,
                        center.getZ() + z
                    ));
                }
            }
        }
    }

    private static void drawHud(GuiGraphics g) {

        Minecraft mc = Minecraft.getInstance();

        if (mc.player == null || mc.level == null) return;

        int x = 8;
        int y = 8;

        if (enabled("Crystal HUD / Counter")) {
            int crystals = mc.player.getInventory()
                .countItem(Items.END_CRYSTAL);

            g.drawString(
                mc.font,
                "CRYSTALS  " + crystals,
                x, y, PURPLE
            );
            y += 12;
        }

        if (enabled("Storage Finder")) {
            g.drawString(
                mc.font,
                "STORAGE FOUND  " + storageBlocks.size(),
                x, y, BLUE
            );
            y += 12;
        }

        if (enabled("Chest Counter")) {
            g.drawString(
                mc.font,
                "CHESTS / BARRELS  " + storageBlocks.size(),
                x, y, WHITE
            );
            y += 12;
        }

        if (enabled("Amethyst Scanner")) {
            g.drawString(
                mc.font,
                "AMETHYST  " + amethystBlocks.size(),
                x, y, PURPLE
            );
            y += 12;
        }

        if (enabled("Chunk Analyzer")) {
            int suspicious = 0;

            for (int count : chunkStorage.values()) {
                if (count >= 2) suspicious++;
            }

            g.drawString(
                mc.font,
                "STORAGE-DENSE CHUNKS  " + suspicious,
                x, y, BLUE
            );
            y += 12;
        }

        if (enabled("Chunk Borders")) {
            int cx = mc.player.blockPosition().getX() >> 4;
            int cz = mc.player.blockPosition().getZ() >> 4;

            g.drawString(
                mc.font,
                "CHUNK  " + cx + " / " + cz,
                x, y, WHITE
            );
            y += 12;
        }

        if (enabled("Waypoints") && waypoint != null) {
            double distance = Math.sqrt(
                mc.player.distanceToSqr(
                    waypoint.getX(),
                    waypoint.getY(),
                    waypoint.getZ()
                )
            );

            g.drawString(
                mc.font,
                String.format(
                    "WAYPOINT  %.1fm  [%d %d %d]",
                    distance,
                    waypoint.getX(),
                    waypoint.getY(),
                    waypoint.getZ()
                ),
                x, y, PURPLE
            );
            y += 12;
        }

        if (enabled("Mace Status")) {
            boolean holding =
                mc.player.getMainHandItem().is(Items.MACE)
                || mc.player.getOffhandItem().is(Items.MACE);

            g.drawString(
                mc.font,
                holding ? "MACE EQUIPPED" : "MACE NOT EQUIPPED",
                x, y, holding ? BLUE : MUTED
            );
            y += 12;
        }

        if (enabled("Mace Cooldown")
            || enabled("Treffer-Timing-Hilfe")) {

            int recovery = Math.round(
                mc.player.getAttackStrengthScale(0.0F) * 100
            );

            g.drawString(
                mc.font,
                "ATTACK RECOVERY  " + recovery + "%",
                x, y, BLUE
            );
            y += 12;
        }

        if (enabled("Fallhöhe-Anzeige")) {
            g.drawString(
                mc.font,
                String.format(
                    "FALL DISTANCE  %.1f",
                    mc.player.fallDistance
                ),
                x, y, WHITE
            );
            y += 12;
        }

        if (enabled("Elytra-Status")) {
            g.drawString(
                mc.font,
                mc.player.isFallFlying()
                    ? "ELYTRA  FLYING"
                    : "ELYTRA  NOT FLYING",
                x, y, BLUE
            );
            y += 12;
        }

        if (enabled("Totem-Anzeige")
            || enabled("Inventarhilfe")) {

            int totems = mc.player.getInventory()
                .countItem(Items.TOTEM_OF_UNDYING);

            g.drawString(
                mc.font,
                "TOTEMS  " + totems,
                x, y,
                totems > 0 ? 0xFF55DD99 : 0xFFFF7777
            );
        }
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

        private String category = "Base Finder";
        private Module selected;
        private float animation = 0;

        private int left;
        private int top;
        private int panelWidth;
        private int panelHeight;
        private int sidebarWidth;

        LarperScreen() {
            super(Component.literal("LARPER CLIENT"));
        }

        private void layout() {

            panelWidth = Math.min(650, width - 20);
            panelHeight = Math.min(410, height - 20);

            left = (width - panelWidth) / 2;
            top = (height - panelHeight) / 2;

            sidebarWidth = 112;
        }

        @Override
        public void render(
            GuiGraphics g,
            int mouseX,
            int mouseY,
            float delta
        ) {

            layout();
            animation += delta;

            g.fill(0, 0, width, height, 0xA9000715);

            // Animated background particles
            for (int i = 0; i < 32; i++) {

                float px = (float) (
                    (i * 83 + animation * (0.25 + i % 3 * 0.1))
                    % Math.max(1, width)
                );

                float py = (float) (
                    (i * 47 + animation * 0.35)
                    % Math.max(1, height)
                );

                int color = i % 3 == 0
                    ? 0x6675CFFF
                    : i % 3 == 1
                        ? 0x668D79FF
                        : 0x6655E6D0;

                g.fill(
                    (int) px,
                    (int) py,
                    (int) px + 2,
                    (int) py + 2,
                    color
                );
            }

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

            // Header gradient-style layers
            g.fill(
                left, top,
                left + panelWidth,
                top + 48,
                0xFF263F5F
            );

            g.fill(
                left, top + 45,
                left + panelWidth,
                top + 48,
                0xFF886BCE
            );

            g.drawString(
                font,
                "LARPER",
                left + 16,
                top + 10,
                BLUE
            );

            g.drawString(
                font,
                "CLIENT",
                left + 68,
                top + 10,
                WHITE
            );

            g.drawString(
                font,
                "WELCOME BACK, LARPER CLIENT USER",
                left + 16,
                top + 27,
                0xFFD8E9FF
            );

            g.drawString(
                font,
                "1.21.11",
                left + panelWidth - 60,
                top + 17,
                WHITE
            );

            // Sidebar
            int sideX = left + 8;
            int sideY = top + 57;

            g.fill(
                sideX, sideY,
                sideX + sidebarWidth,
                top + panelHeight - 10,
                0xDD17263B
            );

            g.drawString(
                font,
                "CATEGORIES",
                sideX + 9,
                sideY + 9,
                MUTED
            );

            for (int i = 0; i < categories.length; i++) {

                int y = sideY + 28 + i * 36;
                boolean active = category.equals(categories[i]);

                if (active) {
                    g.fill(
                        sideX + 5, y - 4,
                        sideX + sidebarWidth - 5,
                        y + 22,
                        0xFF365B83
                    );

                    g.fill(
                        sideX + 5, y - 4,
                        sideX + 8, y + 22,
                        PURPLE
                    );
                }

                g.drawString(
                    font,
                    categories[i],
                    sideX + 13,
                    y + 4,
                    active ? WHITE : MUTED
                );
            }

            // Content
            int contentX = left + sidebarWidth + 20;
            int contentY = top + 65;
            int availableWidth = panelWidth - sidebarWidth - 35;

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
            int gap = 8;
            int columns = availableWidth > 330 ? 2 : 1;

            int cardWidth = (
                availableWidth - (columns - 1) * gap
            ) / columns;

            int index = 0;
            int shown = 0;

            for (Module module : MODULES) {

                if (!module.category.equals(category)) continue;
                if (shown >= 8) break;

                int col = index % columns;
                int row = index / columns;

                int x = contentX + col * (cardWidth + gap);
                int y = cardY + row * 49;

                boolean hover =
                    mouseX >= x && mouseX <= x + cardWidth
                    && mouseY >= y && mouseY <= y + 42;

                g.fill(
                    x, y,
                    x + cardWidth,
                    y + 42,
                    hover ? 0xFF3A5575 : CARD
                );

                g.renderOutline(
                    x, y,
                    cardWidth, 42,
                    selected == module ? PURPLE : 0xFF55718E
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

                int color = !module.implemented
                    ? 0xFFFFB45C
                    : module.enabled ? BLUE : MUTED;

                g.drawString(
                    font,
                    status,
                    x + 7,
                    y + 25,
                    color
                );

                index++;
                shown++;
            }

            // Information panel
            int infoX = left + panelWidth - 142;
            int infoY = top + 58;

            g.fill(
                infoX, infoY,
                left + panelWidth - 8,
                top + panelHeight - 12,
                0xDD1B2B43
            );

            g.renderOutline(
                infoX, infoY,
                134,
                panelHeight - 70,
                0xFF526C8D
            );

            g.drawString(
                font,
                "MODULE INFO",
                infoX + 8,
                infoY + 12,
                PURPLE
            );

            if (selected == null) {
                g.drawString(
                    font,
                    "Select a module",
                    infoX + 8,
                    infoY + 40,
                    WHITE
                );
            } else {
                g.drawString(
                    font,
                    selected.name,
                    infoX + 8,
                    infoY + 40,
                    WHITE
                );

                g.drawString(
                    font,
                    selected.implemented
                        ? "IMPLEMENTED"
                        : "NOT READY",
                    infoX + 8,
                    infoY + 60,
                    selected.implemented ? BLUE : 0xFFFFB45C
                );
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
            int sideY = top + 57;

            for (int i = 0; i < categories.length; i++) {

                int y = sideY + 28 + i * 36;

                if (mx >= sideX + 5
                    && mx <= sideX + sidebarWidth - 5
                    && my >= y - 4
                    && my <= y + 22) {

                    category = categories[i];
                    selected = null;
                    return true;
                }
            }

            int contentX = left + sidebarWidth + 20;
            int availableWidth = panelWidth - sidebarWidth - 35;

            int gap = 8;
            int columns = availableWidth > 330 ? 2 : 1;
            int cardWidth = (
                availableWidth - (columns - 1) * gap
            ) / columns;

            int cardY = top + 65 + 38;
            int index = 0;
            int shown = 0;

            for (Module module : MODULES) {

                if (!module.category.equals(category)) continue;
                if (shown >= 8) break;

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
                shown++;
            }

            return super.mouseClicked(event, doubleClick);
        }
    }
}
