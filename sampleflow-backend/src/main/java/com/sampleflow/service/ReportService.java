package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.Sample;
import com.sampleflow.entity.SysUser;
import com.sampleflow.entity.TestItem;
import com.sampleflow.entity.TestReport;
import com.sampleflow.entity.TestReportItem;
import com.sampleflow.entity.TestResult;
import com.sampleflow.entity.TestReview;
import com.sampleflow.entity.TestTask;
import com.sampleflow.enums.ReviewStatus;
import com.sampleflow.enums.SampleStatus;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.mapper.SysUserMapper;
import com.sampleflow.mapper.TestItemMapper;
import com.sampleflow.mapper.TestReportItemMapper;
import com.sampleflow.mapper.TestReportMapper;
import com.sampleflow.mapper.TestResultMapper;
import com.sampleflow.mapper.TestReviewMapper;
import com.sampleflow.mapper.TestTaskMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 检测报告服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final TestReportMapper reportMapper;
    private final TestReportItemMapper reportItemMapper;
    private final TestTaskMapper taskMapper;
    private final SampleMapper sampleMapper;
    private final CodeGeneratorService codeGenerator;
    private final SampleService sampleService;
    private final AuditService auditService;
    private final PdfReportService pdfReportService;
    private final FileStorageService fileStorageService;
    private final TestResultMapper resultMapper;
    private final TestReviewMapper reviewMapper;
    private final TestItemMapper testItemMapper;
    private final SysUserMapper userMapper;

    /**
     * 生成报告：样品下所有任务完成后触发，同时产出 PDF 文件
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

        // 先组装渲染数据并产出 PDF；失败则不写入报告记录，避免产生无文件的空报告
        PdfReportService.ReportData reportData = buildReportData(sample, tasks);
        byte[] pdf = pdfReportService.render(reportData);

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

        // 上传 PDF 并回写文件路径（OSS / 本地双模式由 FileStorageService 决定）
        try {
            FileStorageService.FileStorageResult stored =
                    fileStorageService.upload(pdf, "report", report.getReportNo() + ".pdf");
            report.setReportPath(stored.url());
            reportMapper.updateById(report);
        } catch (IOException e) {
            log.error("报告 PDF 上传失败，reportNo={}", report.getReportNo(), e);
            throw new BusinessException("报告文件上传失败，请稍后重试");
        }

        // 样品归档：若尚未处于「已完成」，则推进（幂等，避免重复生成报告时状态流转冲突）
        SampleStatus current = SampleStatus.valueOf(sample.getCurrentStatus());
        if (current != SampleStatus.COMPLETED && current.canTransitTo(SampleStatus.COMPLETED)) {
            sampleService.updateStatus(sampleId, SampleStatus.COMPLETED);
        }
        auditService.log("REPORT_GENERATE", "sample", sampleId, "生成报告 " + report.getReportNo());
        return report;
    }

    /**
     * 组装 PDF 渲染数据：样品信息 + 每个任务的最新结果明细 + 签署信息
     */
    private PdfReportService.ReportData buildReportData(Sample sample, List<TestTask> tasks) {
        PdfReportService.ReportData data = new PdfReportService.ReportData();
        data.setSampleCode(sample.getSampleCode());
        data.setSampleName(sample.getSampleName());
        data.setSourceUnit(sample.getSourceUnit());
        data.setReceivedTime(sample.getReceivedTime() == null ? "-" : sample.getReceivedTime().format(TIME_FORMAT));
        data.setGeneratedTime(LocalDateTime.now().format(TIME_FORMAT));
        data.setRemark(sample.getSampleDescription() == null || sample.getSampleDescription().isBlank()
                ? "-" : sample.getSampleDescription());

        List<PdfReportService.ReportRow> rows = new ArrayList<>();
        List<String> testerNames = new ArrayList<>();
        List<String> reviewerNames = new ArrayList<>();
        Map<String, Integer> reviewStatusCount = new LinkedHashMap<>();

        for (TestTask task : tasks) {
            // 每个任务取最大版本的结果，避免把被退回的历史版本写入正式报告
            TestResult result = resultMapper.selectOne(new LambdaQueryWrapper<TestResult>()
                    .eq(TestResult::getTaskId, task.getId())
                    .orderByDesc(TestResult::getVersion)
                    .last("LIMIT 1"));
            if (result == null) {
                continue;
            }

            PdfReportService.ReportRow row = new PdfReportService.ReportRow();
            row.setTaskCode(task.getTaskCode());
            row.setTestValue(result.getTestValue());
            row.setTestUnit(result.getTestUnit());
            row.setTestMethod(result.getTestMethod());

            TestItem item = task.getTestItemId() == null ? null : testItemMapper.selectById(task.getTestItemId());
            row.setItemName(item == null ? "-" : item.getItemName());
            if (result.getTestUnit() == null || result.getTestUnit().isBlank()) {
                row.setTestUnit(item == null || item.getDefaultUnit() == null ? "-" : item.getDefaultUnit());
            }
            if (result.getTestMethod() == null || result.getTestMethod().isBlank()) {
                row.setTestMethod(item == null || item.getDefaultMethod() == null ? "-" : item.getDefaultMethod());
            }
            rows.add(row);

            String testerName = resolveUserName(result.getTesterId());
            if (testerName != null && !testerNames.contains(testerName)) {
                testerNames.add(testerName);
            }

            // 审核记录
            TestReview review = reviewMapper.selectOne(new LambdaQueryWrapper<TestReview>()
                    .eq(TestReview::getTaskId, task.getId())
                    .orderByDesc(TestReview::getReviewTime)
                    .last("LIMIT 1"));
            if (review != null) {
                String reviewerName = resolveUserName(review.getReviewerId());
                if (reviewerName != null && !reviewerNames.contains(reviewerName)) {
                    reviewerNames.add(reviewerName);
                }
                reviewStatusCount.merge(review.getReviewStatus(), 1, Integer::sum);
            }
        }

        data.setRows(rows);
        data.setTesterNames(testerNames);
        data.setReviewerNames(reviewerNames);
        data.setReviewStatusText(buildReviewStatusText(reviewStatusCount));
        return data;
    }

    /**
     * 汇总审核状态文案：全部通过 / 部分通过 / 存在退回
     */
    private String buildReviewStatusText(Map<String, Integer> counter) {
        if (counter.isEmpty()) {
            return "-";
        }
        int approved = counter.getOrDefault(ReviewStatus.APPROVED.name(), 0);
        int rejected = counter.getOrDefault(ReviewStatus.REJECTED.name(), 0);
        if (rejected > 0) {
            return "存在退回（通过 " + approved + " 项 / 退回 " + rejected + " 项）";
        }
        return "全部通过（" + approved + " 项）";
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        return user.getRealName() == null || user.getRealName().isBlank() ? user.getUsername() : user.getRealName();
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

    /**
     * 读取报告 PDF 内容，供下载接口返回。
     *
     * @param reportId 报告 ID
     * @return PDF 字节流
     */
    public byte[] readPdf(Long reportId) {
        TestReport report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new BusinessException(404, "报告不存在");
        }
        if (report.getReportPath() == null || report.getReportPath().isBlank()) {
            throw new BusinessException("该报告尚未生成文件");
        }
        try {
            return fileStorageService.read(report.getReportPath());
        } catch (IOException e) {
            log.error("读取报告文件失败，reportId={}", reportId, e);
            throw new BusinessException("报告文件读取失败，请稍后重试");
        }
    }
}
