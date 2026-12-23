package ru.itis.infrastructure.ydb;

import tech.ydb.core.StatusCode;
import tech.ydb.core.Status;
import tech.ydb.core.UnexpectedResultException;

/** Диагностика инициализации схемы без вывода токенов и внутренних запросов SDK. */
final class SchemaInitializationException extends RuntimeException {
    private final StatusCode code;

    private SchemaInitializationException(String message, StatusCode code) {
        super(message);
        this.code = code;
    }

    static SchemaInitializationException configuration() {
        return new SchemaInitializationException("Некорректные настройки инициализации YDB.", null);
    }

    static SchemaInitializationException mismatch(String table) {
        return new SchemaInitializationException("Схема таблицы " + table + " не совпадает с Terraform; данные сохранены.", null);
    }

    static SchemaInitializationException operation(StatusCode code) {
        return new SchemaInitializationException("Не удалось инициализировать YDB: " + code.name(), code);
    }

    static SchemaInitializationException operation(Status status) {
        for (Throwable cause = status.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof UnexpectedResultException failure
                    && (failure.getStatus().getCode() == StatusCode.UNAUTHORIZED
                    || failure.getStatus().getCode() == StatusCode.CLIENT_UNAUTHENTICATED)) {
                return operation(failure.getStatus().getCode());
            }
            var code = io.grpc.Status.fromThrowable(cause).getCode();
            if (code == io.grpc.Status.Code.UNAUTHENTICATED || code == io.grpc.Status.Code.PERMISSION_DENIED) {
                return operation(StatusCode.UNAUTHORIZED);
            }
        }
        return operation(status.getCode());
    }

    static SchemaInitializationException expired() {
        return new SchemaInitializationException("Не удалось создать и проверить таблицы YDB за 5 минут.", null);
    }

    static SchemaInitializationException unexpected() {
        return new SchemaInitializationException("Непредвиденная ошибка инициализации YDB.", null);
    }

    boolean retryable() {
        return code != null && (code.isRetryable(true) || code == StatusCode.TIMEOUT
                || code == StatusCode.CLIENT_DISCOVERY_FAILED);
    }

    StatusCode code() { return code; }
}
