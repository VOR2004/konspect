package ru.itis.job.port;

import ru.itis.job.model.JobEvent;

@FunctionalInterface
/** Публикует событие следующего этапа в общую очередь. */
public interface JobPublisher extends AutoCloseable {
    void publish(JobEvent event);

    @Override
    default void close() {
    }
}
