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

    private static final int PURPLE = 0xFFB65CFF;
    private static final int BLUE = 0xFF687CFF;
    private static final int WHITE = 0xFFF2F0FF;
    private static final int MUTED = 0xFFAAA3BD;
    private static final int PANEL = 0xF20B0B16;
    private static final int CARD = 0xF51A1929;
    private static final int BORDER = 0xFF39304F;

    private static final List<Module> MODULES = new ArrayList<>();
    private static final List<BlockPos> scanQueue = new ArrayList<>();
    private static final Set<BlockPos> storageBlocks = new HashSet<>();
    private static final Set<BlockPos> amethystBlocks = new HashSet<>();
    private static final Map<String, Integer> chunkStorage = new HashMap<>();

    private static BlockPos scanCenter;
    private static BlockPos waypoint;
    private static int scanIndex;

    // Storage Finder settings
    private static boolean scanChests = true;
    private static boolean scanTrappedChests = true;
    private static boolean scanBarrels = true;
    private static boolean showStorageHud = true;
    private static int scanRadius = 12;

    private static void add(String name, String category,
                            String description, boolean implemented,
                            boolean enabled) {
        MODULES.add(new Module(name, category, description,
                implemented, enabled));
    }

    private static Module find(String name) {
        for (Module module : MODULES) {
            if (module.name.equals(name)) return module;
        }
        return null;
    }

    private static boolean enabled(String name) {
        Module module = find(name);
        return module != null && module.enabled && module.implemented;
    }

    private static void registerModules() {
        MODULES.clear();

        add("Storage Finder", "Base Finder",
                "Finds storage blocks in loaded nearby areas.", true, true);
        add("Chest Counter", "Base Finder",
                "Counts nearby chests and barrels.", true, true);
        add("Amethyst Scanner", "Base Finder",
                "Finds locally loaded amethyst blocks.", true, true);
        add("Chunk Analyzer", "Base Finder",
                "Analyzes local storage density.", true, true);
        add("Sus Chunks", "Base Finder",
                "Shows chunks with multiple storage blocks.", true, true);
        add("Better Sus Chunks", "Base Finder",
                "Extended local chunk analysis.", true, false);

        add("Block ESP", "Visuals",
                "Block highlighting is not implemented yet.", false, false);
        add("Chunk Borders", "Visuals",
                "Shows current chunk coordinates in HUD.", true, true);
        add("Waypoints", "Visuals",
                "Set a waypoint with P.", true, true);

        add("Player Tracers", "Player",
                "Visible-player tracers are not implemented yet.", false, false);
        add("Nametags", "Player",
                "Enhanced nametags are not implemented yet.", false, false);

        add("Crystal HUD / Counter", "Crystal",
                "Displays end crystal inventory count.", true, true);
        add("Crystal Cooldown", "Crystal",
                "Vanilla has no independent crystal cooldown.", false, false);
        add("Crystal Range Display", "Crystal",
                "Displays crystal training information.", true, true);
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

        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.larper.open_menu",
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
        ));

        setWaypoint = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.larper.set_waypoint",
                GLFW.GLFW_KEY_P,
                KeyMapping.Category.MISC
        ));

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

    // Scans only blocks in already loaded client-side chunks.
    private static void scanWorld(Minecraft mc) {
        BlockPos playerPos = mc.player.blockPosition();

        if (scanCenter == null
                || Math.abs(playerPos.getX() - scanCenter.getX()) >= 8
                || Math.abs(playerPos.getZ() - scanCenter.getZ()) >= 8) {
            rebuildScanQueue(playerPos);
        }

        int work = 80;

        while (work-- > 0 && scanIndex < scanQueue.size()) {
            BlockPos pos = scanQueue.get(scanIndex++);

            if (!mc.level.hasChunkAt(pos)) continue;

            var state = mc.level.getBlockState(pos);

            boolean storage =
                    (scanChests && state.is(Blocks.CHEST))
                    || (scanTrappedChests && state.is(Blocks.TRAPPED_CHEST))
                    || (scanBarrels && state.is(Blocks.BARREL));

            if (storage) {
                storageBlocks.add(pos);

                String key = (pos.getX() >> 4) + "," + (pos.getZ() >> 4);
                chunkStorage.merge(key, 1, Integer::sum);
            }

            boolean amethyst =
                    state.is(Blocks.AMETHYST_BLOCK)
                    || state.is(Blocks.BUDDING_AMETHYST)
                    || state.is(Blocks.AMETHYST_CLUSTER)
                    || state.is(Blocks.LARGE_AMETHYST_BUD)
                    || state.is(Blocks.MEDIUM_AMETHYST_BUD)
                    || state.is(Blocks.SMALL_AMETHYST_BUD);

            if (amethyst) amethystBlocks.add(pos);
        }
    }

    private static void rebuildScanQueue(BlockPos center) {
        scanCenter = center;
        scanQueue.clear();
        storageBlocks.clear();
        amethystBlocks.clear();
        chunkStorage.clear();
        scanIndex = 0;

        int vertical = 8;

        for (int x = -scanRadius; x <= scanRadius; x++) {
            for (int z = -scanRadius; z <= scanRadius; z++) {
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
            int crystals = mc.player.getInventory().countItem(Items.END_CRYSTAL);
            g.drawString(mc.font, "CRYSTALS  " + crystals, x, y, PURPLE);
            y += 12;
        }

        if (enabled("Storage Finder") && showStorageHud) {
            g.drawString(mc.font, "STORAGE FOUND  " + storageBlocks.size(),
                    x, y, BLUE);
            y += 12;
        }

        if (enabled("Chest Counter")) {
            g.drawString(mc.font, "CHESTS / BARRELS  " + storageBlocks.size(),
                    x, y, WHITE);
            y += 12;
        }

        if (enabled("Amethyst Scanner")) {
            g.drawString(mc.font, "AMETHYST  " + amethystBlocks.size(),
                    x, y, PURPLE);
            y += 12;
        }

        if (enabled("Chunk Analyzer") || enabled("Sus Chunks")) {
            int suspicious = 0;
            for (int count : chunkStorage.values()) {
                if (count >= 2) suspicious++;
            }
            g.drawString(mc.font, "STORAGE-DENSE CHUNKS  " + suspicious,
                    x, y, BLUE);
            y += 12;
        }

        if (enabled("Chunk Borders")) {
            int cx = mc.player.blockPosition().getX() >> 4;
            int cz = mc.player.blockPosition().getZ() >> 4;
            g.drawString(mc.font, "CHUNK  " + cx + " / " + cz, x, y, WHITE);
            y += 12;
        }

        if (enabled("Waypoints") && waypoint != null) {
            double distance = Math.sqrt(mc.player.distanceToSqr(
                    waypoint.getX(), waypoint.getY(), waypoint.getZ()));
            g.drawString(mc.font,
                    String.format("WAYPOINT  %.1fm  [%d %d %d]",
                            distance, waypoint.getX(),
                            waypoint.getY(), waypoint.getZ()),
                    x, y, PURPLE);
            y += 12;
        }

        if (enabled("Mace Status")) {
            boolean holding = mc.player.getMainHandItem().is(Items.MACE)
                    || mc.player.getOffhandItem().is(Items.MACE);
            g.drawString(mc.font,
                    holding ? "MACE EQUIPPED" : "MACE NOT EQUIPPED",
                    x, y, holding ? BLUE : MUTED);
            y += 12;
        }

        if (enabled("Mace Cooldown") || enabled("Treffer-Timing-Hilfe")) {
            int recovery = Math.round(
                    mc.player.getAttackStrengthScale(0.0F) * 100);
            g.drawString(mc.font, "ATTACK RECOVERY  " + recovery + "%",
                    x, y, BLUE);
            y += 12;
        }

        if (enabled("Fallhöhe-Anzeige")) {
            g.drawString(mc.font,
                    String.format("FALL DISTANCE  %.1f", mc.player.fallDistance),
                    x, y, WHITE);
            y += 12;
        }

        if (enabled("Elytra-Status")) {
            g.drawString(mc.font,
                    mc.player.isFallFlying() ? "ELYTRA  FLYING" : "ELYTRA  NOT FLYING",
                    x, y, BLUE);
            y += 12;
        }

        if (enabled("Totem-Anzeige") || enabled("Inventarhilfe")) {
            int totems = mc.player.getInventory().countItem(Items.TOTEM_OF_UNDYING);
            g.drawString(mc.font, "TOTEMS  " + totems, x, y,
                    totems > 0 ? 0xFF55DD99 : 0xFFFF7777);
        }
    }

    private static class Module {
        final String name;
        final String category;
        final String description;
        final boolean implemented;
        boolean enabled;

        Module(String name, String category, String description,
               boolean implemented, boolean enabled) {
            this.name = name;
            this.category = category;
            this.description = description;
            this.implemented = implemented;
            this.enabled = enabled;
        }
    }

    private static class LarperScreen extends Screen {

        private final String[] categories = {
                "Base Finder", "Visuals", "Player",
                "Crystal", "Mace", "Inventory"
        };

        private String category = "Base Finder";
        private Module selected;
        private Module settingsModule;

        private int left, top;
        private int panelWidth = 540;
        private int panelHeight = 330;

        private int sidebarWidth = 105;
        private int moduleX, moduleY, moduleWidth;
        private int settingsX, settingsY, settingsWidth;

        LarperScreen() {
            super(Component.literal("LARPER CLIENT"));
        }

        private void layout() {
            panelWidth = Math.min(540, width - 16);
            panelHeight = Math.min(330, height - 16);
            left = (width - panelWidth) / 2;
            top = (height - panelHeight) / 2;

            sidebarWidth = 105;
            moduleX = left + sidebarWidth + 12;
            moduleY = top + 55;

            settingsWidth = 178;
            settingsX = left + panelWidth - settingsWidth - 10;
            settingsY = top + 55;

            moduleWidth = settingsModule == null
                    ? panelWidth - sidebarWidth - 25
                    : settingsX - moduleX - 8;
        }

        private void drawPanel(GuiGraphics g, int x, int y,
                               int w, int h, int fill, int outline) {
            g.fill(x, y, x + w, y + h, fill);
            g.renderOutline(x, y, w, h, outline);
        }

        private void drawToggle(GuiGraphics g, int x, int y, boolean on) {
            int color = on ? 0xFF873BDA : 0xFF393544;
            g.fill(x, y, x + 27, y + 13, color);
            g.renderOutline(x, y, 27, 13, on ? PURPLE : BORDER);

            int knobX = on ? x + 15 : x + 2;
            g.fill(knobX, y + 2, knobX + 10, y + 11, WHITE);
        }

        private void drawSettingRow(GuiGraphics g, String label,
                                    int y, boolean value) {
            g.drawString(font, label, settingsX + 10, y + 3, WHITE);
            drawToggle(g, settingsX + settingsWidth - 40, y,
                    value);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY,
                           float delta) {
            layout();

            // Dim the Minecraft world without hiding it.
            g.fill(0, 0, width, height, 0x7800000A);

            // Main window and top bar.
            drawPanel(g, left, top, panelWidth, panelHeight, PANEL, BORDER);
            g.fill(left + 1, top + 1, left + panelWidth - 1, top + 37,
                    0xFF151020);
            g.fill(left + 1, top + 36, left + panelWidth - 1, top + 38,
                    PURPLE);

            g.drawString(font, "L", left + 13, top + 11, PURPLE);
            g.drawString(font, "LARPER CLIENT", left + 34, top + 11, WHITE);
            g.drawString(font, "1.21.11", left + panelWidth - 58,
                    top + 13, MUTED);

            // Sidebar.
            int sideX = left + 8;
            int sideY = top + 47;
            g.fill(sideX, sideY, sideX + sidebarWidth,
                    top + panelHeight - 9, 0xE5100E1B);
            g.drawString(font, "CATEGORIES", sideX + 8, sideY + 8, MUTED);

            for (int i = 0; i < categories.length; i++) {
                int y = sideY + 27 + i * 34;
                boolean active = category.equals(categories[i]);

                if (active) {
                    g.fill(sideX + 4, y - 4, sideX + sidebarWidth - 4,
                            y + 20, 0xFF302044);
                    g.fill(sideX + 4, y - 4, sideX + 7, y + 20, PURPLE);
                }

                g.drawString(font, categories[i], sideX + 12, y + 3,
                        active ? WHITE : MUTED);
            }

            // Module list.
            g.drawString(font, category.toUpperCase(), moduleX,
                    top + 47, PURPLE);

            int rowY = moduleY + 16;
            int row = 0;

            for (Module module : MODULES) {
                if (!module.category.equals(category)) continue;

                int y = rowY + row * 36;
                if (y + 31 > top + panelHeight - 27) break;

                boolean hover = mouseX >= moduleX && mouseX <= moduleX + moduleWidth
                        && mouseY >= y && mouseY <= y + 31;

                int bg = hover ? 0xFF292039 : CARD;
                g.fill(moduleX, y, moduleX + moduleWidth, y + 31, bg);

                if (selected == module) {
                    g.renderOutline(moduleX, y, moduleWidth, 31, PURPLE);
                }

                g.drawString(font, module.name, moduleX + 8, y + 5,
                        module.implemented ? WHITE : MUTED);

                String status = module.implemented
                        ? (module.enabled ? "ON" : "OFF")
                        : "NOT READY";

                g.drawString(font, status, moduleX + 8, y + 18,
                        !module.implemented ? 0xFFFFB45C
                                : module.enabled ? PURPLE : MUTED);

                if (module.implemented) {
                    drawToggle(g, moduleX + moduleWidth - 36, y + 9,
                            module.enabled);
                }

                row++;
            }

            // Settings panel appears after right-clicking a module.
            if (settingsModule != null) {
                drawSettings(g);
            } else {
                int infoX = moduleX + moduleWidth - 2;
                int infoY = top + panelHeight - 47;
                g.drawString(font, "LEFT CLICK: TOGGLE",
                        infoX - 2, infoY, MUTED);
                g.drawString(font, "RIGHT CLICK: SETTINGS",
                        infoX - 2, infoY + 12, MUTED);
            }

            g.drawString(font, "RIGHT SHIFT  -  CLOSE",
                    left + 12, top + panelHeight - 15, MUTED);

            super.render(g, mouseX, mouseY, delta);
        }

        private void drawSettings(GuiGraphics g) {
            drawPanel(g, settingsX, settingsY, settingsWidth,
                    panelHeight - 65, 0xF713101F, BORDER);

            g.drawString(font, "MODULE SETTINGS",
                    settingsX + 9, settingsY + 9, PURPLE);

            g.drawString(font, settingsModule.name,
                    settingsX + 9, settingsY + 25, WHITE);

            drawToggle(g, settingsX + settingsWidth - 39,
                    settingsY + 44, settingsModule.enabled);
            g.drawString(font, "Enabled",
                    settingsX + 9, settingsY + 47, WHITE);

            if (settingsModule.name.equals("Storage Finder")) {
                g.drawString(font, "SEARCH BLOCKS",
                        settingsX + 9, settingsY + 69, MUTED);

                drawSettingRow(g, "Chests", settingsY + 84, scanChests);
                drawSettingRow(g, "Trapped Chests",
                        settingsY + 105, scanTrappedChests);
                drawSettingRow(g, "Barrels",
                        settingsY + 126, scanBarrels);
                drawSettingRow(g, "Show in HUD",
                        settingsY + 147, showStorageHud);

                g.drawString(font, "SCAN RADIUS: " + scanRadius,
                        settingsX + 9, settingsY + 174, WHITE);

                int barX = settingsX + 10;
                int barY = settingsY + 194;
                int barW = settingsWidth - 20;

                g.fill(barX, barY, barX + barW, barY + 4, 0xFF393044);

                int knobX = barX + (scanRadius - 4) * barW / 28;
                g.fill(barX, barY, knobX, barY + 4, PURPLE);
                g.fill(knobX - 3, barY - 3, knobX + 4, barY + 7,
                        WHITE);

                g.drawString(font, "4", barX, barY + 12, MUTED);
                g.drawString(font, "32", barX + barW - 10,
                        barY + 12, MUTED);

                g.drawString(font, "Click the bar to adjust",
                        settingsX + 9, barY + 27, MUTED);
            } else {
                g.drawString(font, settingsModule.description,
                        settingsX + 9, settingsY + 75, MUTED);

                g.drawString(font, "RIGHT CLICK A MODULE",
                        settingsX + 9, settingsY + 108, MUTED);
                g.drawString(font, "TO OPEN ITS SETTINGS",
                        settingsX + 9, settingsY + 121, MUTED);
            }

            g.drawString(font, "X  CLOSE SETTINGS",
                    settingsX + 9, top + panelHeight - 30, MUTED);
        }

        private boolean inside(double mx, double my,
                               int x, int y, int w, int h) {
            return mx >= x && mx <= x + w
                    && my >= y && my <= y + h;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event,
                                    boolean doubleClick) {
            layout();

            double mx = event.x();
            double my = event.y();

            // Category selection.
            int sideX = left + 8;
            int sideY = top + 47;

            for (int i = 0; i < categories.length; i++) {
                int y = sideY + 27 + i * 34;

                if (inside(mx, my, sideX + 4, y - 4,
                        sidebarWidth - 8, 24)) {
                    category = categories[i];
                    selected = null;
                    settingsModule = null;
                    return true;
                }
            }

            // Module row selection and left/right click behavior.
            int rowY = moduleY + 16;
            int row = 0;

            for (Module module : MODULES) {
                if (!module.category.equals(category)) continue;

                int y = rowY + row * 36;
                if (y + 31 > top + panelHeight - 27) break;

                if (inside(mx, my, moduleX, y, moduleWidth, 31)) {
                    selected = module;

                    if (event.button() == 1) {
                        settingsModule = module;
                    } else if (event.button() == 0 && module.implemented) {
                        module.enabled = !module.enabled;
                    }

                    return true;
                }

                row++;
            }

            // Settings panel controls.
            if (settingsModule != null
                    && inside(mx, my, settingsX, settingsY,
                    settingsWidth, panelHeight - 65)) {

                if (event.button() == 0) {
                    int enabledY = settingsY + 44;

                    if (inside(mx, my, settingsX + settingsWidth - 45,
                            enabledY - 3, 38, 20)
                            || inside(mx, my, settingsX + 5,
                            enabledY - 3, settingsWidth - 10, 20)) {
                        if (settingsModule.implemented) {
                            settingsModule.enabled = !settingsModule.enabled;
                        }
                        return true;
                    }

                    if (settingsModule.name.equals("Storage Finder")) {
                        if (inside(mx, my, settingsX + 5,
                                settingsY + 81, settingsWidth - 10, 21)) {
                            scanChests = !scanChests;
                            rebuildScanQueue(Minecraft.getInstance().player.blockPosition());
                            return true;
                        }

                        if (inside(mx, my, settingsX + 5,
                                settingsY + 102, settingsWidth - 10, 21)) {
                            scanTrappedChests = !scanTrappedChests;
                            rebuildScanQueue(Minecraft.getInstance().player.blockPosition());
                            return true;
                        }

                        if (inside(mx, my, settingsX + 5,
                                settingsY + 123, settingsWidth - 10, 21)) {
                            scanBarrels = !scanBarrels;
                            rebuildScanQueue(Minecraft.getInstance().player.blockPosition());
                            return true;
                        }

                        if (inside(mx, my, settingsX + 5,
                                settingsY + 144, settingsWidth - 10, 21)) {
                            showStorageHud = !showStorageHud;
                            return true;
                        }

                        int barX = settingsX + 10;
                        int barY = settingsY + 191;
                        int barW = settingsWidth - 20;

                        if (inside(mx, my, barX, barY - 5, barW, 16)) {
                            double fraction = Math.max(0,
                                    Math.min(1, (mx - barX) / barW));
                            scanRadius = 4 + (int) Math.round(fraction * 28);

                            Minecraft mc = Minecraft.getInstance();
                            if (mc.player != null) {
                                rebuildScanQueue(mc.player.blockPosition());
                            }
                            return true;
                        }
                    }
                }
            }

            return super.mouseClicked(event, doubleClick);
        }
    }
}
