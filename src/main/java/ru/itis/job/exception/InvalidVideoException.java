package ru.itis.job.exception;

import ru.itis.support.Messages;

/** Отклоняет некорректную ссылку или неподходящий файл при фоновой проверке видео. */
public final class InvalidVideoException extends Exception {
    public InvalidVideoException(String message) { super(message); }

    public static InvalidVideoException notMp4() { return new InvalidVideoException(Messages.get("disk.format.invalid")); }
    public static InvalidVideoException emptyFile() { return new InvalidVideoException(Messages.get("disk.file.empty")); }
    public static InvalidVideoException fileTooLarge() { return new InvalidVideoException(Messages.get("disk.file.large")); }
    public static InvalidVideoException unavailable() { return new InvalidVideoException(Messages.get("disk.file.unavailable")); }
    public static InvalidVideoException invalidLink() { return new InvalidVideoException(Messages.get("disk.link.invalid")); }
}
