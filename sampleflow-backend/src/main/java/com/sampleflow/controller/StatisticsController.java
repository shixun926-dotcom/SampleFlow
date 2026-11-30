package com.sampleflow.controller;

import com.sampleflow.common.ApiResult;
import com.sampleflow.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 数据统计接口
 */
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsService statisticsService;

    @GetMapping("/overview")
    public ApiResult<Map<String, Object>> overview() {
        return ApiResult.ok(statisticsService.overview());
    }

    @GetMapping("/sample-by-category")
    public ApiResult<List<Map<String, Object>>> sampleByCategory() {
        return ApiResult.ok(statisticsService.sampleByCategory());
    }
}
