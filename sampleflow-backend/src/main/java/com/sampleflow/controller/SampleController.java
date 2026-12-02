package com.sampleflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.ApiResult;
import com.sampleflow.entity.Sample;
import com.sampleflow.enums.SampleStatus;
import com.sampleflow.service.CredentialService;
import com.sampleflow.service.SampleService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * 样品管理接口
 */
@RestController
@RequestMapping("/api/sample")
@RequiredArgsConstructor
public class SampleController {

    private final SampleService sampleService;
    private final CredentialService credentialService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<Sample> register(@RequestBody Sample sample) {
        return ApiResult.ok(sampleService.register(sample));
    }

    @GetMapping("/page")
    public ApiResult<Page<Sample>> page(@RequestParam(defaultValue = "1") int pageNum,
                                        @RequestParam(defaultValue = "10") int pageSize,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) String status) {
        return ApiResult.ok(sampleService.page(pageNum, pageSize, keyword, status));
    }

    @GetMapping("/{id}")
    public ApiResult<Sample> get(@PathVariable Long id) {
        return ApiResult.ok(sampleService.getById(id));
    }

    @GetMapping("/{id}/qrcode")
    public ApiResult<Map<String, String>> qrcode(@PathVariable Long id) {
        return ApiResult.ok(sampleService.qrBase64(id));
    }

    @PostMapping("/{id}/store-in")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<Void> storeIn(@PathVariable Long id,
                                   @RequestParam Long locationId,
                                   @RequestParam(required = false) String remark) {
        sampleService.storeIn(id, locationId, remark);
        return ApiResult.ok();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<Void> updateStatus(@PathVariable Long id, @RequestParam String status) {
        sampleService.updateStatus(id, SampleStatus.valueOf(status));
        return ApiResult.ok();
    }

    /**
     * 旧扫码接口（仅向后兼容，不再绕过凭证校验）
     *
     * @deprecated 请使用 /api/credential/scan
     */
    @Deprecated
    @GetMapping("/scan/{token}")
    @PreAuthorize("isAuthenticated()")
    public ApiResult<Map<String, Object>> scan(@PathVariable String token, HttpServletRequest request) {
        String nonce = "legacy-" + UUID.randomUUID().toString().replace("-", "");
        return ApiResult.ok(credentialService.scan(
                token, nonce, request.getRemoteAddr(), request.getHeader("User-Agent")));
    }
}
