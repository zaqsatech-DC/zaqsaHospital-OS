package com.zaqsa.hospital.shared.config;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

/**
 * Consolidated MinIO / S3 storage client and bucket operations for Patient, EMR, and Radiology modules.
 */
@Configuration
@ConfigurationProperties(prefix = "minio")
@Getter
@Setter
@Slf4j
public class MinioConfig {

    private String endpoint = "http://localhost:9000";
    private String accessKey = "zaqsa";
    private String secretKey = "";
    private String bucketName = "zaqsa-hospital-docs";
    private String emrBucket = "zaqsa-emr-docs";
    private String patientBucket = "zaqsa-patient-docs";
    private String radiologyBucket = "zaqsa-radiology";
    private String region = "us-east-1";

    public boolean isConfigured() {
        return accessKey != null && !accessKey.isBlank() && secretKey != null && !secretKey.isBlank();
    }

    @Bean
    public MinioClient minioClient() {
        String resolvedEndpoint = (endpoint == null || endpoint.isBlank()) ? "http://localhost:9000" : endpoint;
        if (!isConfigured()) {
            log.warn("MinIO/S3 credentials are not configured; file upload/download features will be disabled until MINIO_ACCESS_KEY and MINIO_SECRET_KEY are set.");
            return MinioClient.builder()
                    .endpoint(resolvedEndpoint)
                    .credentials("unconfigured", "unconfigured")
                    .build();
        }
        return MinioClient.builder()
                .endpoint(resolvedEndpoint)
                .credentials(accessKey, secretKey)
                .build();
    }

    public String uploadObject(MinioClient client, String bucket, String objectKey, byte[] content, String contentType) {
        if (!isConfigured()) {
            throw new IllegalStateException("Object storage (MinIO/S3) is not configured.");
        }
        String targetBucket = resolveBucket(bucket);
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(targetBucket).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(targetBucket).build());
            }
            try (InputStream is = new ByteArrayInputStream(content)) {
                client.putObject(
                        PutObjectArgs.builder()
                                .bucket(targetBucket)
                                .object(objectKey)
                                .stream(is, content.length, -1)
                                .contentType(contentType != null ? contentType : "application/octet-stream")
                                .build()
                );
            }
            log.info("Uploaded object to MinIO: bucket={}, key={}", targetBucket, objectKey);
            return objectKey;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to upload object to storage: " + objectKey, ex);
        }
    }

    public byte[] downloadObject(MinioClient client, String bucket, String objectKey) {
        if (!isConfigured()) {
            throw new IllegalStateException("Object storage (MinIO/S3) is not configured.");
        }
        String targetBucket = resolveBucket(bucket);
        try (InputStream is = client.getObject(
                GetObjectArgs.builder()
                        .bucket(targetBucket)
                        .object(objectKey)
                        .build())) {
            return is.readAllBytes();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to download object from storage: " + objectKey, ex);
        }
    }

    public void deleteObject(MinioClient client, String bucket, String objectKey) {
        if (!isConfigured()) {
            return;
        }
        String targetBucket = resolveBucket(bucket);
        try {
            client.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(targetBucket)
                            .object(objectKey)
                            .build()
            );
        } catch (Exception ex) {
            log.warn("Could not delete object from MinIO: bucket={}, key={}, err={}",
                    targetBucket, objectKey, ex.getMessage());
        }
    }

    private String resolveBucket(String bucket) {
        return (bucket != null && !bucket.isBlank()) ? bucket : bucketName;
    }
}
