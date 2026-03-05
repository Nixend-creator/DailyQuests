package dev.n1xend.dailyquests.exception;

/**
 * Корневое исключение плагина.
 *
 * <p>Иерархия:
 *
 * <pre>
 * PluginException (sealed)
 * ├── DatabaseException  — ошибки слоя данных
 * └── ConfigException    — ошибки конфигурации
 * </pre>
 *
 * <p>Используется для ожидаемых сбоев (БД недоступна, конфиг невалиден). Runtime-исключения (NPE и
 * т.д.) НЕ заворачиваются.
 */
public abstract sealed class PluginException extends RuntimeException
    permits DatabaseException, ConfigException {

  protected PluginException(String message) {
    super(message);
  }

  protected PluginException(String message, Throwable cause) {
    super(message, cause);
  }
}
