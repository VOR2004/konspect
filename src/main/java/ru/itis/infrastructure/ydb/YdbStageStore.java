package ru.itis.infrastructure.ydb;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobEvent;
import ru.itis.job.model.JobStatus;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.model.WorkClaim;

import tech.ydb.core.Result;
import tech.ydb.table.query.Params;
import tech.ydb.table.values.PrimitiveValue;

/** Атомарный захват и завершение этапа: чтение и запись параметров выполняются в одной транзакции. */
final class YdbStageStore {
    private final YdbTransactions transactions;
    private final String readSnapshot;
    private final String readOwner;
    private final String writeClaim;
    private final String writeTransition;

    YdbStageStore(YdbTransactions transactions, String jobs, String processing, String outbox) {
        this.transactions = transactions;
        readSnapshot = YdbQueries.FIND_JOB.formatted(YdbQueries.SNAPSHOT.formatted(jobs, processing));
        readOwner = YdbQueries.READ_OWNER.formatted(processing);
        writeClaim = YdbQueries.CLAIM.formatted(processing, jobs);
        writeTransition = YdbQueries.ADVANCE.formatted(processing, jobs, outbox);
    }

    WorkClaim claim(JobEvent event, UUID token, Instant now, Instant until) {
        return transactions.run(transaction -> transaction.executeDataQuery(readSnapshot, id(event.jobId()))
                .thenCompose(Result.compose(result -> {
                    var rows = result.getResultSet(0);
                    if (!rows.next()) { return completed(new WorkClaim(WorkClaim.State.OBSOLETE, null, event, token, null, 0)); }
                    Job job = YdbRows.job(rows);
                    if (rows.getColumn("revision").getInt64() != event.version() || job.stage() != event.stage()
                            || job.stage() == Stage.DONE || (job.terminal() && job.stage() != Stage.CLEANUP)) {
                        return completed(new WorkClaim(WorkClaim.State.OBSOLETE, job, event, token, null, 0));
                    }
                    if (rows.getColumn("lease_until").getInt64() > now.toEpochMilli()
                            || rows.getColumn("next_at").getInt64() > now.toEpochMilli()) {
                        return completed(new WorkClaim(WorkClaim.State.BUSY, job, event, token, null, 0));
                    }
                    int attempt = Math.toIntExact(rows.getColumn("attempts").getInt64() + 1);
                    String json = rows.getColumn("state_json").getText();
                    JobStatus status = job.terminal() ? job.status() : JobStatus.PROCESSING;
                    var params = id(job.id())
                            .put("$token", PrimitiveValue.newText(token.toString()))
                            .put("$until", PrimitiveValue.newInt64(until.toEpochMilli()))
                            .put("$attempts", PrimitiveValue.newInt64(attempt))
                            .put("$video", PrimitiveValue.newText(job.videoKey()))
                            .put("$error", PrimitiveValue.newText(job.error()))
                            .put("$stage", PrimitiveValue.newText(job.stage().name()))
                            .put("$revision", PrimitiveValue.newInt64(event.version()))
                            .put("$json", PrimitiveValue.newText(json))
                            .put("$event", PrimitiveValue.newText(rows.getColumn("event_id").getText()))
                            .put("$next", PrimitiveValue.newInt64(rows.getColumn("next_at").getInt64()))
                            .put("$pdf", PrimitiveValue.newText(job.pdfKey()))
                            .put("$status", PrimitiveValue.newText(status.name()));
                    Job claimed = new Job(job.id(), job.createdAt(), job.title(), job.videoUrl(), status,
                            job.error(), job.videoKey(), job.pdfKey(), job.stage());
                    WorkClaim claim = new WorkClaim(WorkClaim.State.CLAIMED, claimed, event, token, Progress.fromJson(json), attempt);
                    return transaction.executeDataQuery(writeClaim, params).thenApply(written -> written.map(ignored -> claim));
                })));
    }

    void advance(WorkClaim claim, Transition result, Instant now) {
        transactions.run(transaction -> transaction.executeDataQuery(readOwner, id(claim.job().id()))
                .thenCompose(Result.compose(owner -> {
                    var rows = owner.getResultSet(0);
                    if (!rows.next() || !rows.getColumn("lease_token").getText().equals(claim.token().toString())
                            || rows.getColumn("revision").getInt64() != claim.event().version()) {
                        return YdbStageStore.<Void>completed(null);
                    }
                    long finished = result.finishedAt() > 0 ? result.finishedAt() : rows.getColumn("finished_at").getInt64();
                    var params = id(claim.job().id())
                            .put("$revision", PrimitiveValue.newInt64(claim.event().version() + 1))
                            .put("$stage", PrimitiveValue.newText(result.stage().name()))
                            .put("$json", PrimitiveValue.newText(result.progress().toJson()))
                            .put("$video", PrimitiveValue.newText(result.videoKey()))
                            .put("$pdf", PrimitiveValue.newText(result.pdfKey()))
                            .put("$error", PrimitiveValue.newText(result.error()))
                            .put("$status", PrimitiveValue.newText(result.status().name()))
                            .put("$event", PrimitiveValue.newText(UUID.randomUUID().toString()))
                            .put("$now", PrimitiveValue.newInt64(now.toEpochMilli()))
                            .put("$next", PrimitiveValue.newInt64(result.nextAt().toEpochMilli()))
                            .put("$attempts", PrimitiveValue.newInt64(result.attempts()))
                            .put("$finished", PrimitiveValue.newInt64(finished));
                    return transaction.executeDataQuery(writeTransition, params)
                            .thenApply(written -> written.<Void>map(ignored -> null));
                })));
    }

    private static Params id(UUID value) {
        return Params.create().put("$id", PrimitiveValue.newText(value.toString()));
    }

    private static <T> CompletableFuture<Result<T>> completed(T value) {
        return CompletableFuture.completedFuture(Result.success(value));
    }
}
