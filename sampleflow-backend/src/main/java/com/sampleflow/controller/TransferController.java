package com.sampleflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.ApiResult;
import com.sampleflow.entity.SampleTransfer;
import com.sampleflow.service.TransferService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 样品流转（交接）接口
 */
@RestController
@RequestMapping("/api/transfer")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SAMPLE_ADMIN')")
    public ApiResult<SampleTransfer> create(@RequestParam Long sampleId,
                                            @RequestParam Long toUserId,
                                            @RequestParam(required = false) String remark) {
        return ApiResult.ok(transferService.create(sampleId, toUserId, remark));
    }

    @PostMapping("/{id}/confirm")
    public ApiResult<Void> confirm(@PathVariable Long id) {
        transferService.confirm(id);
        return ApiResult.ok();
    }

    @GetMapping("/sample/{sampleId}")
    public ApiResult<Page<SampleTransfer>> pageBySample(@PathVariable Long sampleId,
                                                        @RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResult.ok(transferService.pageBySample(sampleId, pageNum, pageSize));
    }
}
