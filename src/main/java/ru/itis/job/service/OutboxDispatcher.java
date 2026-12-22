package ru.itis.job.service;

import ru.itis.job.model.JobEvent;
import ru.itis.job.port.JobPublisher;
import ru.itis.job.port.JobRepository;

/** Публикует готовые исходящие события, сохраняя возможность повторить отправку после сбоя. */
public final class OutboxDispatcher implements Runnable {
    private final JobRepository repository;
    private final JobPublisher publisher;
    private final java.time.Clock clock;

    public OutboxDispatcher(JobRepository repository, JobPublisher publisher) {
        this(repository, publisher, java.time.Clock.systemUTC());
    }

    public OutboxDispatcher(JobRepository repository, JobPublisher publisher, java.time.Clock clock) {
        this.clock = clock;
        this.repository = repository;
        this.publisher = publisher;
    }

    @Override
    public void run() {
        try {
            dispatchPending();
        } catch (RuntimeException exception) {
            // The event remains in YDB and is retried without exposing credentials from SDK errors.
            System.err.println("Не удалось отправить события в очередь. Отправка будет повторена.");
        }
    }

    public synchronized int dispatchPending() {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        int published = 0;
        for (JobEvent event : repository.findPendingEvents(50, clock.instant())) {
            if (System.nanoTime() >= deadline) {
                break;
            }
            publisher.publish(event);
            repository.markPublished(event.id());
            published++;
        }
        return published;
    }
}
