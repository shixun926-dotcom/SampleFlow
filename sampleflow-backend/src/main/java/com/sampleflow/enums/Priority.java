package com.sampleflow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 任务优先级
 */
@Getter
@AllArgsConstructor
public enum Priority {

    LOW("低", "slate"),
    NORMAL("普通", "info"),
    HIGH("高", "warn"),
    URGENT("紧急", "serious");

    private final String label;
    private final String tone;
}
