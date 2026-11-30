package com.sampleflow.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sampleflow.common.ApiResult;
import com.sampleflow.entity.TestTask;
import com.sampleflow.enums.Priority;
import com.sampleflow.enums.TaskStatus;
import com.sampleflow.service.TaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 检测任务接口
 */
@RestController
@RequestMapping("/api/task")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','LAB_LEADER')")
    public ApiResult<TestTask> create(@RequestBody TestTask task) {
        return ApiResult.ok(taskService.create(task));
    }

    @GetMapping("/page")
    public ApiResult<Page<TestTask>> page(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) Long assigneeId) {
        return ApiResult.ok(taskService.page(pageNum, pageSize, status, assigneeId));
    }

    @GetMapping("/{id}")
    public ApiResult<TestTask> get(@PathVariable Long id) {
        return ApiResult.ok(taskService.getById(id));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('ADMIN','TESTER')")
    public ApiResult<Void> start(@PathVariable Long id) {
        taskService.start(id);
        return ApiResult.ok();
    }

    @PutMapping("/{id}/priority")
    @PreAuthorize("hasAnyRole('ADMIN','LAB_LEADER')")
    public ApiResult<Void> priority(@PathVariable Long id, @RequestParam String priority) {
        taskService.updatePriority(id, Priority.valueOf(priority));
        return ApiResult.ok();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','LAB_LEADER','REVIEWER')")
    public ApiResult<Void> status(@PathVariable Long id, @RequestParam String status) {
        taskService.updateStatus(id, TaskStatus.valueOf(status));
        return ApiResult.ok();
    }
}
