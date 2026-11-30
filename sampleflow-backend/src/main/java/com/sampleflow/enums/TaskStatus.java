package com.sampleflow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 检测任务状态机
 */
@Getter
@AllArgsConstructor
public enum TaskStatus {

    PENDING("待检测", "slate"),
    IN_PROGRESS("检测中", "info"),
    SUBMITTED("待审核", "warn"),
    REJECTED("已退回", "serious"),
    COMPLETED("已完成", "success");

    private final String label;
    private final String tone;

    public boolean canTransitTo(TaskStatus target) {
        return switch (this) {
            case PENDING -> target == IN_PROGRESS;
            case IN_PROGRESS -> target == SUBMITTED;
            case SUBMITTED -> target == COMPLETED || target == REJECTED;
            case REJECTED -> target == IN_PROGRESS || target == SUBMITTED;
            case COMPLETED -> false;
        };
    }
}
