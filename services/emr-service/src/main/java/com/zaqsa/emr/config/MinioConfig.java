package com.zaqsa.emr.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

@Configuration
@ConfigurationProperties(prefix = "minio")
@Getter
@Setter
@Slf4j
public class MinioConfig {

    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucketName;
    private String region;

    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
            .endpoint(endpoint)
            .credentials(accessKey, secretKey)
            .build();
    }

    /**
     * Uploads a signed clinical document to MinIO, ensuring the target bucket exists.
     */
    public String uploadSignedDocument(MinioClient client, String objectKey, byte[] content, String contentType) {
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
            }
            try (InputStream is = new ByteArrayInputStream(content)) {
                client.putObject(
                    PutObjectArgs.builder()
                        .bucket(bucketName)
                        .object(objectKey)
                        .stream(is, content.length, -1)
                        .contentType(contentType)
                        .build()
                );
            }
            log.info("Uploaded signed document to MinIO: bucket={}, key={}", bucketName, objectKey);
            return objectKey;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to upload signed document to MinIO: " + objectKey, ex);
        }
    }
}
