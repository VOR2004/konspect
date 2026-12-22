package ru.itis.infrastructure.queue;

import java.net.URI;
import java.time.Duration;

import ru.itis.job.model.JobEvent;
import ru.itis.job.port.JobPublisher;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

/** Отправляет версионированные события в Yandex Message Queue через SQS API. */
public final class YmqJobPublisher implements JobPublisher {
    private final SqsClient client;
    private final String queueUrl;

    public YmqJobPublisher(String queueUrl, String accessKey, String secretKey) {
        this.queueUrl = queueUrl;
        client = SqsClient.builder()
                .endpointOverride(URI.create("https://message-queue.api.cloud.yandex.net"))
                .region(Region.of("ru-central1"))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(5)).socketTimeout(Duration.ofSeconds(10)))
                .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(15)))
                .build();
    }

    @Override
    public void publish(JobEvent event) {
        client.sendMessage(request -> request.queueUrl(queueUrl).messageBody(event.messageBody()));
    }

    @Override
    public void close() {
        client.close();
    }
}
