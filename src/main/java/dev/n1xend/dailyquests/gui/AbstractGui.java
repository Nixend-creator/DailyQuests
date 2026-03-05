package dev.n1xend.dailyquests.gui;

import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

/** Base GUI class (Template Method). Subclasses implement populate(). */
public abstract class AbstractGui {
  protected final Inventory inv;
  protected final Map<Integer, GuiItem> slots = new HashMap<>();

  protected AbstractGui(Component title, int rows) {
    if (rows < 1 || rows > 6) throw new IllegalArgumentException("rows 1-6");
    inv = Bukkit.createInventory(null, rows * 9, title);
  }

  protected abstract void populate();

  protected void set(int s, GuiItem i) {
    slots.put(s, i);
    inv.setItem(s, i.item());
  }

  protected void fill(GuiItem i) {
    for (int s = 0; s < inv.getSize(); s++) if (inv.getItem(s) == null) set(s, i);
  }

  protected void fillRow(int row, GuiItem i) {
    int st = row * 9;
    for (int s = st; s < st + 9; s++) set(s, i);
  }

  protected void fillBorder(GuiItem i) {
    int sz = inv.getSize(), rows = sz / 9;
    for (int c = 0; c < 9; c++) {
      set(c, i);
      set(sz - 9 + c, i);
    }
    for (int r = 1; r < rows - 1; r++) {
      set(r * 9, i);
      set(r * 9 + 8, i);
    }
  }

  public void handleClick(InventoryClickEvent e) {
    e.setCancelled(true);
    GuiItem gi = slots.get(e.getSlot());
    if (gi != null && gi.hasClick()) gi.handleClick(e);
  }

  public void open(Player p) {
    populate();
    p.openInventory(inv);
    GuiListener.register(inv, this);
  }

  public void refresh() {
    slots.clear();
    inv.clear();
    populate();
  }

  public Inventory getInventory() {
    return inv;
  }
}
