# Hookline Kafka lab

Run from the project root with Java 25 and Docker. This lab only prints records.
It leaves `POST /events`, PostgreSQL and customer webhooks alone.

```bash
docker compose -f labs/m3/compose.yaml up -d --wait kafka
mvn -pl kafka-lab package
```

The build runs `GroupOffsetsTest` against a separate Testcontainers broker.
The manual experiment uses the disposable broker on `localhost:9092`. Keep it
running between batches. The counts below assume a fresh topic.

Define this helper in the Bash terminal you'll use to inspect the broker.

```bash
hookline_kafka_tool() {
  local tool=$1
  shift
  docker compose -f labs/m3/compose.yaml exec -T kafka \
    "/opt/kafka/bin/kafka-${tool}.sh" --bootstrap-server localhost:9092 "$@"
}
```

## Reproduce the group ID mix-up

On a fresh broker, create a separate one-partition topic and publish one record.

```bash
hookline_kafka_tool topics --create --topic hookline-lab-mixup --partitions 1 --replication-factor 1
printf '%s\n' 'evt-100 for sub-01' | hookline_kafka_tool console-producer --topic hookline-lab-mixup

hookline_read_one() {
  hookline_kafka_tool console-consumer --topic hookline-lab-mixup --group "$1" \
    --from-beginning --max-messages 1 --timeout-ms "$2"
}
hookline_read_one lab-shared 15000
hookline_kafka_tool consumer-groups --describe --group lab-shared
hookline_read_one lab-shared 8000
hookline_read_one lab-independent 15000
```

The first reader commits offset 1. The second reader in `lab-shared` should time
out with zero messages because the group's saved position takes precedence over
`--from-beginning`. The independent group should read the original record.

## Run the experiment

Use the **Kafka ·** configurations in IntelliJ or run the JAR with these arguments.
Keep workers in separate terminals. Each publisher exits after six acknowledgements.

```bash
java -jar kafka-lab/target/kafka-lab-0.0.1-SNAPSHOT.jar --spring.profiles.active=publish --lab.batch=A
java -jar kafka-lab/target/kafka-lab-0.0.1-SNAPSHOT.jar --spring.profiles.active=worker --lab.worker=D1 --lab.group=lab-delivery
java -jar kafka-lab/target/kafka-lab-0.0.1-SNAPSHOT.jar --spring.profiles.active=worker --lab.worker=D2 --lab.group=lab-delivery
java -jar kafka-lab/target/kafka-lab-0.0.1-SNAPSHOT.jar --spring.profiles.active=worker --lab.worker=Q1 --lab.group=lab-audit
```

1. Publish A before starting any workers. Start D1 and wait for six reads and a committed offset of 2 on each partition.
2. Start D2. It shares D1's saved positions. Wait for the three partitions to split between them. Start Q1 and check that its independent group reads all six A records.
3. Publish B once by changing `--lab.batch=A` to `--lab.batch=B`. D1 and D2 share six reads. Q1 gets six. Wait for both groups to commit offset 4 on each partition.
4. Stop D2 and verify D1 owns all three partitions. Stop D1. Leave Q1 running and publish C once with `--lab.batch=C`.
5. After Q1 catches up, delivery has lag 2 per partition, 6 total. Restart D1 with `lab-delivery`. Only C should appear, at offsets 4 and 5 on each partition.

## Inspect the broker

Use the Bash helper above to check partition ownership and group progress.

```bash
hookline_kafka_tool topics --describe --topic hookline-lab-delivery
hookline_kafka_tool consumer-groups --describe --group lab-delivery --members --verbose
hookline_kafka_tool consumer-groups --describe --group lab-delivery
hookline_kafka_tool consumer-groups --describe --group lab-audit
```

The committed offset is the next position to read. A new group starts at the
earliest retained record. Zero lag here means the logging worker caught up.
The single broker holds one copy of each partition.

Stop all workers before removing the broker. This discards the lab records and group offsets.

```bash
docker compose -f labs/m3/compose.yaml down
```
