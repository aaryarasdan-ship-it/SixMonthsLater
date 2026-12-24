package com.sixmonthslater.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.sixmonthslater.entity.Player;
import com.sixmonthslater.entity.TimedAction;
import com.sixmonthslater.items.Inventory;
import com.sixmonthslater.items.ItemType;
import com.sixmonthslater.settings.VideoSettings;
import com.sixmonthslater.world.LootContainer;

import java.util.ArrayList;
import java.util.List;

/**
 * Crisp Drag-and-Drop Inventory and Storage Container overlay.
 * - Drag items from Container -> Inventory to loot
 * - Drag items from Inventory -> Container to store/deposit
 * - Drag items within Inventory to reorder
 * - Quick-click Inventory item to Use/Eat/Heal/Equip; quick-click Container item to Take
 */
public class InventoryHudRenderer implements Disposable {
    private enum DragSource { NONE, INVENTORY, CONTAINER }

    private static class ItemRow {
        final Rectangle rect = new Rectangle();
        final DragSource source;
        final int index;
        final ItemType item;

        ItemRow(float x, float y, float w, float h, DragSource source, int index, ItemType item) {
            this.rect.set(x, y, w, h);
            this.source = source;
            this.index = index;
            this.item = item;
        }
    }

    private final SpriteBatch batch;
    private final OrthographicCamera uiCam = new OrthographicCamera();
    private final UiStyle ui;
    private final VideoSettings settings;

    public boolean inventoryOpen = false;
    public LootContainer openContainer = null;

    private final Rectangle invPanelRect = new Rectangle();
    private final Rectangle containerPanelRect = new Rectangle();
    private final Rectangle takeAllRect = new Rectangle();
    private final Rectangle closeRect = new Rectangle();
    private final List<ItemRow> itemRows = new ArrayList<>();

    // Drag-and-drop state
    private DragSource dragSource = DragSource.NONE;
    private int dragIndex = -1;
    private ItemType dragItem = null;
    private float dragStartUiX, dragStartUiY;
    private boolean draggingActive = false;

    // Scroll offsets for long lists
    private int invScroll = 0;
    private int containerScroll = 0;

    private final Color panelBg = new Color(0.08f, 0.10f, 0.13f, 0.93f);
    private final Color panelBorder = new Color(0.32f, 0.38f, 0.46f, 0.90f);
    private final Color dropHighlightInv = new Color(0.34f, 0.80f, 0.52f, 0.95f);
    private final Color dropHighlightLoot = new Color(0.38f, 0.72f, 0.96f, 0.95f);

    public InventoryHudRenderer(UiStyle ui, VideoSettings settings) {
        this.ui = ui;
        this.settings = settings;
        this.batch = new SpriteBatch();
    }

    public boolean isOpen() {
        return inventoryOpen || openContainer != null;
    }

    public void closeAll() {
        inventoryOpen = false;
        openContainer = null;
        clearDrag();
    }

    private void clearDrag() {
        dragSource = DragSource.NONE;
        dragIndex = -1;
        dragItem = null;
        draggingActive = false;
    }

    public void openLoot(LootContainer container) {
        container.searched = true;
        this.openContainer = container;
        this.inventoryOpen = true;
        this.containerScroll = 0;
        clearDrag();
    }

    public boolean handleScroll(int screenX, int screenY, float amountY) {
        if (!isOpen()) return false;
        float ux = toUiX(screenX);
        float uy = toUiY(screenY);
        int delta = amountY > 0 ? 1 : -1;
        if (invPanelRect.contains(ux, uy)) {
            invScroll = Math.max(0, invScroll + delta);
            return true;
        }
        if (openContainer != null && containerPanelRect.contains(ux, uy)) {
            containerScroll = Math.max(0, containerScroll + delta);
            return true;
        }
        return false;
    }

    public void toggleInventory() {
        if (isOpen()) {
            closeAll();
        } else {
            inventoryOpen = true;
        }
    }

    public void takeAllFromOpenContainer(Player player) {
        if (openContainer == null || !player.alive || openContainer.items.isEmpty()) return;
        final LootContainer targetContainer = openContainer;
        player.cancelActions();
        int count = targetContainer.items.size();
        for (int i = 0; i < count; i++) {
            final ItemType item = targetContainer.items.get(i);
            float dur = 0.40f + item.weight * 0.12f;
            player.queueAction(new TimedAction("Taking " + item.displayName + "...", dur, () -> {
                if (openContainer != targetContainer) return;
                int idx = targetContainer.items.indexOf(item);
                if (idx < 0) return;
                if (player.inventory.add(item)) {
                    targetContainer.items.remove(idx);
                } else {
                    player.cancelActions();
                    player.showToast("Too heavy to carry more!");
                }
            }));
        }
    }

    private void queueTakeItem(Player player, final LootContainer container, final ItemType item) {
        if (!player.inventory.canAdd(item)) {
            player.showToast("Too heavy to carry!");
            return;
        }
        float dur = 0.42f + item.weight * 0.12f;
        player.queueAction(new TimedAction("Taking " + item.displayName + "...", dur, () -> {
            if (openContainer != container) return;
            int idx = container.items.indexOf(item);
            if (idx < 0) return;
            if (player.inventory.add(item)) {
                container.items.remove(idx);
                player.showToast("Looted " + item.displayName);
            } else {
                player.showToast("Too heavy to carry!");
            }
        }));
    }

    private void queueStoreItem(Player player, final LootContainer container, final ItemType item) {
        float dur = 0.40f + item.weight * 0.10f;
        player.queueAction(new TimedAction("Storing " + item.displayName + "...", dur, () -> {
            if (openContainer != container) return;
            int idx = player.inventory.items.indexOf(item);
            if (idx < 0) return;
            container.items.add(item);
            container.searched = true;
            player.inventory.remove(idx);
            player.showToast("Stored " + item.displayName + " in " + container.name);
        }));
    }

    public void resize(int width, int height) {
        float scale = settings.getUiScale();
        uiCam.setToOrtho(false, width / scale, height / scale);
        uiCam.update();
    }

    private float toUiX(int screenX) {
        return screenX / settings.getUiScale();
    }

    private float toUiY(int screenY) {
        return (Gdx.graphics.getHeight() - screenY) / settings.getUiScale();
    }

    public boolean isPointInsidePanels(int screenX, int screenY) {
        if (!isOpen()) return false;
        float ux = toUiX(screenX);
        float uy = toUiY(screenY);
        if (invPanelRect.contains(ux, uy)) return true;
        return openContainer != null && containerPanelRect.contains(ux, uy);
    }

    public boolean handleTouchDown(int screenX, int screenY, Player player) {
        if (!isOpen()) return false;
        float ux = toUiX(screenX);
        float uy = toUiY(screenY);

        if (openContainer != null) {
            if (takeAllRect.contains(ux, uy)) {
                takeAllFromOpenContainer(player);
                return true;
            }
            if (closeRect.contains(ux, uy)) {
                closeAll();
                return true;
            }
        }

        for (ItemRow row : itemRows) {
            if (row.rect.contains(ux, uy)) {
                dragSource = row.source;
                dragIndex = row.index;
                dragItem = row.item;
                dragStartUiX = ux;
                dragStartUiY = uy;
                draggingActive = false;
                return true;
            }
        }
        return isPointInsidePanels(screenX, screenY);
    }

    public boolean handleTouchDragged(int screenX, int screenY) {
        if (dragSource == DragSource.NONE) return false;
        float ux = toUiX(screenX);
        float uy = toUiY(screenY);
        float dx = ux - dragStartUiX;
        float dy = uy - dragStartUiY;
        if (dx * dx + dy * dy > 36f) { // > 6px movement activates drag
            draggingActive = true;
        }
        return true;
    }

    public boolean handleTouchUp(int screenX, int screenY, Player player) {
        if (dragSource == DragSource.NONE) return false;
        float ux = toUiX(screenX);
        float uy = toUiY(screenY);

        if (!draggingActive) {
            // Treat as quick-click (starts timed action)
            if (dragSource == DragSource.INVENTORY) {
                player.useInventoryItem(dragIndex);
            } else if (dragSource == DragSource.CONTAINER && openContainer != null && dragIndex < openContainer.items.size()) {
                ItemType it = openContainer.items.get(dragIndex);
                queueTakeItem(player, openContainer, it);
            }
            clearDrag();
            return true;
        }

        // Complete Drag-and-Drop transfer (with timed action)
        if (dragSource == DragSource.CONTAINER && openContainer != null) {
            if (invPanelRect.contains(ux, uy) && dragIndex >= 0 && dragIndex < openContainer.items.size()) {
                ItemType it = openContainer.items.get(dragIndex);
                queueTakeItem(player, openContainer, it);
            }
        } else if (dragSource == DragSource.INVENTORY) {
            if (openContainer != null && containerPanelRect.contains(ux, uy)
                    && dragIndex >= 0 && dragIndex < player.inventory.items.size()) {
                ItemType it = player.inventory.items.get(dragIndex);
                queueStoreItem(player, openContainer, it);
            } else if (invPanelRect.contains(ux, uy) && dragIndex >= 0 && dragIndex < player.inventory.items.size()) {
                // Reorder inside backpack
                int targetIdx = -1;
                for (ItemRow row : itemRows) {
                    if (row.source == DragSource.INVENTORY && row.rect.contains(ux, uy)) {
                        targetIdx = row.index;
                        break;
                    }
                }
                if (targetIdx >= 0 && targetIdx != dragIndex && targetIdx < player.inventory.items.size()) {
                    ItemType moved = player.inventory.items.remove(dragIndex);
                    player.inventory.items.add(targetIdx, moved);
                }
            }
        }

        clearDrag();
        return true;
    }

    public void render(Player player) {
        if (!isOpen()) return;
        itemRows.clear();

        if (openContainer != null) {
            float dx = openContainer.x - player.pos.x;
            float dy = openContainer.y - player.pos.y;
            if (dx * dx + dy * dy > 3.2f * 3.2f) {
                openContainer = null;
                clearDrag();
            }
        }

        float w = uiCam.viewportWidth;
        float h = uiCam.viewportHeight;
        float mx = toUiX(Gdx.input.getX());
        float my = toUiY(Gdx.input.getY());

        float panelW = 350f;
        float panelH = Math.min(480f, h - 120f);
        float panelY = (h - panelH) * 0.5f;

        float invX = (openContainer != null) ? (w * 0.5f - panelW - 14f) : (w - panelW - 22f);
        invPanelRect.set(invX, panelY, panelW, panelH);

        batch.setProjectionMatrix(uiCam.combined);
        batch.begin();

        Color invBorder = (draggingActive && dragSource == DragSource.CONTAINER && invPanelRect.contains(mx, my))
                ? dropHighlightInv : panelBorder;
        renderInventoryPanel(player, invPanelRect, invBorder, mx, my);

        if (openContainer != null) {
            float lootX = w * 0.5f + 14f;
            containerPanelRect.set(lootX, panelY, panelW, panelH);
            Color lootBorder = (draggingActive && dragSource == DragSource.INVENTORY && containerPanelRect.contains(mx, my))
                    ? dropHighlightLoot : panelBorder;
            renderContainerPanel(openContainer, containerPanelRect, lootBorder, mx, my);
        } else {
            containerPanelRect.set(0, 0, 0, 0);
        }

        // Draw floating ghost card when dragging
        if (draggingActive && dragItem != null) {
            float gw = 260f;
            float gh = 36f;
            float gx = mx - gw * 0.5f;
            float gy = my - gh * 0.5f;
            ui.drawRoundedPanel(batch, gx, gy, gw, gh,
                    new Color(0.16f, 0.22f, 0.30f, 0.96f), new Color(0.88f, 0.84f, 0.52f, 0.98f));
            ui.boldFont.setColor(getCategoryColor(dragItem.category));
            ui.boldFont.draw(batch, getTag(dragItem.category), gx + 10f, gy + 24f);
            ui.boldFont.setColor(Color.WHITE);
            ui.boldFont.draw(batch, dragItem.displayName, gx + 62f, gy + 24f);
        }

        batch.setColor(Color.WHITE);
        batch.end();
    }

    private void renderInventoryPanel(Player player, Rectangle p, Color border, float mx, float my) {
        ui.drawRoundedPanel(batch, p.x, p.y, p.width, p.height, panelBg, border);
        float curEnc = player.inventory.getCurrentEncumbrance();
        float maxEnc = player.inventory.getEncumbranceLimit();
        String bagTitle = player.inventory.backpackTier == 2 ? "HIKING PACK"
                : player.inventory.backpackTier == 1 ? "SCHOOL PACK" : "INVENTORY";
        ui.boldFont.setColor(curEnc > maxEnc ? new Color(0.98f, 0.42f, 0.32f, 1f) : new Color(0.95f, 0.90f, 0.68f, 1f));
        ui.boldFont.draw(batch, String.format("%s  (%.1f / %.1f)", bagTitle, curEnc, maxEnc),
                p.x + 16f, p.y + p.height - 16f);

        float rowH = 38f;
        float rowGap = 6f;
        float listTop = p.y + p.height - 42f;
        int maxRows = Math.max(1, (int) ((listTop - (p.y + 12f)) / (rowH + rowGap)));
        int totalItems = player.inventory.items.size();
        int maxScroll = Math.max(0, totalItems - maxRows);
        if (invScroll > maxScroll) invScroll = maxScroll;

        if (totalItems == 0) {
            ui.smallFont.setColor(0.58f, 0.62f, 0.68f, 1f);
            ui.smallFont.draw(batch, "(Empty — drag items here from containers)", p.x + 16f, listTop - 16f);
            return;
        }

        int endIdx = Math.min(totalItems, invScroll + maxRows);
        for (int i = invScroll; i < endIdx; i++) {
            int visRow = i - invScroll;
            ItemType item = player.inventory.items.get(i);
            float ry = listTop - (visRow + 1) * rowH - visRow * rowGap;
            ItemRow row = new ItemRow(p.x + 12f, ry, p.width - 24f, rowH, DragSource.INVENTORY, i, item);
            itemRows.add(row);

            boolean isBeingDragged = draggingActive && dragSource == DragSource.INVENTORY && dragIndex == i;
            boolean hovered = row.rect.contains(mx, my);
            boolean eqWeapon = player.inventory.isEquippedWeaponSlot(i);
            boolean equipped = eqWeapon || (item == ItemType.FLASHLIGHT && player.inventory.flashlightOn);

            Color fill = isBeingDragged ? new Color(0.10f, 0.12f, 0.16f, 0.45f)
                    : equipped ? new Color(0.18f, 0.34f, 0.26f, 0.94f)
                    : hovered ? new Color(0.20f, 0.25f, 0.33f, 0.95f)
                    : new Color(0.13f, 0.16f, 0.21f, 0.88f);
            Color rowBorder = hovered ? new Color(0.56f, 0.64f, 0.74f, 0.85f) : new Color(0.24f, 0.28f, 0.34f, 0.55f);
            ui.drawRoundedRect(batch, row.rect.x, row.rect.y, row.rect.width, row.rect.height, fill, rowBorder);

            float textAlpha = isBeingDragged ? 0.35f : 1f;
            Color catCol = getCategoryColor(item.category);
            ui.boldFont.setColor(catCol.r, catCol.g, catCol.b, textAlpha);
            ui.boldFont.draw(batch, getTag(item.category), row.rect.x + 10f, row.rect.y + 26f);

            String suffix = eqWeapon ? "  [EQ]"
                    : (item == ItemType.FLASHLIGHT && player.inventory.flashlightOn) ? "  [ON]" : "";
            ui.boldFont.setColor(equipped ? 0.98f : 0.92f, equipped ? 0.94f : 0.93f, equipped ? 0.60f : 0.92f, textAlpha);
            ui.boldFont.draw(batch, item.displayName + suffix, row.rect.x + 62f, row.rect.y + 29f);

            float effW = player.inventory.getItemEffectiveWeight(i);
            ui.smallFont.setColor(eqWeapon ? 0.56f : 0.78f, eqWeapon ? 0.92f : 0.80f, eqWeapon ? 0.64f : 0.84f, textAlpha);
            ui.smallFont.draw(batch, String.format("%.1f", effW), row.rect.x + row.rect.width - 34f, row.rect.y + 29f);

            ui.smallFont.setColor(0.68f, 0.74f, 0.80f, textAlpha);
            ui.smallFont.draw(batch, item.description, row.rect.x + 62f, row.rect.y + 13f);
        }
    }

    private void renderContainerPanel(LootContainer container, Rectangle p, Color border, float mx, float my) {
        ui.drawRoundedPanel(batch, p.x, p.y, p.width, p.height, panelBg, border);
        ui.boldFont.setColor(0.66f, 0.88f, 0.98f, 1f);
        ui.boldFont.draw(batch, container.name.toUpperCase() + "  (" + container.items.size() + ")",
                p.x + 16f, p.y + p.height - 16f);

        float rowH = 38f;
        float rowGap = 6f;
        float listTop = p.y + p.height - 42f;
        float listBottom = p.y + 54f;
        int maxRows = Math.max(1, (int) ((listTop - listBottom) / (rowH + rowGap)));
        int totalItems = container.items.size();
        int maxScroll = Math.max(0, totalItems - maxRows);
        if (containerScroll > maxScroll) containerScroll = maxScroll;

        if (totalItems == 0) {
            ui.smallFont.setColor(0.58f, 0.62f, 0.68f, 1f);
            ui.smallFont.draw(batch, "(Empty — drag items here from inventory to store)", p.x + 16f, listTop - 16f);
        } else {
            int endIdx = Math.min(totalItems, containerScroll + maxRows);
            for (int i = containerScroll; i < endIdx; i++) {
                int visRow = i - containerScroll;
                ItemType item = container.items.get(i);
                float ry = listTop - (visRow + 1) * rowH - visRow * rowGap;
                ItemRow row = new ItemRow(p.x + 12f, ry, p.width - 24f, rowH, DragSource.CONTAINER, i, item);
                itemRows.add(row);

                boolean isBeingDragged = draggingActive && dragSource == DragSource.CONTAINER && dragIndex == i;
                boolean hovered = row.rect.contains(mx, my);

                Color fill = isBeingDragged ? new Color(0.10f, 0.12f, 0.16f, 0.45f)
                        : hovered ? new Color(0.20f, 0.28f, 0.36f, 0.95f)
                        : new Color(0.13f, 0.16f, 0.21f, 0.88f);
                Color rowBorder = hovered ? new Color(0.52f, 0.74f, 0.92f, 0.85f) : new Color(0.24f, 0.28f, 0.34f, 0.55f);
                ui.drawRoundedRect(batch, row.rect.x, row.rect.y, row.rect.width, row.rect.height, fill, rowBorder);

                float textAlpha = isBeingDragged ? 0.35f : 1f;
                Color catCol = getCategoryColor(item.category);
                ui.boldFont.setColor(catCol.r, catCol.g, catCol.b, textAlpha);
                ui.boldFont.draw(batch, getTag(item.category), row.rect.x + 10f, row.rect.y + 26f);

                ui.boldFont.setColor(0.92f, 0.93f, 0.92f, textAlpha);
                ui.boldFont.draw(batch, item.displayName, row.rect.x + 62f, row.rect.y + 29f);

                ui.smallFont.setColor(0.78f, 0.80f, 0.84f, textAlpha);
                ui.smallFont.draw(batch, String.format("%.1f", item.weight), row.rect.x + row.rect.width - 34f, row.rect.y + 29f);

                ui.smallFont.setColor(0.68f, 0.74f, 0.80f, textAlpha);
                ui.smallFont.draw(batch, item.description, row.rect.x + 62f, row.rect.y + 13f);
            }
        }

        // Bottom Take All & Close buttons
        takeAllRect.set(p.x + 12f, p.y + 12f, (p.width - 32f) * 0.62f, 34f);
        boolean taHover = takeAllRect.contains(mx, my);
        ui.drawRoundedRect(batch, takeAllRect.x, takeAllRect.y, takeAllRect.width, takeAllRect.height,
                taHover ? new Color(0.24f, 0.50f, 0.38f, 0.96f) : new Color(0.17f, 0.38f, 0.29f, 0.92f),
                new Color(0.42f, 0.72f, 0.56f, 0.80f));
        ui.boldFont.setColor(Color.WHITE);
        ui.boldFont.draw(batch, "Take All  [F]", takeAllRect.x + 54f, takeAllRect.y + 22f);

        closeRect.set(p.x + 20f + (p.width - 32f) * 0.62f, p.y + 12f, (p.width - 32f) * 0.38f, 34f);
        boolean clHover = closeRect.contains(mx, my);
        ui.drawRoundedRect(batch, closeRect.x, closeRect.y, closeRect.width, closeRect.height,
                clHover ? new Color(0.36f, 0.22f, 0.22f, 0.96f) : new Color(0.24f, 0.17f, 0.18f, 0.92f),
                new Color(0.56f, 0.36f, 0.36f, 0.80f));
        ui.boldFont.setColor(Color.WHITE);
        ui.boldFont.draw(batch, "Close", closeRect.x + 38f, closeRect.y + 22f);
    }

    private String getTag(ItemType.Category cat) {
        switch (cat) {
            case WEAPON: return "WPN";
            case FOOD: return "FOOD";
            case WATER: return "H2O";
            case MEDICAL: return "MED";
            case GEAR: return "GEAR";
            default: return "MISC";
        }
    }

    private Color getCategoryColor(ItemType.Category cat) {
        switch (cat) {
            case WEAPON: return new Color(0.96f, 0.76f, 0.38f, 1f);
            case FOOD: return new Color(0.58f, 0.88f, 0.46f, 1f);
            case WATER: return new Color(0.44f, 0.78f, 0.98f, 1f);
            case MEDICAL: return new Color(0.96f, 0.44f, 0.44f, 1f);
            case GEAR: return new Color(0.84f, 0.62f, 0.96f, 1f);
            default: return new Color(0.74f, 0.76f, 0.78f, 1f);
        }
    }

    @Override
    public void dispose() {
        batch.dispose();
    }
}
