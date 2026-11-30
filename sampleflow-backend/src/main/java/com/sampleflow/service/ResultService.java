package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.Sample;
import com.sampleflow.entity.TestResult;
import com.sampleflow.entity.TestReview;
import com.sampleflow.entity.TestTask;
import com.sampleflow.enums.ReviewStatus;
import com.sampleflow.enums.SampleStatus;
import com.sampleflow.enums.TaskStatus;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.mapper.TestResultMapper;
import com.sampleflow.mapper.TestReviewMapper;
import com.sampleflow.mapper.TestTaskMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 检测结果与审核服务
 */
@Service
@RequiredArgsConstructor
public class ResultService {

    private final TestResultMapper resultMapper;
    private final TestReviewMapper reviewMapper;
    private final TaskService taskService;
    private final SampleService sampleService;
    private final SampleMapper sampleMapper;
    private final TestTaskMapper taskMapper;
    private final AuditService auditService;

    /**
     * 录入并提交检测结果（版本管理：每次新增记录，不覆盖）
     */
    @Transactional
    public TestResult submit(Long taskId, TestResult result) {
        TestTask task = taskService.getById(taskId);
        if (!SecurityUtil.currentUserId().equals(task.getAssignedUserId())) {
            throw new BusinessException(403, "仅被分配的检测人员可提交结果");
        }
        TaskStatus current = TaskStatus.valueOf(task.getTaskStatus());
        if (current != TaskStatus.IN_PROGRESS && current != TaskStatus.REJECTED) {
            throw new BusinessException("当前任务状态不允许提交结果");
        }

        // 计算版本号：已有最大版本 + 1
        int nextVersion = resultMapper.selectList(new LambdaQueryWrapper<TestResult>()
                        .eq(TestResult::getTaskId, taskId)).stream()
                .mapToInt(TestResult::getVersion).max().orElse(0) + 1;

        result.setId(null);
        result.setTaskId(taskId);
        result.setTesterId(SecurityUtil.currentUserId());
        result.setVersion(nextVersion);
        result.setTestTime(LocalDateTime.now());
        result.setCreateTime(LocalDateTime.now());
        resultMapper.insert(result);

        // 任务进入待审核
        taskService.updateStatus(taskId, TaskStatus.SUBMITTED);
        // 样品进入待审核（仅在可合法流转时推进，多任务场景下可能已处于待审核/检测中）
        Sample sample = sampleMapper.selectById(task.getSampleId());
        if (sample != null) {
            SampleStatus sampleStatus = SampleStatus.valueOf(sample.getCurrentStatus());
            if (sampleStatus.canTransitTo(SampleStatus.PENDING_REVIEW)) {
                sampleService.updateStatus(sample.getId(), SampleStatus.PENDING_REVIEW);
            }
        }
        auditService.log("RESULT_SUBMIT", "task", taskId, "提交检测结果 v" + nextVersion);
        return result;
    }

    public List<TestResult> listByTask(Long taskId) {
        return resultMapper.selectList(new LambdaQueryWrapper<TestResult>()
                .eq(TestResult::getTaskId, taskId)
                .orderByDesc(TestResult::getVersion));
    }

    /**
     * 审核通过
     */
    @Transactional
    public void approve(Long taskId, String comment) {
        TestTask task = taskService.getById(taskId);
        if (!TaskStatus.SUBMITTED.name().equals(task.getTaskStatus())) {
            throw new BusinessException("当前任务不在待审核状态");
        }
        TestResult latest = latestResult(taskId);

        TestReview review = new TestReview();
        review.setTaskId(taskId);
        review.setResultId(latest.getId());
        review.setReviewerId(SecurityUtil.currentUserId());
        review.setReviewStatus(ReviewStatus.APPROVED.name());
        review.setReviewComment(comment);
        review.setReviewTime(LocalDateTime.now());
        reviewMapper.insert(review);

        taskService.updateStatus(taskId, TaskStatus.COMPLETED);
        // 样品推进：仅当该样品下所有检测任务都已完成时，样品才进入「已完成」（可生成报告）
        Sample sample = sampleMapper.selectById(task.getSampleId());
        if (sample != null) {
            boolean allDone = isSampleAllTasksCompleted(task.getSampleId());
            if (allDone) {
                SampleStatus current = SampleStatus.valueOf(sample.getCurrentStatus());
                if (current == SampleStatus.PENDING_REVIEW) {
                    sampleService.updateStatus(sample.getId(), SampleStatus.COMPLETED);
                }
            }
        }
        auditService.log("REVIEW_APPROVE", "task", taskId, "审核通过");
    }

    /**
     * 审核退回
     */
    @Transactional
    public void reject(Long taskId, String comment) {
        TestTask task = taskService.getById(taskId);
        if (!TaskStatus.SUBMITTED.name().equals(task.getTaskStatus())) {
            throw new BusinessException("当前任务不在待审核状态");
        }
        TestResult latest = latestResult(taskId);

        TestReview review = new TestReview();
        review.setTaskId(taskId);
        review.setResultId(latest.getId());
        review.setReviewerId(SecurityUtil.currentUserId());
        review.setReviewStatus(ReviewStatus.REJECTED.name());
        review.setReviewComment(comment);
        review.setReviewTime(LocalDateTime.now());
        reviewMapper.insert(review);

        taskService.updateStatus(taskId, TaskStatus.REJECTED);
        Sample sample = sampleMapper.selectById(task.getSampleId());
        if (sample != null) {
            SampleStatus current = SampleStatus.valueOf(sample.getCurrentStatus());
            if (current.canTransitTo(SampleStatus.REVIEW_REJECTED)) {
                sampleService.updateStatus(sample.getId(), SampleStatus.REVIEW_REJECTED);
            }
        }
        auditService.log("REVIEW_REJECT", "task", taskId, "审核退回：" + comment);
    }

    /**
     * 判断某样品下的所有检测任务是否都已完成（用于推进样品终态）
     */
    private boolean isSampleAllTasksCompleted(Long sampleId) {
        List<TestTask> tasks = taskMapper.selectList(new LambdaQueryWrapper<TestTask>()
                .eq(TestTask::getSampleId, sampleId));
        return !tasks.isEmpty() && tasks.stream()
                .allMatch(t -> TaskStatus.COMPLETED.name().equals(t.getTaskStatus()));
    }

    private TestResult latestResult(Long taskId) {
        return resultMapper.selectList(new LambdaQueryWrapper<TestResult>()
                        .eq(TestResult::getTaskId, taskId)
                        .orderByDesc(TestResult::getVersion))
                .stream().findFirst()
                .orElseThrow(() -> new BusinessException("任务尚无检测结果"));
    }

    public List<TestReview> listReviews(Long taskId) {
        return reviewMapper.selectList(new LambdaQueryWrapper<TestReview>()
                .eq(TestReview::getTaskId, taskId)
                .orderByDesc(TestReview::getReviewTime));
    }
}
