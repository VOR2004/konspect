package ru.itis.job.pipeline.stage;

import java.io.IOException;

import ru.itis.job.exception.InvalidVideoException;
import ru.itis.job.model.Job;
import ru.itis.job.model.Progress;
import ru.itis.job.model.Stage;
import ru.itis.job.model.Transition;
import ru.itis.job.pipeline.StageContext;
import ru.itis.job.pipeline.StageHandler;
import ru.itis.job.port.VideoLoader;

/** Проверяет публичную ссылку и сохраняет исходное видео. */
public final class VideoDownloadStage implements StageHandler {
    private final VideoLoader video;

    public VideoDownloadStage(VideoLoader video) {
        this.video = video;
    }

    @Override
    public Stage stage() { return Stage.VALIDATE; }

    @Override
    public Transition handle(StageContext context) throws IOException, InvalidVideoException {
        Job job = context.job();
        Progress progress = context.progress();
        String attempt = context.attemptPrefix();
        if (job.videoKey().isEmpty()) {
            progress.videoKey = attempt + "source.mp4";
            video.load(job.videoUrl(), progress.videoKey);
        } else {
            progress.videoKey = job.videoKey();
        }
        return context.processing(Stage.PROBE, context.now());
    }
}
