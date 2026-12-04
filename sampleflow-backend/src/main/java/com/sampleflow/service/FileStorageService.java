package com.sampleflow.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.PutObjectResult;
import com.sampleflow.config.OssProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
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
     * 上传字节流内容（如生成的 PDF 报告），返回可访问的 URL 或相对路径。
     *
     * @param content 文件内容
     * @param bizType 业务类型（如 report）
     * @param fileName 原始文件名，用于确定扩展名
     */
    public FileStorageResult upload(byte[] content, String bizType, String fileName) throws IOException {
        if (ossProperties.isConfigured() && ossProperties.isEnabled()) {
            return uploadToOss(content, bizType, fileName);
        }
        return uploadToLocal(content, bizType, fileName);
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

    /**
     * 字节流内容上传到阿里云 OSS
     */
    private FileStorageResult uploadToOss(byte[] content, String bizType, String fileName) throws IOException {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String ext = getExtension(fileName);
        String objectKey = bizType + "/" + date + "/" + UUID.randomUUID().toString().replace("-", "") + ext;

        OSS ossClient = null;
        try {
            ossClient = new OSSClientBuilder().build(
                    "https://" + ossProperties.getEndpoint(),
                    ossProperties.getAccessKeyId(),
                    ossProperties.getAccessKeySecret());
            ossClient.putObject(ossProperties.getBucket(), objectKey, new ByteArrayInputStream(content));
            String url = "https://" + ossProperties.getBucket() + "." + ossProperties.getEndpoint() + "/" + objectKey;
            return new FileStorageResult(url, "oss", objectKey);
        } finally {
            if (ossClient != null) {
                ossClient.shutdown();
            }
        }
    }

    /**
     * 字节流内容上传到本地磁盘（回退方案）
     */
    private FileStorageResult uploadToLocal(byte[] content, String bizType, String fileName) throws IOException {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String ext = getExtension(fileName);
        String storedName = UUID.randomUUID().toString().replace("-", "") + ext;

        String dir = "./uploads/" + bizType + "/" + date;
        Path dirPath = Paths.get(dir).toAbsolutePath();
        Files.createDirectories(dirPath);
        Files.write(dirPath.resolve(storedName), content);

        String relativePath = "/uploads/" + bizType + "/" + date + "/" + storedName;
        return new FileStorageResult(relativePath, "local", relativePath);
    }

    /**
     * 读取已存储的文件内容。
     *
     * <p>兼容两种来源：本地存储返回的相对路径（如 {@code /uploads/report/...}），
     * 以及 OSS 返回的完整 URL。</p>
     *
     * @param pathOrUrl 文件相对路径或 OSS URL
     */
    public byte[] read(String pathOrUrl) throws IOException {
        if (pathOrUrl == null || pathOrUrl.isBlank()) {
            throw new IOException("文件路径为空");
        }
        if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) {
            return readFromOss(pathOrUrl);
        }
        return readFromLocal(pathOrUrl);
    }

    /**
     * 从本地磁盘读取文件
     */
    private byte[] readFromLocal(String relativePath) throws IOException {
        // 本地存储的相对路径形如 /uploads/{bizType}/{date}/{fileName}，
        // 实际文件位于工作目录下的 uploads 目录
        String normalized = relativePath.startsWith("/") ? relativePath.substring(1) : relativePath;
        Path filePath = Paths.get("./uploads").resolve(normalized.substring("uploads/".length()));
        if (!Files.isRegularFile(filePath)) {
            throw new IOException("文件不存在：" + relativePath);
        }
        return Files.readAllBytes(filePath);
    }

    /**
     * 从阿里云 OSS 读取文件
     */
    private byte[] readFromOss(String url) throws IOException {
        // URL 形如 https://{bucket}.{endpoint}/{objectKey}
        String prefix = "https://" + ossProperties.getBucket() + "." + ossProperties.getEndpoint() + "/";
        String objectKey = url.startsWith(prefix) ? url.substring(prefix.length()) : url;

        OSS ossClient = null;
        try {
            ossClient = new OSSClientBuilder().build(
                    "https://" + ossProperties.getEndpoint(),
                    ossProperties.getAccessKeyId(),
                    ossProperties.getAccessKeySecret());
            OSSObject object = ossClient.getObject(ossProperties.getBucket(), objectKey);
            try (InputStream content = object.getObjectContent();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = content.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                return out.toByteArray();
            }
        } finally {
            if (ossClient != null) {
                ossClient.shutdown();
            }
        }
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
