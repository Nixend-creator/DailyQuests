package dev.n1xend.dailyquests.service;

import dev.n1xend.dailyquests.quest.Reward;
import java.util.logging.Logger;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Выдача наград игроку. Vault — soft depend, работает без него.
 *
 * <p>[!] Все методы должны вызываться с main thread (Bukkit inventory API).
 */
@SuppressWarnings("deprecation") // Vault Economy API is deprecated but still the standard
public class RewardService {

  private final Logger logger;
  private Economy economy; // null если Vault не установлен

  public RewardService(Logger logger) {
    this.logger = logger;
  }

  /** Подключиться к Vault Economy. Вызывать после загрузки всех плагинов. */
  public void hookVault() {
    if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
      logger.info("[Rewards] Vault not found — money rewards disabled");
      return;
    }
    RegisteredServiceProvider<Economy> rsp =
        Bukkit.getServicesManager().getRegistration(Economy.class);
    if (rsp != null) {
      economy = rsp.getProvider();
      logger.info("[Rewards] Vault Economy hooked: " + economy.getName());
    } else {
      logger.warning("[Rewards] Vault found but no Economy provider registered");
    }
  }

  /**
   * Выдать награду игроку.
   *
   * <p>[!] Вызывать ТОЛЬКО с main thread.
   */
  public void give(Player player, Reward reward) {
    if (reward == null || reward.equals(Reward.EMPTY)) return;

    if (reward.hasExp()) {
      player.giveExp(reward.exp());
    }

    if (reward.hasMoney()) {
      if (economy != null) {
        economy.depositPlayer(player, reward.money());
      } else {
        logger.fine("[Rewards] Skipping money reward — no Vault economy");
      }
    }

    if (reward.hasItems()) {
      for (Reward.RewardItem ri : reward.items()) {
        ItemStack stack = new ItemStack(ri.material(), ri.amount());
        player
            .getInventory()
            .addItem(stack)
            .values()
            .forEach(
                overflow -> player.getWorld().dropItemNaturally(player.getLocation(), overflow));
      }
    }

    if (reward.hasCommands()) {
      String name = player.getName();
      for (String cmd : reward.commands()) {
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("{player}", name));
      }
    }
  }

  public boolean isVaultAvailable() {
    return economy != null;
  }
}
