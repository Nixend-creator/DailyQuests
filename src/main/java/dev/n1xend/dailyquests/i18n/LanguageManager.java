package dev.n1xend.dailyquests.i18n;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/**
 * Locale manager — loads lang/ru.yml, lang/en.yml.
 *
 * <p>Placeholders: пары ключ-значение — "key1","val1","key2","val2",... Lang files use {key} syntax
 * which is replaced via simple string substitution BEFORE MiniMessage parsing (avoids MiniMessage
 * tag conflicts).
 */
public class LanguageManager {

  private static final Set<String> SUPPORTED = Set.of("en", "ru");
  private static final MiniMessage MM = MiniMessage.miniMessage();

  private final Plugin plugin;
  private final Map<String, YamlConfiguration> configs = new HashMap<>();
  private String defaultLocale = "en";

  public LanguageManager(Plugin plugin) {
    this.plugin = plugin;
  }

  public void loadAll() {
    configs.clear();
    for (String locale : SUPPORTED) {
      configs.put(locale, loadLang(locale));
    }
    defaultLocale = plugin.getConfig().getString("language", "en");
    if (!SUPPORTED.contains(defaultLocale)) defaultLocale = "en";
    plugin
        .getLogger()
        .info("[Lang] Loaded locales: " + configs.keySet() + ", default=" + defaultLocale);
  }

  private YamlConfiguration loadLang(String locale) {
    File file = new File(plugin.getDataFolder(), "lang/" + locale + ".yml");
    if (!file.exists()) {
      if (!file.getParentFile().mkdirs() && !file.getParentFile().exists()) {
        plugin.getLogger().warning("[Lang] Could not create lang directory");
      }
      try (InputStream is = plugin.getResource("lang/" + locale + ".yml")) {
        if (is != null) Files.copy(is, file.toPath());
      } catch (java.io.IOException e) {
        plugin.getLogger().warning("[Lang] extract failed: " + e.getMessage());
      }
    }
    return YamlConfiguration.loadConfiguration(file);
  }

  // ── Public API ────────────────────────────────────────────────────────────

  /** Получить Component по ключу с дефолтной локалью + плейсхолдеры. */
  public Component component(String key, String... ph) {
    return resolve(defaultLocale, key, ph);
  }

  /** Component с явной локалью. */
  public Component componentLocale(String locale, String key, String... ph) {
    return resolve(locale, key, ph);
  }

  /** Component с префиксом плагина. */
  public Component prefixed(String key, String... ph) {
    return component("general.prefix").append(component(key, ph));
  }

  /** Отправить с префиксом. */
  public void send(CommandSender sender, String key, String... ph) {
    sender.sendMessage(prefixed(key, ph));
  }

  /** Отправить без префикса. */
  public void sendRaw(CommandSender sender, String key, String... ph) {
    sender.sendMessage(component(key, ph));
  }

  public String getDefaultLocale() {
    return defaultLocale;
  }

  /**
   * Get raw (MiniMessage) string from lang file without substitution. Used for building lore lines
   * in ItemBuilder.
   */
  public String raw(String key) {
    return getRaw(defaultLocale, key);
  }

  // ── Internals ─────────────────────────────────────────────────────────────

  private Component resolve(String locale, String key, String[] ph) {
    String raw = getRaw(locale, key);
    // Replace {key} placeholders via simple string substitution
    // This works regardless of MiniMessage tag parsing order
    if (ph != null && ph.length >= 2) {
      for (int i = 0; i + 1 < ph.length; i += 2) {
        raw = raw.replace("{" + ph[i] + "}", ph[i + 1]);
      }
    }
    return MM.deserialize(raw);
  }

  private String getRaw(String locale, String key) {
    YamlConfiguration cfg = configs.getOrDefault(locale, configs.get("en"));
    String val = cfg != null ? cfg.getString(key) : null;
    if (val == null) {
      YamlConfiguration en = configs.get("en");
      val = en != null ? en.getString(key) : null;
    }
    return val != null ? val : "<red>[missing: " + key + "]</red>";
  }
}
