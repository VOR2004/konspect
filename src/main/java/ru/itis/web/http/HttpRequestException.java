package ru.itis.web.http;

import ru.itis.support.Messages;

/** Ожидаемая ошибка запроса с HTTP-статусом и безопасным сообщением для пользователя. */
public final class HttpRequestException extends RuntimeException {
    private final int status;

    private HttpRequestException(int status, String messageKey) {
        super(Messages.get(messageKey));
        this.status = status;
    }

    public int status() { return status; }

    public static HttpRequestException unsupportedForm() { return new HttpRequestException(415, "web.form.type"); }
    public static HttpRequestException formTooLarge() { return new HttpRequestException(413, "web.form.large"); }
    public static HttpRequestException invalidForm() { return new HttpRequestException(400, "web.form.invalid"); }
    public static HttpRequestException jobNotFound() { return new HttpRequestException(404, "web.job.missing"); }
    public static HttpRequestException pdfNotReady() { return new HttpRequestException(409, "web.pdf.pending"); }
}
