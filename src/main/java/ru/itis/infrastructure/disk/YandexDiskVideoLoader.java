package ru.itis.infrastructure.disk;

import java.io.FilterInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

import ru.itis.job.exception.InvalidVideoException;
import ru.itis.job.port.VideoLoader;
import ru.itis.job.port.VideoStorage;
import ru.itis.support.Messages;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Проверяет публичный MP4 через API Диска и безопасно передаёт его в хранилище. */
public final class YandexDiskVideoLoader implements VideoLoader {
    private static final Set<String> DISK_HOSTS = Set.of("disk.yandex.ru", "disk.yandex.com",
            "disk.yandex.com.tr", "disk.360.yandex.ru", "yadi.sk");
    private final URI api;
    private final VideoStorage storage;
    private final Predicate<URI> downloadAllowed;

    public YandexDiskVideoLoader(VideoStorage storage) {
        this(URI.create("https://cloud-api.yandex.net/v1/disk/public/resources"), storage, uri -> {
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443) && host != null
                    && (host.endsWith(".yandex.net") || host.endsWith(".yandex.ru"));
        });
    }

    YandexDiskVideoLoader(URI api, VideoStorage storage, Predicate<URI> downloadAllowed) {
        this.api = api;
        this.storage = storage;
        this.downloadAllowed = downloadAllowed;
    }

    @Override
    public void load(String publicUrl, String objectKey) throws IOException, InvalidVideoException {
        validatePublicUrl(publicUrl);
        long deadline = System.nanoTime() + Duration.ofSeconds(420).toNanos();
        PublicVideo source = resolveVideo(publicUrl);
        download(source, objectKey, deadline);
    }

    private PublicVideo resolveVideo(String publicUrl) throws IOException, InvalidVideoException {
        String query = "?public_key=" + URLEncoder.encode(publicUrl, StandardCharsets.UTF_8);
        JsonObject metadata = getJson(URI.create(api + query));
        if (!"file".equals(string(metadata, "type")) || !"video/mp4".equals(string(metadata, "mime_type"))) {
            throw InvalidVideoException.notMp4();
        }
        long size;
        try {
            size = metadata.get("size").getAsLong();
        } catch (RuntimeException exception) {
            throw new IOException(Messages.get("disk.size.missing"), exception);
        }
        if (size <= 0) {
            throw InvalidVideoException.emptyFile();
        }
        // Multipart upload has at most 10,000 parts; do not impose a lower arbitrary file limit.
        if (size > 10_000L * 8 * 1024 * 1024) {
            throw InvalidVideoException.fileTooLarge();
        }
        JsonObject link = getJson(URI.create(api + "/download" + query));
        URI download;
        try {
            download = URI.create(string(link, "href"));
        } catch (IllegalArgumentException exception) {
            throw new IOException(Messages.get("disk.address.invalid"), exception);
        }
        return new PublicVideo(download, size);
    }

    private void download(PublicVideo source, String objectKey, long deadline) throws IOException {
        URI download = source.url();
        for (int redirect = 0; redirect <= 5; redirect++) {
            if (!downloadAllowed.test(download)) {
                throw new IOException(Messages.get("disk.address.forbidden"));
            }
            HttpURLConnection connection = connect(download);
            try {
                int status = connection.getResponseCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) {
                        throw new IOException(Messages.get("disk.redirect.missing"));
                    }
                    download = download.resolve(location);
                    continue;
                }
                if (status != 200) {
                    throw new IOException(Messages.get("disk.download.http") + status);
                }
                try (var input = deadlineStream(connection, deadline)) {
                    storage.upload(objectKey, input, source.size(), deadline);
                }
                return;
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException(Messages.get("disk.redirect.limit"));
    }

    private static FilterInputStream deadlineStream(HttpURLConnection connection, long deadline) throws IOException {
        return new FilterInputStream(connection.getInputStream()) {
            @Override
            public int read(byte[] bytes, int offset, int length) throws IOException {
                checkDeadline();
                return super.read(bytes, offset, length);
            }

            @Override
            public int read() throws IOException {
                checkDeadline();
                return super.read();
            }

            private void checkDeadline() throws IOException {
                if (System.nanoTime() > deadline) { throw new IOException(Messages.get("disk.download.timeout")); }
            }
        };
    }

    /** Проверенный адрес скачивания и ожидаемый размер исходного файла. */
    private record PublicVideo(URI url, long size) { }

    private JsonObject getJson(URI uri) throws IOException, InvalidVideoException {
        HttpURLConnection connection = connect(uri);
        try {
            int status = connection.getResponseCode();
            if (status == 400 || status == 401 || status == 403 || status == 404 || status == 410) {
                throw InvalidVideoException.unavailable();
            }
            if (status != 200) {
                throw new IOException(Messages.get("disk.api.http") + status);
            }
            try (var body = connection.getInputStream()) {
                byte[] bytes = body.readNBytes(1024 * 1024 + 1);
                if (bytes.length > 1024 * 1024) {
                    throw new IOException(Messages.get("disk.response.large"));
                }
                return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IllegalStateException | com.google.gson.JsonParseException exception) {
                throw new IOException(Messages.get("disk.response.invalid"), exception);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection connect(URI uri) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(30_000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Accept", "*/*");
        return connection;
    }

    private static String string(JsonObject object, String name) throws IOException {
        try {
            return object.get(name).getAsString();
        } catch (RuntimeException exception) {
            throw new IOException(Messages.get("disk.field.missing") + name, exception);
        }
    }

    private static void validatePublicUrl(String value) throws InvalidVideoException {
        try {
            URI uri = URI.create(value);
            if (uri.getScheme() == null || !Set.of("https", "http").contains(uri.getScheme()) || uri.getHost() == null
                    || !DISK_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT)) || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443 && uri.getPort() != 80)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw InvalidVideoException.invalidLink();
        }
    }
}
