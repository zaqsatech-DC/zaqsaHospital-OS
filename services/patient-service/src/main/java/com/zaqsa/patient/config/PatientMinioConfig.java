package com.zaqsa.patient.config;

import io.minio.*;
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
public class PatientMinioConfig {

    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucketName = "zaqsa-patient-docs";

    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }

    public String uploadObject(MinioClient client, String objectKey, byte[] content, String contentType) {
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
                                .contentType(contentType != null ? contentType : "application/octet-stream")
                                .build()
                );
            }
            log.info("Uploaded patient object to MinIO: bucket={}, key={}", bucketName, objectKey);
            return objectKey;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to upload patient file to object storage: " + objectKey, ex);
        }
    }

    public byte[] downloadObject(MinioClient client, String objectKey) {
        try (InputStream is = client.getObject(
                GetObjectArgs.builder()
                        .bucket(bucketName)
                        .object(objectKey)
                        .build())) {
            return is.readAllBytes();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to download patient file from object storage: " + objectKey, ex);
        }
    }

    public void deleteObject(MinioClient client, String objectKey) {
        try {
            client.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .build()
            );
        } catch (Exception ex) {
            log.warn("Could not delete object from MinIO: key={}, err={}", objectKey, ex.getMessage());
        }
    }
}
