package com.sampleflow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 交接状态
 */
@Getter
@AllArgsConstructor
public enum TransferStatus {

    PENDING("待接收", "warn"),
    RECEIVED("已接收", "success"),
    REJECTED("已拒绝", "serious");

    private final String label;
    private final String tone;
}
