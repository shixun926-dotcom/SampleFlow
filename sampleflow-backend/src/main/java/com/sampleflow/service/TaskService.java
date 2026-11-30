package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.BusinessException;
import com.sampleflow.entity.Sample;
import com.sampleflow.entity.TestTask;
import com.sampleflow.enums.Priority;
import com.sampleflow.enums.SampleStatus;
import com.sampleflow.enums.TaskStatus;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.mapper.TestTaskMapper;
import com.sampleflow.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 检测任务服务（实验室负责人创建与分配）
 */
@Service
@RequiredArgsConstructor
public class TaskService {

    private final TestTaskMapper taskMapper;
    private final SampleMapper sampleMapper;
    private final CodeGeneratorService codeGenerator;
    private final SampleService sampleService;
    private final AuditService auditService;

    @Transactional
    public TestTask create(TestTask task) {
        task.setId(null);
        task.setTaskCode(codeGenerator.nextTaskCode());
        task.setTaskStatus(TaskStatus.PENDING.name());
        task.setCreateBy(SecurityUtil.currentUserId());
        task.setCreateTime(LocalDateTime.now());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.insert(task);

        // 样品进入待检测
        Sample sample = sampleMapper.selectById(task.getSampleId());
        if (sample.getCurrentStatus().equals(SampleStatus.IN_STORAGE.name())
                || sample.getCurrentStatus().equals(SampleStatus.PENDING_ASSIGN.name())) {
            sampleService.updateStatus(sample.getId(), SampleStatus.PENDING_TEST);
        }
        auditService.log("TASK_CREATE", "task", task.getId(), "创建检测任务 " + task.getTaskCode());
        return task;
    }

    public Page<TestTask> page(int pageNum, int pageSize, String status, Long assigneeId) {
        LambdaQueryWrapper<TestTask> qw = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            qw.eq(TestTask::getTaskStatus, status);
        }
        if (assigneeId != null) {
            qw.eq(TestTask::getAssignedUserId, assigneeId);
        }
        qw.orderByDesc(TestTask::getCreateTime);
        return taskMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }

    /**
     * 检测人员领取任务（待检测 -> 检测中）
     */
    @Transactional
    public void start(Long taskId) {
        TestTask task = getById(taskId);
        if (!SecurityUtil.currentUserId().equals(task.getAssignedUserId())) {
            throw new BusinessException(403, "仅被分配的检测人员可开始任务");
        }
        transition(task, TaskStatus.IN_PROGRESS);

        // 同步样品状态：待检测 -> 检测中
        Sample sample = sampleMapper.selectById(task.getSampleId());
        if (sample != null) {
            SampleStatus current = SampleStatus.valueOf(sample.getCurrentStatus());
            if (current.canTransitTo(SampleStatus.TESTING)) {
                sampleService.updateStatus(sample.getId(), SampleStatus.TESTING);
            }
        }
    }

    public TestTask getById(Long taskId) {
        TestTask t = taskMapper.selectById(taskId);
        if (t == null) {
            throw new BusinessException(404, "任务不存在");
        }
        return t;
    }

    public void transition(TestTask task, TaskStatus target) {
        TaskStatus current = TaskStatus.valueOf(task.getTaskStatus());
        if (!current.canTransitTo(target)) {
            throw new BusinessException("非法的任务状态流转：" + current.getLabel() + " -> " + target.getLabel());
        }
        task.setTaskStatus(target.name());
        task.setUpdateTime(LocalDateTime.now());
        if (target == TaskStatus.COMPLETED) {
            task.setActualFinishTime(LocalDateTime.now());
        }
        taskMapper.updateById(task);
    }

    public void updateStatus(Long taskId, TaskStatus target) {
        transition(getById(taskId), target);
    }

    public void updatePriority(Long taskId, Priority priority) {
        TestTask task = getById(taskId);
        task.setPriority(priority.name());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }
}
