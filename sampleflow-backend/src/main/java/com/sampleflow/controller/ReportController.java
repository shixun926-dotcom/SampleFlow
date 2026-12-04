package com.sampleflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.ApiResult;
import com.sampleflow.entity.TestReport;
import com.sampleflow.entity.TestReportItem;
import com.sampleflow.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 检测报告接口
 */
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping("/generate/{sampleId}")
    @PreAuthorize("hasAnyRole('ADMIN','REVIEWER','LAB_LEADER')")
    public ApiResult<TestReport> generate(@PathVariable Long sampleId) {
        return ApiResult.ok(reportService.generate(sampleId));
    }

    @GetMapping("/page")
    public ApiResult<Page<TestReport>> page(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResult.ok(reportService.page(pageNum, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResult<TestReport> get(@PathVariable Long id) {
        return ApiResult.ok(reportService.getById(id));
    }

    @GetMapping("/{id}/items")
    public ApiResult<List<TestReportItem>> items(@PathVariable Long id) {
        return ApiResult.ok(reportService.listItems(id));
    }

    /**
     * 下载报告 PDF（登录即可访问）
     */
    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        byte[] pdf = reportService.readPdf(id);
        TestReport report = reportService.getById(id);
        String fileName = (report == null || report.getReportNo() == null ? "report" : report.getReportNo()) + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''" +
                                URLEncoder.encode(fileName, StandardCharsets.UTF_8))
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
