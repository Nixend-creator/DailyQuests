package dev.n1xend.dailyquests.config;

import dev.n1xend.dailyquests.quest.QuestDefinition;
import dev.n1xend.dailyquests.quest.QuestPeriod;
import dev.n1xend.dailyquests.streak.StreakMilestone;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/**
 * Loads config.yml + quests.yml and exposes typed objects. Supports hot-reload: reload() re-parses
 * both files, keeps DB pool intact.
 *
 * <p>NOTE: Bukkit's YamlConfiguration.getList() returns List<Map<String,Object>>, NOT
 * List<ConfigurationSection>. We use getMapList() + wrap each map in a MemoryConfiguration section
 * so existing load() methods work unchanged.
 */
public final class ConfigManager {

  private final Plugin plugin;
  private ConfigRoot root;
  private Map<String, QuestDefinition> questDefs = new HashMap<>();
  private List<StreakMilestone> milestones = new ArrayList<>();

  public ConfigManager(Plugin plugin) {
    this.plugin = plugin;
  }

  public void loadAndValidate() {
    plugin.saveDefaultConfig();
    plugin.reloadConfig();
    root = ConfigRoot.load(plugin.getConfig());
    loadQuests();
  }

  public void reload() {
    plugin.reloadConfig();
    this.root = ConfigRoot.load(plugin.getConfig());
    loadQuests();
  }

  private void loadQuests() {
    File f = new File(plugin.getDataFolder(), "quests.yml");
    if (!f.exists()) plugin.saveResource("quests.yml", false);
    YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);

    Map<String, QuestDefinition> defs = new HashMap<>();
    List<StreakMilestone> miles = new ArrayList<>();

    loadPeriod(cfg, "daily", QuestPeriod.DAILY, defs);
    loadPeriod(cfg, "weekly", QuestPeriod.WEEKLY, defs);

    // getMapList() correctly returns List<Map<String,Object>> for YAML lists
    for (Map<?, ?> raw : cfg.getMapList("streak-milestones")) {
      try {
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) raw;
        miles.add(StreakMilestone.load(mapToSection(map)));
      } catch (Exception e) {
        plugin.getLogger().warning("[Config] Bad milestone: " + e.getMessage());
      }
    }

    this.questDefs = Map.copyOf(defs);
    this.milestones = List.copyOf(miles);
    plugin
        .getLogger()
        .info("[Config] " + defs.size() + " quests, " + miles.size() + " milestones.");
  }

  private void loadPeriod(
      YamlConfiguration cfg, String key, QuestPeriod period, Map<String, QuestDefinition> target) {
    for (Map<?, ?> raw : cfg.getMapList(key)) {
      try {
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) raw;
        QuestDefinition def = QuestDefinition.load(mapToSection(map), period);
        target.put(def.id(), def);
      } catch (Exception e) {
        plugin.getLogger().warning("[Config] Bad quest in '" + key + "': " + e.getMessage());
      }
    }
  }

  /**
   * Wrap a raw Map<String,Object> in a MemoryConfiguration so it can be passed to methods expecting
   * a ConfigurationSection. Nested Map values are stored directly — Bukkit's MemorySection.set()
   * automatically creates child ConfigurationSections for Map values.
   */
  @SuppressWarnings("unchecked")
  private static org.bukkit.configuration.ConfigurationSection mapToSection(
      Map<String, Object> map) {
    MemoryConfiguration mem = new MemoryConfiguration();
    setAll(mem, map);
    return mem;
  }

  @SuppressWarnings("unchecked")
  private static void setAll(
      org.bukkit.configuration.ConfigurationSection section, Map<String, Object> map) {
    for (Map.Entry<String, Object> e : map.entrySet()) {
      Object val = e.getValue();
      if (val instanceof Map<?, ?> nested) {
        // Create a child section and recurse so getConfigurationSection() works
        org.bukkit.configuration.ConfigurationSection child = section.createSection(e.getKey());
        setAll(child, (Map<String, Object>) nested);
      } else {
        section.set(e.getKey(), val);
      }
    }
  }

  public ConfigRoot getRoot() {
    return root;
  }

  public Map<String, QuestDefinition> getQuestDefinitions() {
    return questDefs;
  }

  public List<StreakMilestone> getStreakMilestones() {
    return milestones;
  }
}
