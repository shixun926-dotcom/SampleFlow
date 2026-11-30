package com.sampleflow.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.PutObjectResult;
import com.sampleflow.config.OssProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 文件存储服务：优先使用阿里云 OSS，未配置 AccessKey 时回退本地存储。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private final OssProperties ossProperties;

    /**
     * 上传文件，返回可访问的 URL 或相对路径。
     * @param file 上传的文件
     * @param bizType 业务类型（如 result_attachment）
     * @return 存储结果：{ url, storageType }
     */
    public FileStorageResult upload(MultipartFile file, String bizType) throws IOException {
        if (ossProperties.isConfigured() && ossProperties.isEnabled()) {
            return uploadToOss(file, bizType);
        }
        return uploadToLocal(file, bizType);
    }

    /**
     * 上传到阿里云 OSS
     */
    private FileStorageResult uploadToOss(MultipartFile file, String bizType) throws IOException {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String ext = getExtension(file.getOriginalFilename());
        String objectKey = bizType + "/" + date + "/" + UUID.randomUUID().toString().replace("-", "") + ext;

        OSS ossClient = null;
        try {
            ossClient = new OSSClientBuilder().build(
                    "https://" + ossProperties.getEndpoint(),
                    ossProperties.getAccessKeyId(),
                    ossProperties.getAccessKeySecret());
            PutObjectResult result = ossClient.putObject(
                    ossProperties.getBucket(), objectKey, file.getInputStream());
            String url = "https://" + ossProperties.getBucket() + "." + ossProperties.getEndpoint() + "/" + objectKey;
            return new FileStorageResult(url, "oss", objectKey);
        } finally {
            if (ossClient != null) {
                ossClient.shutdown();
            }
        }
    }

    /**
     * 上传到本地磁盘（回退方案）
     */
    private FileStorageResult uploadToLocal(MultipartFile file, String bizType) throws IOException {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String ext = getExtension(file.getOriginalFilename());
        String fileName = UUID.randomUUID().toString().replace("-", "") + ext;

        String dir = "./uploads/" + bizType + "/" + date;
        Path dirPath = Paths.get(dir).toAbsolutePath();
        Files.createDirectories(dirPath);

        File dest = dirPath.resolve(fileName).toFile();
        file.transferTo(dest);

        String relativePath = "/uploads/" + bizType + "/" + date + "/" + fileName;
        return new FileStorageResult(relativePath, "local", relativePath);
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".")).toLowerCase();
    }

    /**
     * 文件存储结果
     */
    public record FileStorageResult(String url, String storageType, String storageKey) {}
}
