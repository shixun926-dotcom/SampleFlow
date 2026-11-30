package com.sampleflow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 凭证状态
 */
@Getter
@AllArgsConstructor
public enum CredentialStatus {

    ACTIVE("有效", "success"),
    EXPIRED("已过期", "slate"),
    REVOKED("已撤销", "serious"),
    EXHAUSTED("次数已用尽", "slate");

    private final String label;
    private final String tone;
}
