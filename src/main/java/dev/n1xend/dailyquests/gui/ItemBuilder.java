package dev.n1xend.dailyquests.gui;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ItemBuilder {
  private static final MiniMessage MM = MiniMessage.miniMessage();
  private final ItemStack item;
  private final ItemMeta meta;

  public ItemBuilder(Material m) {
    item = new ItemStack(m);
    meta = item.getItemMeta();
  }

  public ItemBuilder(ItemStack base) {
    item = base.clone();
    meta = item.getItemMeta();
  }

  public ItemBuilder name(String mm) {
    meta.displayName(MM.deserialize("<!italic>" + mm));
    return this;
  }

  public ItemBuilder name(Component c) {
    meta.displayName(c);
    return this;
  }

  public ItemBuilder lore(String... lines) {
    List<Component> l = new ArrayList<>();
    for (String s : lines) l.add(MM.deserialize("<!italic>" + s));
    meta.lore(l);
    return this;
  }

  /** Установить lore напрямую из Component списка (для TranslatableComponent). */
  public ItemBuilder loreComponents(java.util.List<Component> lines) {
    meta.lore(lines);
    return this;
  }

  public ItemBuilder appendLore(String s) {
    List<Component> existing = meta.lore();
    List<Component> l = existing != null ? new ArrayList<>(existing) : new ArrayList<>();
    l.add(MM.deserialize("<!italic><gray>" + s));
    meta.lore(l);
    return this;
  }

  public ItemBuilder amount(int a) {
    item.setAmount(a);
    return this;
  }

  public ItemBuilder glint() {
    meta.addEnchant(Enchantment.UNBREAKING, 1, true);
    meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
    return this;
  }

  public ItemBuilder hideAll() {
    meta.addItemFlags(ItemFlag.values());
    return this;
  }

  public ItemStack build() {
    item.setItemMeta(meta);
    return item;
  }

  public static ItemStack filler() {
    return new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
  }

  public static ItemStack separator() {
    return new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(" ").build();
  }
}
