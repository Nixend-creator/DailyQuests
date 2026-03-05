package dev.n1xend.dailyquests.gui;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;

/** Global GUI click router. Registered on open(), removed on close(). */
public final class GuiListener implements Listener {
  private static final Map<Inventory, AbstractGui> OPEN = new ConcurrentHashMap<>();

  static void register(Inventory inv, AbstractGui gui) {
    OPEN.put(inv, gui);
  }

  @EventHandler
  public void onClick(InventoryClickEvent e) {
    AbstractGui g = OPEN.get(e.getInventory());
    if (g != null) g.handleClick(e);
  }

  @EventHandler
  public void onClose(InventoryCloseEvent e) {
    OPEN.remove(e.getInventory());
  }
}
