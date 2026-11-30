package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sampleflow.entity.*;
import com.sampleflow.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据统计分析服务
 */
@Service
@RequiredArgsConstructor
public class StatisticsService {

    private final SampleMapper sampleMapper;
    private final TestTaskMapper taskMapper;
    private final TestResultMapper resultMapper;
    private final TestReviewMapper reviewMapper;
    private final TestReportMapper reportMapper;
    private final SampleTransferMapper transferMapper;

    public Map<String, Object> overview() {
        Map<String, Object> map = new HashMap<>();

        // 样品总数
        map.put("sampleTotal", sampleMapper.selectCount(null));

        // 本月新增样品
        LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).toLocalDate().atStartOfDay();
        map.put("monthNewSample", sampleMapper.selectCount(new LambdaQueryWrapper<Sample>()
                .ge(Sample::getCreateTime, monthStart)));

        // 各状态样品数量
        Map<String, Long> statusCount = new HashMap<>();
        for (Sample s : sampleMapper.selectList(null)) {
            statusCount.merge(s.getCurrentStatus(), 1L, Long::sum);
        }
        map.put("statusCount", statusCount);

        // 待审核任务数
        map.put("pendingReview", taskMapper.selectCount(new LambdaQueryWrapper<TestTask>()
                .eq(TestTask::getTaskStatus, "SUBMITTED")));

        // 任务完成率
        long taskTotal = taskMapper.selectCount(null);
        long taskDone = taskMapper.selectCount(new LambdaQueryWrapper<TestTask>()
                .eq(TestTask::getTaskStatus, "COMPLETED"));
        map.put("taskTotal", taskTotal);
        map.put("taskDone", taskDone);
        map.put("taskDoneRate", taskTotal == 0 ? 0 : Math.round(taskDone * 10000.0 / taskTotal) / 100.0);

        // 各任务状态数量明细（用于完成率堆叠进度条）
        Map<String, Long> taskStatusCount = new HashMap<>();
        for (TestTask t : taskMapper.selectList(null)) {
            taskStatusCount.merge(t.getTaskStatus(), 1L, Long::sum);
        }
        map.put("taskStatusCount", taskStatusCount);

        // 报告数
        map.put("reportTotal", reportMapper.selectCount(null));

        return map;
    }

    public List<Map<String, Object>> sampleByCategory() {
        // 按分类统计样品数（含分类名）
        List<SampleCategory> categories = new java.util.ArrayList<>();
        // 简化：返回分类维度的计数，由前端配合展示
        Map<Long, Long> count = new HashMap<>();
        for (Sample s : sampleMapper.selectList(null)) {
            if (s.getCategoryId() != null) {
                count.merge(s.getCategoryId(), 1L, Long::sum);
            }
        }
        return count.entrySet().stream()
                .map(e -> Map.<String, Object>of("categoryId", e.getKey(), "count", e.getValue()))
                .toList();
    }
}
