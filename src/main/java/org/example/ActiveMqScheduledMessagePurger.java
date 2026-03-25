package org.example;

import javax.jms.Connection;
import javax.jms.Destination;
import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageProducer;
import javax.jms.Session;
import org.apache.activemq.ActiveMQConnectionFactory;
import org.apache.activemq.ScheduledMessage;

public final class ActiveMqScheduledMessagePurger {

  /**
   * Removes all scheduled messages from the broker.
   */
  public void removeAll(ScheduledPurgeCli.CliOptions options) throws JMSException {
    doRemove(options, null);
  }

  /**
   * Removes only the scheduled messages whose remaining delivery delay exceeds
   * {@code options.minDelayMs()} milliseconds from now.
   *
   * <p>Internally this sets {@code AMQ_SCHEDULER_ACTION_START_TIME} to
   * {@code now + minDelayMs + 1} (strictly greater-than semantics) and
   * {@code AMQ_SCHEDULER_ACTION_END_TIME} to {@link Long#MAX_VALUE} so that
   * every message scheduled beyond the threshold is covered.
   */
  public void removeWithMinDelay(ScheduledPurgeCli.CliOptions options) throws JMSException {
    long startTimeMs = System.currentTimeMillis() + options.minDelayMs() + 1L;
    doRemove(options, startTimeMs);
  }

  private void doRemove(ScheduledPurgeCli.CliOptions options, Long startTimeMs) throws JMSException {
    ActiveMQConnectionFactory connectionFactory;
    if (options.user() == null || options.user().isBlank()) {
      connectionFactory = new ActiveMQConnectionFactory(options.brokerUrl());
    } else {
      connectionFactory = new ActiveMQConnectionFactory(options.user(), options.password(), options.brokerUrl());
    }

    Connection connection = null;
    Session session = null;
    MessageProducer producer = null;
    try {
      connection = connectionFactory.createConnection();
      connection.start();

      session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
      Destination managementDestination =
          session.createQueue(ScheduledMessage.AMQ_SCHEDULER_MANAGEMENT_DESTINATION);

      producer = session.createProducer(managementDestination);
      Message removeAllMessage = session.createMessage();
      removeAllMessage.setStringProperty(
          ScheduledMessage.AMQ_SCHEDULER_ACTION,
          ScheduledMessage.AMQ_SCHEDULER_ACTION_REMOVEALL);

      if (startTimeMs != null) {
        // Both START_TIME and END_TIME must be present for the broker to apply the range filter.
        removeAllMessage.setLongProperty(
            ScheduledMessage.AMQ_SCHEDULER_ACTION_START_TIME, startTimeMs);
        removeAllMessage.setLongProperty(
            ScheduledMessage.AMQ_SCHEDULER_ACTION_END_TIME, Long.MAX_VALUE);
      }

      producer.send(removeAllMessage);
    } catch (JMSException e) {
      Throwable linked = e.getLinkedException();
      if (linked != null && linked != e.getCause()) {
        e.initCause(linked);
      }
      throw e;
    } finally {
      closeQuietly(producer);
      closeQuietly(session);
      closeQuietly(connection);
    }
  }

  private static void closeQuietly(AutoCloseable closeable) {
    if (closeable == null) {
      return;
    }
    try {
      closeable.close();
    } catch (Exception ignored) {
      // Best-effort cleanup for JMS resources.
    }
  }
}

