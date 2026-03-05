package dev.n1xend.dailyquests.exception;

public final class DatabaseException extends PluginException {
  public DatabaseException(String message) {
    super(message);
  }

  public DatabaseException(String message, Throwable cause) {
    super(message, cause);
  }
}
