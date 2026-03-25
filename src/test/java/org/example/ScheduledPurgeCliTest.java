package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScheduledPurgeCliTest {

  @Test
  void parseRequiresBrokerUrl() {
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> ScheduledPurgeCli.CliOptions.parse(new String[] {}));

    assertTrue(ex.getMessage().contains("--broker-url is required"));
  }

  @Test
  void parseAcceptsBasicArgs() {
    ScheduledPurgeCli.CliOptions options = ScheduledPurgeCli.CliOptions.parse(
        new String[] {"--broker-url", "tcp://localhost:61616", "--dry-run"});

    assertEquals("tcp://localhost:61616", options.brokerUrl());
    assertTrue(options.dryRun());
  }

  @Test
  void parseUnknownArgFails() {
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> ScheduledPurgeCli.CliOptions.parse(
            new String[] {"--broker-url", "tcp://localhost:61616", "--oops"}));

    assertTrue(ex.getMessage().contains("Unknown argument"));
  }

  @Test
  void parseRejectsUnsupportedBrokerProtocol() {
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> ScheduledPurgeCli.CliOptions.parse(
            new String[] {"--broker-url", "amqp://localhost:5672"}));

    assertTrue(ex.getMessage().contains("Unsupported broker URL"));
  }

  @Test
  void parseRequiresUserAndPasswordTogether() {
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> ScheduledPurgeCli.CliOptions.parse(
            new String[] {"--broker-url", "tcp://localhost:61616", "--user", "admin"}));

    assertTrue(ex.getMessage().contains("Provide both --user and --password/--password-env together"));
  }

  // --- --min-delay option ---

  @Test
  void minDelayIsNullWhenNotProvided() {
    ScheduledPurgeCli.CliOptions options = ScheduledPurgeCli.CliOptions.parse(
        new String[] {"--broker-url", "tcp://localhost:61616"});

    assertNull(options.minDelayMs());
  }

  @Test
  void minDelayParsesPlainMilliseconds() {
    ScheduledPurgeCli.CliOptions options = ScheduledPurgeCli.CliOptions.parse(
        new String[] {"--broker-url", "tcp://localhost:61616", "--min-delay", "5000"});

    assertEquals(5_000L, options.minDelayMs());
  }

  @Test
  void minDelayParsesMillisecondSuffix() {
    assertEquals(1500L, ScheduledPurgeCli.CliOptions.parseDurationMs("1500ms"));
  }

  @Test
  void minDelayParsesSeconds() {
    assertEquals(30_000L, ScheduledPurgeCli.CliOptions.parseDurationMs("30s"));
  }

  @Test
  void minDelayParsesMinutes() {
    assertEquals(300_000L, ScheduledPurgeCli.CliOptions.parseDurationMs("5m"));
  }

  @Test
  void minDelayParsesHours() {
    assertEquals(3_600_000L, ScheduledPurgeCli.CliOptions.parseDurationMs("1h"));
  }

  @Test
  void minDelayParsesDays() {
    assertEquals(86_400_000L, ScheduledPurgeCli.CliOptions.parseDurationMs("1d"));
  }

  @Test
  void minDelayRejectsNegativeDuration() {
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> ScheduledPurgeCli.CliOptions.parseDurationMs("-1s"));

    assertTrue(ex.getMessage().contains("negative"));
  }

  @Test
  void minDelayRejectsInvalidFormat() {
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> ScheduledPurgeCli.CliOptions.parseDurationMs("foobar"));

    assertTrue(ex.getMessage().contains("Invalid duration"));
  }

  @Test
  void minDelayRejectsEmptyString() {
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class,
        () -> ScheduledPurgeCli.CliOptions.parseDurationMs("  "));

    assertTrue(ex.getMessage().contains("empty"));
  }

  @Test
  void minDelayAcceptsZero() {
    assertEquals(0L, ScheduledPurgeCli.CliOptions.parseDurationMs("0"));
    assertEquals(0L, ScheduledPurgeCli.CliOptions.parseDurationMs("0ms"));
    assertEquals(0L, ScheduledPurgeCli.CliOptions.parseDurationMs("0s"));
  }
}

