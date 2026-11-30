package com.sampleflow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 审核状态机
 */
@Getter
@AllArgsConstructor
public enum ReviewStatus {

    APPROVED("审核通过", "success"),
    REJECTED("审核退回", "serious");

    private final String label;
    private final String tone;
}
