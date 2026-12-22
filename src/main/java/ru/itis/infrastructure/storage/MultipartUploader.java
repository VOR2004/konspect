package ru.itis.infrastructure.storage;

import java.io.*;
import java.util.*;

import ru.itis.support.Messages;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

/** Передаёт видео и аудио частями и отменяет незавершённую загрузку при сбое. */
final class MultipartUploader {
    private static final int PART_BYTES = 8 * 1024 * 1024;
    private final S3Client client;
    private final String bucket;

    MultipartUploader(S3Client client, String bucket) { this.client = client; this.bucket = bucket; }

    void upload(String key, InputStream source, long size, String type, long deadline) throws IOException {
        String uploadId = client.createMultipartUpload(request -> request.bucket(bucket).key(key).contentType(type)).uploadId();
        boolean completed = false;
        try {
            List<CompletedPart> parts = new ArrayList<>();
            long total = 0;
            while (size < 0 || total < size) {
                if (System.nanoTime() > deadline) { throw new IOException(Messages.get("storage.upload.timeout")); }
                int expected = size < 0 ? PART_BYTES : (int) Math.min(PART_BYTES, size - total);
                byte[] bytes = source.readNBytes(expected);
                if (size >= 0 && bytes.length != expected) { throw new IOException(Messages.get("storage.download.interrupted")); }
                if (bytes.length == 0) { break; }
                if (parts.size() >= 10_000 || (size < 0 && total + bytes.length > 1024L * 1024 * 1024)) {
                    throw new IOException(Messages.get("storage.file.large"));
                }
                int number = parts.size() + 1;
                String etag = client.uploadPart(request -> request.bucket(bucket).key(key).uploadId(uploadId)
                        .partNumber(number), RequestBody.fromBytes(bytes)).eTag();
                parts.add(CompletedPart.builder().partNumber(number).eTag(etag).build());
                total += bytes.length;
                if (bytes.length < expected) { break; }
            }
            if (total == 0) { throw new IOException(Messages.get("storage.file.empty")); }
            if (size >= 0 && source.read() != -1) { throw new IOException(Messages.get("storage.size.changed")); }
            client.completeMultipartUpload(request -> request.bucket(bucket).key(key).uploadId(uploadId)
                    .multipartUpload(CompletedMultipartUpload.builder().parts(parts).build()));
            completed = true;
        } finally {
            if (!completed) {
                try { client.abortMultipartUpload(request -> request.bucket(bucket).key(key).uploadId(uploadId)); }
                catch (RuntimeException exception) { System.err.println("Не удалось отменить незавершённую загрузку"); }
            }
        }
    }
}
