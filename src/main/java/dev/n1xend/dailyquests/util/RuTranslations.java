package dev.n1xend.dailyquests.util;

import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/**
 * Единая карта русских переводов для материалов и мобов.
 *
 * <p>Используется везде где игроку показывается название блока/предмета/существа: ActionBar
 * прогресса, уведомление о выполнении, GUI, награды. Никаких английских слов в UI — всё здесь.
 */
public final class RuTranslations {

  private RuTranslations() {}

  // ── Материалы (цели квестов и предметы наград) ────────────────────────────

  public static String material(Material mat) {
    return switch (mat) {
        // ── Блоки — цели квестов ──────────────────────────────────────────
      case STONE -> "Камень";
      case COBBLESTONE -> "Булыжник";
      case DIRT -> "Земля";
      case GRASS_BLOCK -> "Дёрн";
      case SAND -> "Песок";
      case GRAVEL -> "Гравий";
      case DEEPSLATE -> "Глубинный сланец";
      case GLASS -> "Стекло";
      case TORCH -> "Факел";
      case STONE_BRICKS -> "Каменные кирпичи";
      case OAK_LOG -> "Дубовое бревно";
      case BIRCH_LOG -> "Берёзовое бревно";
      case SPRUCE_LOG -> "Еловое бревно";
      case JUNGLE_LOG -> "Тропическое бревно";
      case ACACIA_LOG -> "Акациевое бревно";
      case DARK_OAK_LOG -> "Бревно тёмного дуба";
      case MANGROVE_LOG -> "Мангровое бревно";
      case OAK_PLANKS -> "Дубовые доски";
      case BIRCH_PLANKS -> "Берёзовые доски";
      case SPRUCE_PLANKS -> "Еловые доски";
      case BRICKS -> "Кирпичи";
      case CRAFTING_TABLE -> "Верстак";
      case CHEST -> "Сундук";
        // ── Руды (цели квестов MINE) ──────────────────────────────────────
      case COAL_ORE -> "Угольная руда";
      case DEEPSLATE_COAL_ORE -> "Угольная руда (сланец)";
      case IRON_ORE -> "Железная руда";
      case DEEPSLATE_IRON_ORE -> "Железная руда (сланец)";
      case GOLD_ORE -> "Золотая руда";
      case DEEPSLATE_GOLD_ORE -> "Золотая руда (сланец)";
      case NETHER_GOLD_ORE -> "Рудное золото";
      case COPPER_ORE -> "Медная руда";
      case DEEPSLATE_COPPER_ORE -> "Медная руда (сланец)";
      case LAPIS_ORE -> "Руда лазурита";
      case DEEPSLATE_LAPIS_ORE -> "Руда лазурита (сланец)";
      case DIAMOND_ORE -> "Алмазная руда";
      case DEEPSLATE_DIAMOND_ORE -> "Алмазная руда (сланец)";
      case EMERALD_ORE -> "Изумрудная руда";
      case DEEPSLATE_EMERALD_ORE -> "Изумрудная руда (сланец)";
      case REDSTONE_ORE -> "Руда красного камня";
      case DEEPSLATE_REDSTONE_ORE -> "Руда красного камня (сланец)";
      case NETHER_QUARTZ_ORE -> "Кварцевая руда незера";
      case ANCIENT_DEBRIS -> "Древние обломки";
        // ── Инструменты и оружие (цели CRAFT) ────────────────────────────
      case WOODEN_PICKAXE -> "Деревянная кирка";
      case STONE_PICKAXE -> "Каменная кирка";
      case IRON_PICKAXE -> "Железная кирка";
      case DIAMOND_PICKAXE -> "Алмазная кирка";
      case IRON_SWORD -> "Железный меч";
      case DIAMOND_SWORD -> "Алмазный меч";
      case IRON_CHESTPLATE -> "Железный нагрудник";
      case DIAMOND_BOOTS -> "Алмазные ботинки";
      case LEATHER_BOOTS -> "Кожаные ботинки";
      case LEATHER_LEGGINGS -> "Кожаные поножи";
      case BOW -> "Лук";
        // ── Предметы (цели CRAFT и предметы наград) ──────────────────────
      case STICK -> "Палки";
      case BREAD -> "Хлеб";
      case ARROW -> "Стрела";
      case GOLD_INGOT -> "Золотой слиток";
      case IRON_INGOT -> "Железный слиток";
      case DIAMOND -> "Алмаз";
      case EMERALD -> "Изумруд";
      case COAL -> "Уголь";
      case LAPIS_LAZULI -> "Лазурит";
      case QUARTZ -> "Кварц";
      case COPPER_INGOT -> "Медный слиток";
      case NETHERITE_INGOT -> "Незеритовый слиток";
      case NETHERITE_SCRAP -> "Незеритовый лом";
      case RAW_GOLD -> "Сырое золото";
      case RAW_IRON -> "Сырое железо";
      case RAW_COPPER -> "Сырая медь";
      case BLAZE_ROD -> "Стержень пламенника";
      case ENDER_PEARL -> "Жемчуг края";
      case PRISMARINE_CRYSTALS -> "Кристаллы призмарина";
      case SHULKER_SHELL -> "Панцирь шалкера";
      case GOLDEN_APPLE -> "Золотое яблоко";
      case WITHER_SKELETON_SKULL -> "Череп иссушителя";
      case TOTEM_OF_UNDYING -> "Тотем бессмертия";
        // ── Fallback ──────────────────────────────────────────────────────
      default -> {
        String s = mat.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        yield Character.toUpperCase(s.charAt(0)) + s.substring(1);
      }
    };
  }

  // ── Мобы (цели квестов KILL) ──────────────────────────────────────────────

  public static String entity(EntityType et) {
    return switch (et) {
      case ZOMBIE -> "Зомби";
      case SKELETON -> "Скелетов";
      case SPIDER -> "Пауков";
      case CREEPER -> "Криперов";
      case DROWNED -> "Утопленников";
      case HUSK -> "Иссушённых";
      case STRAY -> "Бродяг";
      case CAVE_SPIDER -> "Пещерных пауков";
      case WITCH -> "Ведьм";
      case BLAZE -> "Пламенников";
      case ENDERMAN -> "Эндерменов";
      case PILLAGER -> "Грабителей";
      case VINDICATOR -> "Карателей";
      case PHANTOM -> "Фантомов";
      case PIGLIN_BRUTE -> "Оголтелых пиглинов";
      case WITHER_SKELETON -> "Иссушителей-скелетов";
      case GUARDIAN -> "Стражей";
      case ELDER_GUARDIAN -> "Старших стражей";
      case SHULKER -> "Шалкеров";
      case ENDER_DRAGON -> "Дракона Края";
      case WITHER -> "Иссушителя";
      case PIGLIN -> "Пиглинов";
      case HOGLIN -> "Хоглинов";
      case ZOGLIN -> "Зоглинов";
      default -> {
        String s = et.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        yield Character.toUpperCase(s.charAt(0)) + s.substring(1);
      }
    };
  }

  /**
   * Перевести строку-target из quests.yml (MATERIAL или ENTITY или ANY). Порядок: ANY → «любых»,
   * Material → material(), EntityType → entity(), иначе fallback.
   */
  public static String target(String raw) {
    if (raw == null || raw.isBlank() || "ANY".equalsIgnoreCase(raw)) return "любых";

    Material mat = Material.matchMaterial(raw);
    if (mat != null) return material(mat);

    try {
      EntityType et = EntityType.valueOf(raw.toUpperCase(Locale.ROOT));
      return entity(et);
    } catch (IllegalArgumentException ignored) {
    }

    // Fallback: SNAKE_CASE → Title case
    String s = raw.toLowerCase(Locale.ROOT).replace('_', ' ');
    return Character.toUpperCase(s.charAt(0)) + s.substring(1);
  }
}
