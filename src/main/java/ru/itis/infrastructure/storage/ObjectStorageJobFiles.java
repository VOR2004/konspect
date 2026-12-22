package ru.itis.infrastructure.storage;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

import ru.itis.job.port.JobFiles;
import ru.itis.support.Messages;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.*;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Подключает приватный Object Storage и предоставляет операции с файлами задачи. */
public final class ObjectStorageJobFiles implements JobFiles {
    private final S3Client client;
    private final S3Presigner signer;
    private final String bucket;
    private final MultipartUploader uploader;
    private final TemporaryFilesCleaner cleaner;

    public ObjectStorageJobFiles(String bucket, String accessKey, String secretKey) {
        this.bucket = bucket;
        var credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
        var configuration = S3Configuration.builder().pathStyleAccessEnabled(true).build();
        client = S3Client.builder().endpointOverride(URI.create("https://storage.yandexcloud.net"))
                .region(Region.of("ru-central1")).serviceConfiguration(configuration)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .credentialsProvider(credentials)
                .httpClientBuilder(UrlConnectionHttpClient.builder().connectionTimeout(Duration.ofSeconds(10))
                        .socketTimeout(Duration.ofSeconds(30)))
                .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(45))).build();
        signer = S3Presigner.builder().endpointOverride(URI.create("https://storage.yandexcloud.net"))
                .region(Region.of("ru-central1")).serviceConfiguration(configuration)
                .credentialsProvider(credentials).build();
        uploader = new MultipartUploader(client, bucket);
        cleaner = new TemporaryFilesCleaner(client, bucket);
    }

    ObjectStorageJobFiles(String bucket, S3Client client) {
        this.bucket = bucket;
        this.client = client;
        this.signer = null;
        uploader = new MultipartUploader(client, bucket);
        cleaner = new TemporaryFilesCleaner(client, bucket);
    }

    @Override
    public URI signedGet(String key, Duration lifetime, boolean attachment) {
        var request = GetObjectRequest.builder().bucket(bucket).key(key);
        if (attachment) { request.responseContentType("application/pdf").responseContentDisposition("attachment; filename=lecture.pdf"); }
        return URI.create(signer.presignGetObject(sign -> sign.signatureDuration(lifetime)
                .getObjectRequest(request.build())).url().toString());
    }
    @Override
    public void upload(String key, InputStream source, long size, long deadline) throws IOException {
        uploader.upload(key, source, size, "video/mp4", deadline);
    }
    @Override
    public void putAudio(String key, InputStream source, long deadline) throws IOException {
        uploader.upload(key, source, -1, "audio/ogg", deadline);
    }
    @Override
    public void putText(String key, String text) {
        client.putObject(request -> request.bucket(bucket).key(key).contentType("text/plain; charset=UTF-8"),
                RequestBody.fromBytes(text.getBytes(StandardCharsets.UTF_8)));
    }
    @Override
    public String readText(String key) throws IOException {
        try (var input = client.getObject(request -> request.bucket(bucket).key(key))) {
            byte[] bytes = input.readNBytes(8 * 1024 * 1024 + 1);
            if (bytes.length > 8 * 1024 * 1024) { throw new IOException(Messages.get("storage.text.large")); }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }
    @Override
    public void putPdf(String key, byte[] bytes) {
        client.putObject(request -> request.bucket(bucket).key(key).contentType("application/pdf"), RequestBody.fromBytes(bytes));
    }
    @Override
    public void cleanup(UUID jobId, boolean removePdf) throws IOException {
        cleaner.cleanup(jobId, removePdf);
    }
    @Override
    public void close() { if (signer != null) { signer.close(); } client.close(); }
}
