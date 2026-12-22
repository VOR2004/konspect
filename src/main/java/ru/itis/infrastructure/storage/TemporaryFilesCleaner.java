package ru.itis.infrastructure.storage;

import java.io.*;
import java.time.Duration;
import java.util.*;

import ru.itis.job.model.JobObjectKeys;
import ru.itis.support.Messages;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

/** Удаляет только временные объекты задачи, незавершённые загрузки и PDF неуспешной задачи. */
final class TemporaryFilesCleaner {
    private final S3Client client;
    private final String bucket;

    TemporaryFilesCleaner(S3Client client, String bucket) { this.client = client; this.bucket = bucket; }

    void cleanup(UUID jobId, boolean removePdf) throws IOException {
        String prefix = JobObjectKeys.temporaryPrefix(jobId);
        long deadline = System.nanoTime() + Duration.ofSeconds(360).toNanos();
        while (true) {
            if (System.nanoTime() > deadline) { throw new IOException(Messages.get("storage.cleanup.deferred")); }
            var page = client.listMultipartUploads(request -> request.bucket(bucket).prefix(prefix));
            if (page.uploads().isEmpty()) { break; }
            for (var upload : page.uploads()) {
                client.abortMultipartUpload(request -> request.bucket(bucket).key(upload.key()).uploadId(upload.uploadId()));
            }
        }
        while (true) {
            if (System.nanoTime() > deadline) { throw new IOException(Messages.get("storage.cleanup.deferred")); }
            var page = client.listObjectsV2(request -> request.bucket(bucket).prefix(prefix));
            if (page.contents().isEmpty()) { break; }
            var keys = page.contents().stream().map(value -> ObjectIdentifier.builder().key(value.key()).build()).toList();
            var deleted = client.deleteObjects(request -> request.bucket(bucket).delete(Delete.builder().objects(keys).build()));
            if (!deleted.errors().isEmpty()) { throw new IOException(Messages.get("storage.cleanup.incomplete")); }
        }
        if (removePdf) { client.deleteObject(request -> request.bucket(bucket).key(JobObjectKeys.pdf(jobId))); }
    }
}
