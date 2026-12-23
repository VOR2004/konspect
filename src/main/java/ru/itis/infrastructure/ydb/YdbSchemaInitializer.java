package ru.itis.infrastructure.ydb;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import tech.ydb.auth.TokenAuthProvider;
import tech.ydb.core.Result;
import tech.ydb.core.Status;
import tech.ydb.core.StatusCode;
import tech.ydb.core.UnexpectedResultException;
import tech.ydb.core.grpc.GrpcTransport;
import tech.ydb.table.Session;
import tech.ydb.table.TableClient;
import tech.ydb.table.description.TableColumn;
import tech.ydb.table.description.TableDescription;
import tech.ydb.table.settings.DescribeTableSettings;
import tech.ydb.table.settings.ExecuteSchemeQuerySettings;
import tech.ydb.table.values.PrimitiveType;
import tech.ydb.table.values.Type;

/** Создаёт и проверяет схему перед развёртыванием, повторяя только безопасные временные ошибки. */
public final class YdbSchemaInitializer {
    private static final Duration BUDGET = Duration.ofMinutes(5);
    private static final long CALL_NANOS = Duration.ofSeconds(15).toNanos();

    private YdbSchemaInitializer() { }

    public static void main(String[] args) {
        try {
            Schema schema = new Gson().fromJson(required("YDB_SCHEMA"), Schema.class);
            schema.validate();
            long deadline = System.nanoTime() + BUDGET.toNanos();
            try (var transport = GrpcTransport.forConnectionString(required("YDB_CONNECTION_STRING"))
                    .withAuthProvider(new TokenAuthProvider(required("YC_TOKEN")))
                    .withDiscoveryTimeout(Duration.ofSeconds(10))
                    .withChannelShutdownTimeout(Duration.ofSeconds(1)).build();
                 var client = TableClient.newClient(transport).build()) {
                initialize(client, transport.getDatabase(), schema, deadline, System::nanoTime,
                        nanos -> TimeUnit.NANOSECONDS.sleep(nanos));
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            System.err.println("Инициализация YDB прервана.");
            System.exit(1);
        } catch (RuntimeException exception) {
            System.err.println(exception instanceof SchemaInitializationException
                    ? exception.getMessage() : SchemaInitializationException.unexpected().getMessage());
            System.exit(1);
        }
    }

    static void initialize(TableClient client, String database, Schema schema, long deadline,
                           LongSupplier clock, Sleeper sleeper) throws InterruptedException {
        for (var table : new TreeMap<>(schema.tables()).entrySet()) {
            String name = schema.prefix() + "-" + table.getKey();
            String path = database + "/" + name;
            long delay = Duration.ofSeconds(2).toNanos();
            int attempt = 0;
            while (true) {
                Duration timeout = remaining(deadline, clock);
                try (Session session = value(await(client.createSession(timeout), timeout))) {
                    String query = schema.createQuery(path, table.getValue());
                    Status created = await(session.executeSchemeQuery(query,
                            new ExecuteSchemeQuerySettings().setTimeout(remaining(deadline, clock))),
                            remaining(deadline, clock));
                    if (!created.isSuccess() && created.getCode() != StatusCode.ALREADY_EXISTS) {
                        throw SchemaInitializationException.operation(created);
                    }
                    TableDescription actual = value(await(session.describeTable(path,
                            new DescribeTableSettings().setTimeout(remaining(deadline, clock))),
                            remaining(deadline, clock)));
                    schema.verify(name, table.getValue(), actual);
                    System.out.println("YDB: таблица " + name + " создана и проверена.");
                    break;
                } catch (SchemaInitializationException exception) {
                    if (!exception.retryable()) { throw exception; }
                    long pause = Math.min(delay, remaining(deadline, clock).toNanos());
                    System.out.println("YDB: " + name + ", попытка " + (++attempt)
                            + ", код " + exception.code().name() + "; повтор через "
                            + TimeUnit.NANOSECONDS.toSeconds(pause) + " с.");
                    sleeper.sleep(pause);
                    delay = Math.min(delay * 2, Duration.ofSeconds(10).toNanos());
                }
            }
        }
    }

    private static Duration remaining(long deadline, LongSupplier clock) {
        long nanos = deadline - clock.getAsLong();
        if (nanos <= 0) { throw SchemaInitializationException.expired(); }
        return Duration.ofNanos(Math.min(nanos, CALL_NANOS));
    }

    private static <T> T await(CompletableFuture<T> future, Duration timeout) throws InterruptedException {
        try {
            return future.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException exception) {
            future.cancel(true);
            throw SchemaInitializationException.operation(StatusCode.CLIENT_DEADLINE_EXCEEDED);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            while (cause instanceof CompletionException && cause.getCause() != null) { cause = cause.getCause(); }
            if (cause instanceof UnexpectedResultException failure) {
                throw SchemaInitializationException.operation(failure.getStatus());
            }
            throw SchemaInitializationException.unexpected();
        }
    }

    private static <T> T value(Result<T> result) {
        if (!result.isSuccess()) { throw SchemaInitializationException.operation(result.getStatus()); }
        return result.getValue();
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) { throw SchemaInitializationException.configuration(); }
        return value;
    }

    @FunctionalInterface
    interface Sleeper { void sleep(long nanos) throws InterruptedException; }

    record Schema(String prefix, Map<String, Map<String, String>> tables, Set<String> nullable_columns) {
        void validate() {
            if (prefix == null || !prefix.matches("[a-z][a-z0-9-]{1,39}")
                    || tables == null || tables.isEmpty() || nullable_columns == null) {
                throw SchemaInitializationException.configuration();
            }
            tables.forEach((name, columns) -> {
                if (!identifier(name) || columns == null || !"Utf8".equals(columns.get("id"))
                        || nullable_columns.contains("id")) { throw SchemaInitializationException.configuration(); }
                columns.forEach((column, type) -> {
                    if (!identifier(column)) { throw SchemaInitializationException.configuration(); }
                    primitive(type);
                });
            });
        }

        String createQuery(String path, Map<String, String> columns) {
            String declarations = new TreeMap<>(columns).entrySet().stream()
                    .map(column -> "`" + column.getKey() + "` " + column.getValue()
                            + (nullable_columns.contains(column.getKey()) ? "" : " NOT NULL"))
                    .collect(Collectors.joining(", "));
            return "CREATE TABLE IF NOT EXISTS `" + path + "` (" + declarations + ", PRIMARY KEY (`id`));";
        }

        void verify(String name, Map<String, String> columns, TableDescription actual) {
            Map<String, Type> expected = new HashMap<>();
            columns.forEach((column, type) -> {
                Type value = primitive(type);
                expected.put(column, nullable_columns.contains(column) ? value.makeOptional() : value);
            });
            Map<String, Type> received = actual.getColumns().stream()
                    .collect(Collectors.toMap(TableColumn::getName, TableColumn::getType));
            if (!actual.getPrimaryKeys().equals(List.of("id")) || !expected.equals(received)) {
                throw SchemaInitializationException.mismatch(name);
            }
        }

        private static boolean identifier(String value) { return value != null && value.matches("[a-z][a-z0-9_]*"); }

        private static PrimitiveType primitive(String type) {
            if ("Utf8".equals(type)) { return PrimitiveType.Text; }
            if ("Int64".equals(type)) { return PrimitiveType.Int64; }
            throw SchemaInitializationException.configuration();
        }
    }
}
