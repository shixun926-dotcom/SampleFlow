package com.sampleflow.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 样品生命周期状态机（文档 5.4 落地）
 * 待登记 → 待入库 → 库存中 → 待分配 → 待检测 → 检测中 → 待审核 → 已完成
 *                                    ↕
 *                                  审核退回
 */
@Getter
@AllArgsConstructor
public enum SampleStatus {

    PENDING_REGISTER("待登记", "slate"),
    PENDING_STORAGE("待入库", "slate"),
    IN_STORAGE("库存中", "slate"),
    PENDING_ASSIGN("待分配", "slate"),
    PENDING_TEST("待检测", "info"),
    TESTING("检测中", "info"),
    PENDING_REVIEW("待审核", "warn"),
    REVIEW_REJECTED("审核退回", "serious"),
    COMPLETED("已完成", "success");

    private final String label;
    /** 语义色类别：success/warn/serious/crit/info/slate */
    private final String tone;

    /** 是否允许从当前状态迁移到目标状态 */
    public boolean canTransitTo(SampleStatus target) {
        return switch (this) {
            case PENDING_REGISTER -> target == PENDING_STORAGE;
            case PENDING_STORAGE -> target == IN_STORAGE;
            // 库存中可到「待分配」，也可直接到「待检测」（创建任务即完成分配，二者为连续动作）
            case IN_STORAGE -> target == PENDING_ASSIGN || target == PENDING_TEST;
            case PENDING_ASSIGN -> target == PENDING_TEST;
            case PENDING_TEST -> target == TESTING;
            case TESTING -> target == PENDING_REVIEW;
            case PENDING_REVIEW -> target == COMPLETED || target == REVIEW_REJECTED;
            case REVIEW_REJECTED -> target == TESTING || target == PENDING_REVIEW;
            case COMPLETED -> false;
        };
    }
}
