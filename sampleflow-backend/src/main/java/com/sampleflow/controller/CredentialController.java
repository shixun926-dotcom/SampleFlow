package com.sampleflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.ApiResult;
import com.sampleflow.entity.QrCredential;
import com.sampleflow.entity.QrScanLog;
import com.sampleflow.service.CredentialService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 二维码/条形码凭证接口
 */
@RestController
@RequestMapping("/api/credential")
@RequiredArgsConstructor
public class CredentialController {

    private final CredentialService credentialService;

    /**
     * 生成凭证
     */
    @PostMapping("/generate")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN','LAB_LEADER')")
    public ApiResult<Map<String, Object>> generate(@RequestParam String bizType,
                                                   @RequestParam Long bizId,
                                                   @RequestParam(required = false, defaultValue = "QR") String codeType,
                                                   @RequestParam(required = false)
                                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime expireAt,
                                                   @RequestParam(required = false) Integer maxScanCount,
                                                   @RequestParam(required = false) String remark) {
        QrCredential credential = credentialService.generate(bizType, bizId, codeType, expireAt, maxScanCount, remark);
        Map<String, Object> data = new HashMap<>();
        data.put("id", credential.getId());
        data.put("credentialNo", credential.getCredentialNo());
        data.put("credentialToken", credential.getCredentialToken());
        data.put("bizType", credential.getBizType());
        data.put("bizId", credential.getBizId());
        data.put("codeType", credential.getCodeType());
        data.put("status", credential.getStatus());
        data.put("expireAt", credential.getExpireAt());
        data.put("maxScanCount", credential.getMaxScanCount());
        data.put("image", credentialService.codeImage(credential));
        return ApiResult.ok(data);
    }

    /**
     * 凭证列表
     */
    @GetMapping("/page")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN','LAB_LEADER')")
    public ApiResult<Page<QrCredential>> page(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              @RequestParam(required = false) String bizType,
                                              @RequestParam(required = false) Long bizId,
                                              @RequestParam(required = false) String status) {
        return ApiResult.ok(credentialService.page(pageNum, pageSize, bizType, bizId, status));
    }

    /**
     * 凭证详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN','LAB_LEADER')")
    public ApiResult<QrCredential> get(@PathVariable Long id) {
        return ApiResult.ok(credentialService.getById(id));
    }

    /**
     * 获取凭证码图（不生成新凭证，仅返回现有 token 的码图）
     */
    @GetMapping("/{id}/code-image")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN','LAB_LEADER')")
    public ApiResult<Map<String, String>> codeImage(@PathVariable Long id) {
        QrCredential credential = credentialService.getById(id);
        return ApiResult.ok(Map.of(
                "image", credentialService.codeImage(credential),
                "credentialNo", credential.getCredentialNo(),
                "credentialToken", credential.getCredentialToken()
        ));
    }

    /**
     * 撤销凭证
     */
    @PostMapping("/{id}/revoke")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<Void> revoke(@PathVariable Long id) {
        credentialService.revoke(id);
        return ApiResult.ok();
    }

    /**
     * 补发凭证
     */
    @PostMapping("/{id}/reissue")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<QrCredential> reissue(@PathVariable Long id,
                                           @RequestParam(required = false) String remark) {
        return ApiResult.ok(credentialService.reissue(id, remark));
    }

    /**
     * 扫描验证（需登录；匿名仅返回白名单字段）
     */
    @PostMapping("/scan")
    public ApiResult<Map<String, Object>> scan(@RequestParam String token,
                                               @RequestParam String nonce,
                                               HttpServletRequest request) {
        String clientIp = request.getRemoteAddr();
        String userAgent = request.getHeader("User-Agent");
        Map<String, Object> result = credentialService.scan(token, nonce, clientIp, userAgent);
        // code 非 SUCCESS 视为业务失败，但仍返回 200 + 明确结果码，由前端解析
        return ApiResult.ok(result);
    }

    /**
     * 扫描审计查询
     */
    @GetMapping("/scan-log/page")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResult<Page<QrScanLog>> scanLogPage(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) Long credentialId) {
        return ApiResult.ok(credentialService.scanLogPage(pageNum, pageSize, credentialId));
    }
}
