package dev.n1xend.dailyquests.i18n;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * CI-тест: ключи en.yml и ru.yml должны полностью совпадать (стандарт §7, §33).
 *
 * <p>При добавлении ключа в один файл — обязательно добавить в оба. Тест красный = PR не мёрджится.
 */
class LangKeysConsistencyTest {

  @Test
  void allLangKeysExistInBothLocales() {
    Set<String> enKeys = loadLeafKeys("en");
    Set<String> ruKeys = loadLeafKeys("ru");

    Set<String> missingInRu = new HashSet<>(enKeys);
    missingInRu.removeAll(ruKeys);

    Set<String> missingInEn = new HashSet<>(ruKeys);
    missingInEn.removeAll(enKeys);

    assertTrue(
        missingInRu.isEmpty(), "Keys present in en.yml but MISSING in ru.yml: " + missingInRu);

    assertTrue(
        missingInEn.isEmpty(), "Keys present in ru.yml but MISSING in en.yml: " + missingInEn);
  }

  @SuppressWarnings("unchecked")
  private Set<String> loadLeafKeys(String locale) {
    String path = "/lang/" + locale + ".yml";
    try (InputStream is = getClass().getResourceAsStream(path)) {
      if (is == null) throw new IllegalStateException("Lang file not found: " + path);
      Map<String, Object> map = new Yaml().load(is);
      Set<String> keys = new HashSet<>();
      collectLeafKeys("", map, keys);
      return keys;
    } catch (IOException e) {
      throw new RuntimeException("Failed to load lang file: " + path, e);
    }
  }

  @SuppressWarnings("unchecked")
  private void collectLeafKeys(String prefix, Map<String, Object> map, Set<String> keys) {
    for (Map.Entry<String, Object> entry : map.entrySet()) {
      String fullKey = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
      if (entry.getValue() instanceof Map<?, ?> nested) {
        collectLeafKeys(fullKey, (Map<String, Object>) nested, keys);
      } else {
        keys.add(fullKey);
      }
    }
  }
}
