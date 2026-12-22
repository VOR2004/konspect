package ru.itis.infrastructure.ydb;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import tech.ydb.common.transaction.TxMode;
import tech.ydb.core.Result;
import tech.ydb.table.SessionRetryContext;
import tech.ydb.table.transaction.TableTransaction;

/** Выполняет чтение и запись одной Serializable-транзакцией и повторяет её целиком при конфликте. */
final class YdbTransactions {
    private final SessionRetryContext retry;

    YdbTransactions(SessionRetryContext retry) { this.retry = retry; }

    <T> T run(Function<TableTransaction, CompletableFuture<Result<T>>> work) {
        return retry.supplyResult(session -> {
            TableTransaction transaction = session.createNewTransaction(TxMode.SERIALIZABLE_RW);
            CompletableFuture<Result<T>> attempt;
            try {
                attempt = work.apply(transaction).thenCompose(result -> {
                    if (!result.isSuccess()) { return CompletableFuture.completedFuture(result); }
                    return transaction.commit().thenApply(status ->
                            status.isSuccess() ? result : Result.<T>fail(status));
                });
            } catch (RuntimeException exception) {
                attempt = CompletableFuture.failedFuture(exception);
            }
            return finish(transaction, attempt);
        }).join().getValue();
    }

    private static <T> CompletableFuture<Result<T>> finish(
            TableTransaction transaction, CompletableFuture<Result<T>> attempt) {
        return attempt.handle((result, exception) -> {
            CompletableFuture<?> cleanup = transaction.isActive()
                    ? transaction.rollback().handle((status, failure) -> null)
                    : CompletableFuture.completedFuture(null);
            return cleanup.thenCompose(ignored -> exception == null
                    ? CompletableFuture.completedFuture(result)
                    : CompletableFuture.<Result<T>>failedFuture(exception));
        }).thenCompose(Function.identity());
    }
}
