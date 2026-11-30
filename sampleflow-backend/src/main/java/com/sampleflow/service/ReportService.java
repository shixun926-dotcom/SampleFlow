package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.Sample;
import com.sampleflow.entity.TestReport;
import com.sampleflow.entity.TestReportItem;
import com.sampleflow.entity.TestTask;
import com.sampleflow.enums.SampleStatus;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.mapper.TestReportItemMapper;
import com.sampleflow.mapper.TestReportMapper;
import com.sampleflow.mapper.TestTaskMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 检测报告服务
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private final TestReportMapper reportMapper;
    private final TestReportItemMapper reportItemMapper;
    private final TestTaskMapper taskMapper;
    private final SampleMapper sampleMapper;
    private final CodeGeneratorService codeGenerator;
    private final SampleService sampleService;
    private final AuditService auditService;

    /**
     * 生成报告：样品下所有任务完成后触发
     */
    @Transactional
    public TestReport generate(Long sampleId) {
        Sample sample = sampleMapper.selectById(sampleId);
        if (sample == null) {
            throw new BusinessException(404, "样品不存在");
        }
        // 该样品下所有任务
        List<TestTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<TestTask>()
                .eq(TestTask::getSampleId, sampleId));
        if (tasks.isEmpty()) {
            throw new BusinessException("该样品尚无检测任务");
        }
        boolean allDone = tasks.stream().allMatch(t -> "COMPLETED".equals(t.getTaskStatus()));
        if (!allDone) {
            throw new BusinessException("存在未完成的检测任务，暂不能生成报告");
        }

        TestReport report = new TestReport();
        report.setReportNo(codeGenerator.nextReportCode());
        report.setSampleId(sampleId);
        report.setStatus("GENERATED");
        report.setGeneratedTime(LocalDateTime.now());
        report.setCreateBy(SecurityUtil.currentUserId());
        report.setCreateTime(LocalDateTime.now());
        reportMapper.insert(report);

        for (TestTask task : tasks) {
            TestReportItem item = new TestReportItem();
            item.setReportId(report.getId());
            item.setTaskId(task.getId());
            reportItemMapper.insert(item);
        }

        // 样品归档：若尚未处于「已完成」，则推进（幂等，避免重复生成报告时状态流转冲突）
        SampleStatus current = SampleStatus.valueOf(sample.getCurrentStatus());
        if (current != SampleStatus.COMPLETED && current.canTransitTo(SampleStatus.COMPLETED)) {
            sampleService.updateStatus(sampleId, SampleStatus.COMPLETED);
        }
        auditService.log("REPORT_GENERATE", "sample", sampleId, "生成报告 " + report.getReportNo());
        return report;
    }

    public Page<TestReport> page(int pageNum, int pageSize) {
        return reportMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<TestReport>().orderByDesc(TestReport::getCreateTime));
    }

    public TestReport getById(Long id) {
        return reportMapper.selectById(id);
    }

    public List<TestReportItem> listItems(Long reportId) {
        return reportItemMapper.selectList(new LambdaQueryWrapper<TestReportItem>()
                .eq(TestReportItem::getReportId, reportId));
    }
}
