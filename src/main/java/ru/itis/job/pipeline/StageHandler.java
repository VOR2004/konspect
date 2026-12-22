package ru.itis.job.pipeline;

import java.io.IOException;

import ru.itis.job.exception.InvalidVideoException;
import ru.itis.job.exception.JobFailure;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;

/** Выполняет один сохраняемый этап и возвращает переход к следующему вызову worker. */
public interface StageHandler {
    Stage stage();

    Transition handle(StageContext context) throws IOException, JobFailure, InvalidVideoException;
}
