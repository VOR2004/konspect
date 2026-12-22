package ru.itis.job.model;

import ru.itis.support.Messages;

/** Сохраняемые этапы пути от проверки видео до PDF и удаления временных файлов. */
public enum Stage {
    VALIDATE("stage.validate"), PROBE("stage.probe"),
    EXTRACT("stage.extract"), TRANSCRIBE("stage.transcribe"),
    POLL("stage.poll"), SUMMARIZE("stage.summarize"),
    MERGE("stage.merge"), PDF("stage.pdf"),
    CLEANUP("stage.cleanup"), DONE("stage.done");

    private final String label;
    Stage(String label) { this.label = label; }
    public String label() { return Messages.get(label); }
}
