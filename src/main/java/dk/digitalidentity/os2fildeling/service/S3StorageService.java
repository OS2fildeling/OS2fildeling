package dk.digitalidentity.os2fildeling.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import dk.digitalidentity.os2fildeling.config.modules.S3Configuration;
import org.bouncycastle.crypto.engines.AESEngine;
import org.bouncycastle.crypto.modes.GCMBlockCipher;
import org.bouncycastle.crypto.modes.GCMModeCipher;
import org.bouncycastle.crypto.params.AEADParameters;
import org.bouncycastle.crypto.params.KeyParameter;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class S3StorageService {

    private final S3Client s3Client;
    private final S3Configuration s3Configuration;

    public void upload(String key, InputStream inputStream, long contentLength, String contentType) {
        upload(key, inputStream, contentLength, contentType, null);
    }

    public void upload(String key, InputStream inputStream, long contentLength, String contentType, Consumer<Integer> progressCallback) {
        try {
            InputStream streamToUpload = inputStream;
            long adjustedContentLength = contentLength;
            String effectiveKey = key;

            if (isEncryptionEnabled()) {
                SecretKeySpec secretKey = deriveKey(s3Configuration.getEncryptionKey());
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                GCMParameterSpec gcmSpec = new GCMParameterSpec(128, new byte[12]); // 12-byte IV of zeros
                cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec);
                streamToUpload = new CipherInputStream(inputStream, cipher);
                adjustedContentLength = contentLength + 16; // GCM adds 16-byte auth tag
                effectiveKey = key + ".encrypted";
            }

            // Threshold for multipart: 100MB
            if (adjustedContentLength > 100 * 1024 * 1024) {
                uploadMultipart(effectiveKey, streamToUpload, adjustedContentLength, contentType, progressCallback);
            } else {
                uploadSinglePart(effectiveKey, streamToUpload, adjustedContentLength, contentType, progressCallback);
            }
        } catch (Exception e) {
            log.error("Failed to upload file to S3: {}", key, e);
            throw new RuntimeException("Failed to upload file to S3", e);
        }
    }

    private void uploadSinglePart(String key, InputStream inputStream, long contentLength, String contentType, Consumer<Integer> progressCallback) {
        PutObjectRequest request = PutObjectRequest.builder()
            .bucket(s3Configuration.getBucketName())
            .key(key)
            .contentType(contentType)
            .build();

        InputStream trackedStream = progressCallback != null
            ? new ProgressTrackingInputStream(inputStream, contentLength, progressCallback)
            : inputStream;

        s3Client.putObject(request, RequestBody.fromInputStream(trackedStream, contentLength));

        if (progressCallback != null) {
            progressCallback.accept(100);
        }
        log.info("Uploaded file to S3: {}", key);
    }

    private void uploadMultipart(String key, InputStream inputStream, long contentLength, String contentType, Consumer<Integer> progressCallback) {
        String uploadId = null;
        try {
            if (progressCallback != null) {
                progressCallback.accept(5); // Starting multipart upload
            }

            // Initiate multipart upload
            CreateMultipartUploadRequest createRequest = CreateMultipartUploadRequest.builder()
                .bucket(s3Configuration.getBucketName())
                .key(key)
                .contentType(contentType)
                .build();
            CreateMultipartUploadResponse createResponse = s3Client.createMultipartUpload(createRequest);
            uploadId = createResponse.uploadId();

            // Upload parts (10MB chunks)
            int partSize = 10 * 1024 * 1024;
            List<CompletedPart> completedParts = new ArrayList<>();
            byte[] buffer = new byte[partSize];
            int partNumber = 1;
            int bytesRead;
            long totalBytesUploaded = 0;

            while ((bytesRead = inputStream.readNBytes(buffer, 0, partSize)) > 0) {
                UploadPartRequest uploadPartRequest = UploadPartRequest.builder()
                    .bucket(s3Configuration.getBucketName())
                    .key(key)
                    .uploadId(uploadId)
                    .partNumber(partNumber)
                    .build();

                UploadPartResponse uploadPartResponse = s3Client.uploadPart(
                    uploadPartRequest,
                    RequestBody.fromBytes(Arrays.copyOf(buffer, bytesRead))
                );

                completedParts.add(CompletedPart.builder()
                    .partNumber(partNumber)
                    .eTag(uploadPartResponse.eTag())
                    .build());

                totalBytesUploaded += bytesRead;
                if (progressCallback != null) {
                    // Progress from 10% to 95% during parts upload
                    int progress = 10 + (int) ((totalBytesUploaded * 85) / contentLength);
                    progressCallback.accept(Math.min(progress, 95));
                }

                partNumber++;
            }

            // Complete multipart upload
            CompleteMultipartUploadRequest completeRequest = CompleteMultipartUploadRequest.builder()
                .bucket(s3Configuration.getBucketName())
                .key(key)
                .uploadId(uploadId)
                .multipartUpload(CompletedMultipartUpload.builder().parts(completedParts).build())
                .build();

            s3Client.completeMultipartUpload(completeRequest);
            if (progressCallback != null) {
                progressCallback.accept(100);
            }
            log.info("Completed multipart upload to S3: {}", key);

        } catch (Exception e) {
            // Abort multipart upload on failure
            if (uploadId != null) {
                try {
                    AbortMultipartUploadRequest abortRequest = AbortMultipartUploadRequest.builder()
                        .bucket(s3Configuration.getBucketName())
                        .key(key)
                        .uploadId(uploadId)
                        .build();
                    s3Client.abortMultipartUpload(abortRequest);
                } catch (Exception abortEx) {
                    log.error("Failed to abort multipart upload", abortEx);
                }
            }
            throw new RuntimeException("Failed to upload large file to S3", e);
        }
    }

    public InputStream download(String key) {
        try {
            String effectiveKey = isEncryptionEnabled() ? key + ".encrypted" : key;

            GetObjectRequest request = GetObjectRequest.builder()
                .bucket(s3Configuration.getBucketName())
                .key(effectiveKey)
                .build();

            ResponseInputStream<GetObjectResponse> s3Stream = s3Client.getObject(request);

            if (isEncryptionEnabled()) {
                // The JDK's GCM decryption buffers the entire ciphertext until the tag is verified, which causes
                // OOM on large files. BouncyCastle streams plaintext and verifies the tag when the stream ends.
                SecretKeySpec secretKey = deriveKey(s3Configuration.getEncryptionKey());
                GCMModeCipher cipher = GCMBlockCipher.newInstance(AESEngine.newInstance());
                cipher.init(false, new AEADParameters(new KeyParameter(secretKey.getEncoded()), 128, new byte[12])); // 12-byte IV of zeros
                return new org.bouncycastle.crypto.io.CipherInputStream(s3Stream, cipher);
            }

            return s3Stream;
        } catch (NoSuchKeyException e) {
            log.error("File not found in S3: {}", key);
            throw new RuntimeException("File not found in S3: " + key, e);
        } catch (Exception e) {
            log.error("Failed to download file from S3: {}", key, e);
            throw new RuntimeException("Failed to download file from S3", e);
        }
    }

    public void delete(String key) {
        try {
            String effectiveKey = isEncryptionEnabled() ? key + ".encrypted" : key;

            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(s3Configuration.getBucketName())
                    .key(effectiveKey)
                    .build();

            s3Client.deleteObject(request);
            log.info("Deleted file from S3: {}", effectiveKey);
        } catch (Exception e) {
            log.error("Failed to delete file from S3: {}", key, e);
            throw new RuntimeException("Failed to delete file from S3", e);
        }
    }

    public boolean exists(String key) {
        try {
            String effectiveKey = isEncryptionEnabled() ? key + ".encrypted" : key;

            HeadObjectRequest request = HeadObjectRequest.builder()
                    .bucket(s3Configuration.getBucketName())
                    .key(effectiveKey)
                    .build();

            s3Client.headObject(request);
            return true;
        } catch (NoSuchKeyException _) {
            return false;
        }
    }

    private boolean isEncryptionEnabled() {
        return s3Configuration.isEncryptionEnabled()
            && s3Configuration.getEncryptionKey() != null
            && !s3Configuration.getEncryptionKey().isBlank();
    }

    private SecretKeySpec deriveKey(String password) {
        try {
            byte[] key = password.getBytes(StandardCharsets.UTF_8);
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            key = sha.digest(key);
            key = Arrays.copyOf(key, 16); // Use first 128 bits for AES-128
            return new SecretKeySpec(key, "AES");
        } catch (Exception e) {
            log.error("Error deriving encryption key", e);
            throw new RuntimeException("Failed to derive encryption key", e);
        }
    }

    private static class ProgressTrackingInputStream extends InputStream {
        private final InputStream delegate;
        private final long totalBytes;
        private final Consumer<Integer> progressCallback;
        private long bytesRead = 0;
        private int lastReportedProgress = 0;

        ProgressTrackingInputStream(InputStream delegate, long totalBytes, Consumer<Integer> progressCallback) {
            this.delegate = delegate;
            this.totalBytes = totalBytes;
            this.progressCallback = progressCallback;
        }

        @Override
        public int read() throws IOException {
            int b = delegate.read();
            if (b != -1) {
                updateProgress(1);
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int count = delegate.read(b, off, len);
            if (count > 0) {
                updateProgress(count);
            }
            return count;
        }

        private void updateProgress(int count) {
            bytesRead += count;
            int progress = (int) ((bytesRead * 95) / totalBytes); // Cap at 95%, final 100% sent after completion
            if (progress > lastReportedProgress) {
                lastReportedProgress = progress;
                progressCallback.accept(progress);
            }
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
