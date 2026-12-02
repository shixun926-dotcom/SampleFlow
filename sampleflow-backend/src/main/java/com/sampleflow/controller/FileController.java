package com.sampleflow.controller;

import com.sampleflow.common.ApiResult;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.FileRecord;
import com.sampleflow.mapper.FileRecordMapper;
import com.sampleflow.security.SecurityUtil;
import com.sampleflow.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 文件上传接口
 */
@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;
    private final FileRecordMapper fileRecordMapper;

    /**
     * 上传文件（检测附件等）
     * @param file 文件
     * @param bizType 业务类型（如 result_attachment）
     * @param bizId 关联业务对象 ID（可选）
     */
    @PostMapping("/upload")
    public ApiResult<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
                                                 @RequestParam(value = "bizType", defaultValue = "attachment") String bizType,
                                                 @RequestParam(value = "bizId", required = false) Long bizId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        if ("result_attachment".equals(bizType) && bizId == null) {
            throw new BusinessException("上传检测结果附件时必须指定任务 ID");
        }
        try {
            FileStorageService.FileStorageResult result = fileStorageService.upload(file, bizType);

            // 落库文件记录
            FileRecord record = new FileRecord();
            record.setBizType(bizType);
            record.setBizId(bizId);
            record.setFileName(file.getOriginalFilename());
            record.setFilePath(result.url());
            record.setFileSize(file.getSize());
            record.setUploadUserId(SecurityUtil.currentUserId());
            record.setUploadTime(LocalDateTime.now());
            fileRecordMapper.insert(record);

            Map<String, Object> data = new HashMap<>();
            data.put("id", record.getId());
            data.put("fileName", file.getOriginalFilename());
            data.put("url", result.url());
            data.put("storageType", result.storageType());
            data.put("fileSize", file.getSize());
            return ApiResult.ok(data);
        } catch (Exception e) {
            throw new BusinessException("文件上传失败：" + e.getMessage());
        }
    }
}
