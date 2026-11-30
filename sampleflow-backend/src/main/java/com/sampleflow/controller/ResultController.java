package com.sampleflow.controller;

import com.sampleflow.common.ApiResult;
import com.sampleflow.entity.TestResult;
import com.sampleflow.entity.TestReview;
import com.sampleflow.service.ResultService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 检测结果与审核接口
 */
@RestController
@RequestMapping("/api/result")
@RequiredArgsConstructor
public class ResultController {

    private final ResultService resultService;

    @PostMapping("/submit")
    @PreAuthorize("hasAnyRole('ADMIN','TESTER')")
    public ApiResult<TestResult> submit(@RequestParam Long taskId, @RequestBody TestResult result) {
        return ApiResult.ok(resultService.submit(taskId, result));
    }

    @GetMapping("/task/{taskId}")
    public ApiResult<List<TestResult>> listByTask(@PathVariable Long taskId) {
        return ApiResult.ok(resultService.listByTask(taskId));
    }

    @PostMapping("/approve")
    @PreAuthorize("hasAnyRole('ADMIN','REVIEWER')")
    public ApiResult<Void> approve(@RequestParam Long taskId, @RequestBody(required = false) Map<String, String> body) {
        String comment = body == null ? null : body.get("comment");
        resultService.approve(taskId, comment);
        return ApiResult.ok();
    }

    @PostMapping("/reject")
    @PreAuthorize("hasAnyRole('ADMIN','REVIEWER')")
    public ApiResult<Void> reject(@RequestParam Long taskId, @RequestBody Map<String, String> body) {
        resultService.reject(taskId, body.get("comment"));
        return ApiResult.ok();
    }

    @GetMapping("/task/{taskId}/reviews")
    public ApiResult<List<TestReview>> reviews(@PathVariable Long taskId) {
        return ApiResult.ok(resultService.listReviews(taskId));
    }
}
