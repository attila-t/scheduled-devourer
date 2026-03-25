package org.example;

import java.util.Objects;

public final class ScheduledPurgeCli {

  private ScheduledPurgeCli() {
  }

  public static void main(String[] args) {
    CliOptions options;
    try {
      options = CliOptions.parse(args);
    } catch (IllegalArgumentException e) {
      System.err.println("Argument error: " + e.getMessage());
      CliOptions.printUsage();
      System.exit(2);
      return;
    }

    if (options.help()) {
      CliOptions.printUsage();
      return;
    }

    if (options.dryRun()) {
      if (options.minDelayMs() != null) {
        System.out.println("DRY RUN: would remove scheduled messages with remaining delay > "
            + options.minDelayMs() + " ms from " + options.brokerUrl());
      } else {
        System.out.println("DRY RUN: would remove all scheduled messages from " + options.brokerUrl());
      }
      return;
    }

    try {
      ActiveMqScheduledMessagePurger purger = new ActiveMqScheduledMessagePurger();
      if (options.minDelayMs() != null) {
        purger.removeWithMinDelay(options);
        System.out.println("Scheduled messages with remaining delay > " + options.minDelayMs()
            + " ms purge command sent successfully.");
      } else {
        purger.removeAll(options);
        System.out.println("Scheduled messages purge command sent successfully.");
      }
    } catch (Exception e) {
      System.err.println("Failed to purge scheduled messages.");
      printExceptionChain(e);
      System.exit(1);
    }
  }

  private static void printExceptionChain(Throwable throwable) {
    int depth = 0;
    Throwable current = throwable;
    while (current != null && depth < 8) {
      String message = current.getMessage();
      System.err.println("  " + current.getClass().getName() + ": " + (message == null ? "<no message>" : message));
      current = current.getCause();
      depth++;
    }
  }

  static final class CliOptions {
    private final String brokerUrl;
    private final String user;
    private final String password;
    private final boolean dryRun;
    private final boolean help;
    private final Long minDelayMs;

    private CliOptions(String brokerUrl, String user, String password, boolean dryRun, boolean help, Long minDelayMs) {
      this.brokerUrl = brokerUrl;
      this.user = user;
      this.password = password;
      this.dryRun = dryRun;
      this.help = help;
      this.minDelayMs = minDelayMs;
    }

    static CliOptions parse(String[] args) {
      String brokerUrl = null;
      String user = null;
      String password = null;
      boolean dryRun = false;
      boolean help = false;
      Long minDelayMs = null;

      for (int i = 0; i < args.length; i++) {
        String arg = args[i];
        switch (arg) {
          case "--broker-url":
            brokerUrl = requireValue(args, ++i, arg);
            break;
          case "--user":
            user = requireValue(args, ++i, arg);
            break;
          case "--password":
            password = requireValue(args, ++i, arg);
            break;
          case "--password-env":
            String envKey = requireValue(args, ++i, arg);
            password = readPasswordFromEnv(envKey);
            break;
          case "--min-delay":
            minDelayMs = parseDurationMs(requireValue(args, ++i, arg));
            break;
          case "--dry-run":
            dryRun = true;
            break;
          case "--help":
          case "-h":
            help = true;
            break;
          default:
            throw new IllegalArgumentException("Unknown argument: " + arg);
        }
      }

      if (!help && (brokerUrl == null || brokerUrl.isBlank())) {
        throw new IllegalArgumentException("--broker-url is required");
      }

      if (!help) {
        validateBrokerUrl(brokerUrl);
        validateCredentialPair(user, password);
      }

      return new CliOptions(brokerUrl, user, password, dryRun, help, minDelayMs);
    }

    private static void validateBrokerUrl(String brokerUrl) {
      String normalized = brokerUrl.toLowerCase();
      boolean isSupported =
          normalized.startsWith("tcp://")
              || normalized.startsWith("ssl://")
              || normalized.startsWith("vm://")
              || normalized.startsWith("failover:(tcp://")
              || normalized.startsWith("failover:(ssl://")
              || normalized.startsWith("failover:(vm://");
      if (!isSupported) {
        throw new IllegalArgumentException(
            "Unsupported broker URL for ActiveMQ Classic OpenWire client: " + brokerUrl
                + " (use tcp://, ssl://, vm://, or failover:(...))");
      }
    }

    private static void validateCredentialPair(String user, String password) {
      boolean userProvided = user != null && !user.isBlank();
      boolean passwordProvided = password != null && !password.isBlank();
      if (userProvided != passwordProvided) {
        throw new IllegalArgumentException("Provide both --user and --password/--password-env together");
      }
    }

    private static String requireValue(String[] args, int index, String flag) {
      if (index >= args.length) {
        throw new IllegalArgumentException("Missing value for " + flag);
      }
      return args[index];
    }

    private static String readPasswordFromEnv(String envKey) {
      String value = System.getenv(envKey);
      if (value == null) {
        throw new IllegalArgumentException("Environment variable not found: " + envKey);
      }
      return value;
    }

    /**
     * Parses a human-readable duration string into milliseconds.
     *
     * <p>Supported formats:
     * <ul>
     *   <li>{@code 1234}   — plain integer, interpreted as milliseconds</li>
     *   <li>{@code 1234ms} — milliseconds</li>
     *   <li>{@code 30s}    — seconds</li>
     *   <li>{@code 5m}     — minutes</li>
     *   <li>{@code 2h}     — hours</li>
     *   <li>{@code 1d}     — days</li>
     * </ul>
     */
    static long parseDurationMs(String value) {
      if (value == null || value.isBlank()) {
        throw new IllegalArgumentException("Duration value is empty");
      }
      String v = value.trim().toLowerCase();
      try {
        if (v.endsWith("ms")) {
          long ms = Long.parseLong(v.substring(0, v.length() - 2));
          return validateNonNegativeDuration(ms, value);
        } else if (v.endsWith("s")) {
          long ms = Long.parseLong(v.substring(0, v.length() - 1)) * 1_000L;
          return validateNonNegativeDuration(ms, value);
        } else if (v.endsWith("m")) {
          long ms = Long.parseLong(v.substring(0, v.length() - 1)) * 60_000L;
          return validateNonNegativeDuration(ms, value);
        } else if (v.endsWith("h")) {
          long ms = Long.parseLong(v.substring(0, v.length() - 1)) * 3_600_000L;
          return validateNonNegativeDuration(ms, value);
        } else if (v.endsWith("d")) {
          long ms = Long.parseLong(v.substring(0, v.length() - 1)) * 86_400_000L;
          return validateNonNegativeDuration(ms, value);
        } else {
          long ms = Long.parseLong(v);
          return validateNonNegativeDuration(ms, value);
        }
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException(
            "Invalid duration: '" + value + "'. Expected a number (ms) or a value with a unit suffix: ms, s, m, h, d");
      }
    }

    private static long validateNonNegativeDuration(long ms, String raw) {
      if (ms < 0) {
        throw new IllegalArgumentException("Duration must not be negative: '" + raw + "'");
      }
      return ms;
    }

    static void printUsage() {
      System.out.println("Usage:");
      System.out.println("  java -jar scheduled-devourer-1.0-SNAPSHOT-all.jar --broker-url <tcp://host:61616> [options]");
      System.out.println();
      System.out.println("Options:");
      System.out.println("  --broker-url <url>      ActiveMQ broker URL (required)");
      System.out.println("  --user <username>       Broker username");
      System.out.println("  --password <password>   Broker password");
      System.out.println("  --password-env <name>   Read password from environment variable");
      System.out.println("  --min-delay <duration>  Only remove messages whose remaining delivery delay exceeds");
      System.out.println("                          this value. Accepts: 1234 (ms), 30s, 5m, 2h, 1d");
      System.out.println("  --dry-run               Print action without sending purge command");
      System.out.println("  --help, -h              Show this help");
    }

    String brokerUrl() {
      return brokerUrl;
    }

    String user() {
      return user;
    }

    String password() {
      return password;
    }

    boolean dryRun() {
      return dryRun;
    }

    boolean help() {
      return help;
    }

    Long minDelayMs() {
      return minDelayMs;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) {
        return true;
      }
      if (!(o instanceof CliOptions that)) {
        return false;
      }
      return dryRun == that.dryRun
          && help == that.help
          && Objects.equals(brokerUrl, that.brokerUrl)
          && Objects.equals(user, that.user)
          && Objects.equals(password, that.password)
          && Objects.equals(minDelayMs, that.minDelayMs);
    }

    @Override
    public int hashCode() {
      return Objects.hash(brokerUrl, user, password, dryRun, help, minDelayMs);
    }
  }
}

