package ru.itis.job.exception;

import ru.itis.job.model.Stage;
import ru.itis.support.Messages;

/** Окончательная ошибка этапа с понятным русским сообщением для списка задач. */
public final class JobFailure extends Exception {
    public JobFailure(String message) { super(message); }

    public static JobFailure unknownDuration() { return new JobFailure(Messages.get("media.duration.unknown")); }
    public static JobFailure noSpeech() { return new JobFailure(Messages.get("speech.empty")); }
    public static JobFailure speechRejected() { return new JobFailure(Messages.get("speech.rejected")); }
    public static JobFailure recognitionFailed() { return new JobFailure(Messages.get("speech.failed")); }
    public static JobFailure summaryRefused() { return new JobFailure(Messages.get("summary.refused")); }
    public static JobFailure emptySummary() { return new JobFailure(Messages.get("summary.empty")); }
    public static JobFailure summaryRejected() { return new JobFailure(Messages.get("summary.rejected")); }
    public static JobFailure summaryTooLong() { return new JobFailure(Messages.get("summary.large")); }
    public static JobFailure unreadableVideo() { return new JobFailure(Messages.get("media.unreadable")); }
    public static JobFailure noVideoTrack() { return new JobFailure(Messages.get("media.video.missing")); }
    public static JobFailure noAudioTrack() { return new JobFailure(Messages.get("media.audio.missing")); }
    public static JobFailure invalidContainer() { return new JobFailure(Messages.get("media.container.invalid")); }
    public static JobFailure damagedVideo() { return new JobFailure(Messages.get("media.damaged")); }
    public static JobFailure invalidMediaInfo() { return new JobFailure(Messages.get("media.info.invalid")); }
    public static JobFailure attemptsExhausted(Stage stage) { return new JobFailure(Messages.get("job.stage.exhausted", stage.label())); }
    public static JobFailure stageFailed(Stage stage) { return new JobFailure(Messages.get("job.stage.failed", stage.label())); }
}
