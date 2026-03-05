package dev.n1xend.dailyquests.gui;

import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

public final class GuiItem {
  private final ItemStack item;
  private final Consumer<InventoryClickEvent> onClick;

  private GuiItem(ItemStack i, Consumer<InventoryClickEvent> c) {
    item = Objects.requireNonNull(i);
    onClick = c;
  }

  public static GuiItem of(ItemStack i) {
    return new GuiItem(i, null);
  }

  public static GuiItem of(ItemStack i, Consumer<InventoryClickEvent> c) {
    return new GuiItem(i, Objects.requireNonNull(c));
  }

  public static GuiItem ofPlayer(ItemStack i, Consumer<Player> c) {
    return new GuiItem(
        i,
        e -> {
          if (e.getWhoClicked() instanceof Player p) c.accept(p);
        });
  }

  public ItemStack item() {
    return item.clone();
  }

  public boolean hasClick() {
    return onClick != null;
  }

  public void handleClick(InventoryClickEvent e) {
    if (onClick != null) onClick.accept(e);
  }
}
