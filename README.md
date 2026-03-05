# DailyQuests

**Daily & Weekly quests с системой Streak для Paper 1.21+**

[![Paper](https://img.shields.io/badge/Paper-1.21.11-blue)](https://papermc.io)
[![Java](https://img.shields.io/badge/Java-21-orange)](https://adoptium.net)
[![License](https://img.shields.io/badge/License-MIT-green)](LICENSE)

---

## Возможности

| Функция | Описание |
|---|---|
| Квесты | KILL, MINE, PLACE, CRAFT, WALK — ежедневные и еженедельные |
| Streak | Серия входов с milestones и наградами |
| GUI | `/dq` — наглядный инвентарь с прогрессом |
| Награды | Деньги (Vault), опыт, предметы |
| БД | SQLite (по умолчанию) или MySQL |
| Локализация | Все названия блоков/мобов на русском, `lang/ru.yml` — полный перевод UI |
| Мягкие зависимости | PlaceholderAPI, Vault, LuckPerms |

---

## Установка

1. Скопируйте `DailyQuests-X.X.X.jar` в папку `plugins/`
2. Перезапустите сервер
3. Настройте `plugins/DailyQuests/config.yml` и `quests.yml`
4. `/dq reload` для применения изменений без рестарта

---

## Команды

| Команда | Разрешение | Описание |
|---|---|---|
| `/dq` | `dq.use` | Открыть GUI квестов |
| `/dq claim [id]` | `dq.use` | Забрать награду |
| `/dq streak` | `dq.use` | Посмотреть streak |
| `/dq reload` | `dq.admin` | Перезагрузить конфиг |
| `/dq reset <player>` | `dq.admin` | Сбросить прогресс игрока |

---

## PlaceholderAPI

| Плейсхолдер | Значение |
|---|---|
| `%dq_streak%` | Текущая серия |
| `%dq_streak_longest%` | Рекордная серия |
| `%dq_quests_done%` | Выполнено квестов сегодня |
| `%dq_quests_total%` | Всего активных квестов |

---

## Конфигурация `quests.yml`

```yaml
daily:
  - id: kill_zombie_10
    type: KILL
    target: ZOMBIE
    amount: 10
    difficulty: EASY
    reward:
      money: 100
      exp: 50

weekly:
  - id: mine_diamond_20
    type: MINE
    target: DIAMOND_ORE
    amount: 20
    difficulty: HARD
    reward:
      money: 500
      exp: 200
```

---

## Требования

- Paper / Purpur **1.21.4+**
- Java **21+**
- (опционально) PlaceholderAPI, Vault, LuckPerms

---

## Сборка

```bash
./gradlew shadowJar
# JAR в build/libs/DailyQuests-dev.jar
```

Для релизной версии:
```bash
./gradlew -PpluginVersion=1.0.0 shadowJar
```

---

## Автор

**n1xend** — [GitHub](https://github.com/Nixend-creator)
