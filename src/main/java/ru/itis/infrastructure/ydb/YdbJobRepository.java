package ru.itis.infrastructure.ydb;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ru.itis.config.AppConfig;
import ru.itis.config.ConfigurationException;
import ru.itis.job.model.Job;
import ru.itis.job.model.JobEvent;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.model.WorkClaim;
import ru.itis.job.pipeline.ProcessingPolicy;
import ru.itis.job.port.JobRepository;
import ru.itis.support.Messages;

import tech.ydb.auth.AuthProvider;
import tech.ydb.auth.TokenAuthProvider;
import tech.ydb.auth.iam.CloudAuthHelper;
import tech.ydb.core.grpc.GrpcTransport;
import tech.ydb.table.SessionRetryContext;
import tech.ydb.table.TableClient;
import tech.ydb.table.query.DataQueryResult;
import tech.ydb.table.query.Params;
import tech.ydb.table.transaction.TxControl;
import tech.ydb.table.values.PrimitiveValue;

/** Реализует хранилище задач и транзакционные переходы этапов в YDB. */
public final class YdbJobRepository implements JobRepository {
    private static final int PAGE_SIZE = 500;
    private final GrpcTransport transport;
    private final TableClient client;
    private final SessionRetryContext retry;
    private final String jobsTable;
    private final String outboxTable;
    private final String processingTable;
    private final YdbStageStore stages;

    public YdbJobRepository(String connectionString, String token, String prefix) {
        this(connectionString, new TokenAuthProvider(token), prefix);
    }

    public static YdbJobRepository fromConfig(AppConfig config) {
        AuthProvider auth = switch (config.get("YDB_AUTH_MODE", "token")) {
            case "metadata" -> CloudAuthHelper.getMetadataAuthProvider();
            case "token" -> new TokenAuthProvider(config.require("YC_TOKEN"));
            default -> throw ConfigurationException.authMode();
        };
        return new YdbJobRepository(config.require("YDB_CONNECTION_STRING"), auth, config.require("RESOURCE_PREFIX"));
    }

    private YdbJobRepository(String connectionString, AuthProvider auth, String prefix) {
        if (!prefix.matches("[a-z][a-z0-9-]{1,39}")) {
            throw ConfigurationException.tablePrefix();
        }
        transport = GrpcTransport.forConnectionString(connectionString)
                .withAuthProvider(auth).build();
        client = TableClient.newClient(transport).build();
        retry = SessionRetryContext.create(client).build();
        jobsTable = "`" + transport.getDatabase() + "/" + prefix + "-jobs`";
        outboxTable = "`" + transport.getDatabase() + "/" + prefix + "-outbox`";
        processingTable = "`" + transport.getDatabase() + "/" + prefix + "-processing`";
        stages = new YdbStageStore(new YdbTransactions(retry), jobsTable, processingTable, outboxTable);
    }

    @Override
    public void save(Job job) {
        execute(YdbQueries.SAVE.formatted(jobsTable, outboxTable), Params.of(
                "$id", PrimitiveValue.newText(job.id().toString()),
                "$created", PrimitiveValue.newInt64(job.createdAt().toEpochMilli()),
                "$title", PrimitiveValue.newText(job.title()), "$url", PrimitiveValue.newText(job.videoUrl())));
    }

    private String snapshot() {
        return YdbQueries.SNAPSHOT.formatted(jobsTable, processingTable);
    }

    @Override
    public List<Job> findAllNewestFirst() {
        List<Job> jobs = new ArrayList<>();
        long before = Long.MAX_VALUE;
        String lastId = "";
        while (true) {
            String query = YdbQueries.LIST_JOBS.formatted(snapshot(), PAGE_SIZE);
            var rows = execute(query, Params.of("$before", PrimitiveValue.newInt64(before),
                    "$last_id", PrimitiveValue.newText(lastId))).getResultSet(0);
            int count = 0;
            while (rows.next()) { jobs.add(YdbRows.job(rows)); count++; }
            if (count < PAGE_SIZE) { return List.copyOf(jobs); }
            before = jobs.getLast().createdAt().toEpochMilli();
            lastId = jobs.getLast().id().toString();
        }
    }

    @Override
    public Optional<Job> findById(UUID id) {
        var rows = execute(YdbQueries.FIND_JOB.formatted(snapshot()),
                Params.of("$id", PrimitiveValue.newText(id.toString()))).getResultSet(0);
        return rows.next() ? Optional.of(YdbRows.job(rows)) : Optional.empty();
    }

    @Override
    public List<JobEvent> findPendingEvents(int limit, Instant now) {
        checkLimit(limit);
        var rows = execute(YdbQueries.PENDING_EVENTS.formatted(outboxTable, limit), Params.of("$now", PrimitiveValue.newInt64(now.toEpochMilli())))
                .getResultSet(0);
        List<JobEvent> events = new ArrayList<>();
        while (rows.next()) {
            events.add(new JobEvent(UUID.fromString(rows.getColumn("id").getText()),
                    UUID.fromString(rows.getColumn("job_id").getText()),
                    Instant.ofEpochMilli(rows.getColumn("created_at").getInt64()),
                    Stage.valueOf(rows.getColumn("stage").getText()), rows.getColumn("revision").getInt64(),
                    Instant.ofEpochMilli(rows.getColumn("available_at").getInt64())));
        }
        return events;
    }

    @Override
    public void markPublished(UUID id) {
        execute(YdbQueries.MARK_PUBLISHED.formatted(outboxTable),
                Params.of("$id", PrimitiveValue.newText(id.toString())));
    }

    @Override
    public WorkClaim claim(JobEvent event, UUID token, Instant now, Instant until) {
        return stages.claim(event, token, now, until);
    }

    @Override
    public void advance(WorkClaim claim, Transition result, Instant now) {
        stages.advance(claim, result, now);
    }

    @Override
    public void expire(Instant now) {
        execute(YdbQueries.EXPIRE.formatted(snapshot(), processingTable, jobsTable), Params.of(
                "$timeout_error", PrimitiveValue.newText(Messages.get("job.timeout")),
                "$before", PrimitiveValue.newInt64(now.minus(ProcessingPolicy.JOB_TIMEOUT).toEpochMilli()),
                "$now", PrimitiveValue.newInt64(now.toEpochMilli()), "$next", PrimitiveValue.newInt64(now.plus(ProcessingPolicy.CLEANUP_DELAY).toEpochMilli())));
    }

    @Override
    public void recoverDue(Instant now, int limit) {
        checkLimit(limit);
        execute(YdbQueries.RECOVER_DUE.formatted(snapshot(), outboxTable, limit), Params.of("$now", PrimitiveValue.newInt64(now.toEpochMilli())));
    }

    private static void checkLimit(int limit) {
        if (limit < 1 || limit > PAGE_SIZE) { throw new IllegalArgumentException(Messages.get("ydb.page.invalid")); }
    }

    private DataQueryResult execute(String query, Params params) {
        return retry.supplyResult(session -> session.executeDataQuery(query,
                TxControl.serializableRw().setCommitTx(true), params)).join().getValue();
    }
    @Override
    public void close() { client.close(); transport.close(); }
}
