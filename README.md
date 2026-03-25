# ActiveMQ Scheduled Message Purger

Small CLI utility that sends the `REMOVEALL` scheduler management command to an ActiveMQ Classic broker.

## Build

```bash
./gradlew clean test fatJar
```

Runnable jar output:

- `build/libs/scheduled-devourer-1.0-SNAPSHOT-all.jar`

## Usage

```
Usage:
  java -jar scheduled-devourer-1.0-SNAPSHOT-all.jar --broker-url <tcp://host:61616> [options]

Options:
  --broker-url <url>      ActiveMQ broker URL (required)
  --user <username>       Broker username
  --password <password>   Broker password
  --password-env <name>   Read password from environment variable
  --min-delay <duration>  Only remove messages whose remaining delivery delay exceeds
                          this value. Accepts: 1234 (ms), 30s, 5m, 2h, 1d
  --dry-run               Print action without sending purge command
  --help, -h              Show this help
```

Remove all scheduled messages:

```bash
java -jar build/libs/scheduled-devourer-1.0-SNAPSHOT-all.jar \
  --broker-url tcp://localhost:61616
```

Remove only messages with a remaining delivery delay longer than a given threshold:

```bash
java -jar build/libs/scheduled-devourer-1.0-SNAPSHOT-all.jar \
  --broker-url tcp://localhost:61616 \
  --min-delay 1h
```

Optional auth:

```bash
java -jar build/libs/scheduled-devourer-1.0-SNAPSHOT-all.jar \
  --broker-url tcp://localhost:61616 \
  --user admin \
  --password-env ACTIVEMQ_PASSWORD
```

Dry run (no purge command sent):

```bash
java -jar build/libs/scheduled-devourer-1.0-SNAPSHOT-all.jar \
  --broker-url tcp://localhost:61616 \
  --dry-run
```

## Notes

- This targets **ActiveMQ Classic** scheduler management destination.
- Ensure broker scheduler support is enabled (`schedulerSupport=true`) on your broker.
- Run against non-production first to validate connectivity and credentials.
- Use an ActiveMQ Classic OpenWire URL (`tcp://`, `ssl://`, `vm://`, or `failover:(...)`).
- If you see `cannot send, channel has already failed`, verify protocol/credentials and inspect the full exception chain printed by the CLI.


