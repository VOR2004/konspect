package ru.itis.infrastructure.ydb;

import java.time.Instant;
import java.util.UUID;

import ru.itis.job.model.Job;
import ru.itis.job.model.JobStatus;
import ru.itis.job.model.Stage;
import tech.ydb.table.result.ResultSetReader;

/** Преобразует строку снимка YDB в публичное состояние задачи. */
final class YdbRows {
    private YdbRows() { }

    static Job job(ResultSetReader rows) {
        return new Job(UUID.fromString(rows.getColumn("id").getText()),
                Instant.ofEpochMilli(rows.getColumn("created_at").getInt64()),
                rows.getColumn("title").getText(), rows.getColumn("video_url").getText(),
                JobStatus.valueOf(rows.getColumn("status").getText()), rows.getColumn("error").getText(),
                rows.getColumn("video_key").getText(), rows.getColumn("pdf_key").getText(),
                Stage.valueOf(rows.getColumn("stage").getText()));
    }
}
