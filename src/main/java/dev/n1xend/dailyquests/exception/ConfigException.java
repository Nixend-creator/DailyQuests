package dev.n1xend.dailyquests.exception;

public final class ConfigException extends PluginException {
  private final String configKey;

  public ConfigException(String configKey, String message) {
    super("Config error in [" + configKey + "]: " + message);
    this.configKey = configKey;
  }

  public String configKey() {
    return configKey;
  }
}
