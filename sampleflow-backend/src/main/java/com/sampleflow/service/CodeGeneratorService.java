package com.sampleflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sampleflow.entity.Sample;
import com.sampleflow.entity.TestReport;
import com.sampleflow.entity.TestTask;
import com.sampleflow.mapper.SampleMapper;
import com.sampleflow.mapper.TestReportMapper;
import com.sampleflow.mapper.TestTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

/**
 * 业务编号生成服务
 * 样品编号：SMP + yyyyMMdd + 4 位流水号
 * 任务编号：TSK + yyyyMMdd + 4 位流水号
 * 报告编号：RPT + yyyyMMdd + 4 位流水号
 *
 * <p>编号策略：以当天数据库中已有最大流水号为基准递增，进程内用 AtomicInteger
 * 避免并发重复，进程重启后从数据库真实最大值继续（而非从头计数）。
 * 数据库唯一约束作为最终兜底，极端并发冲突时由上层重试。</p>
 */
@Service
@RequiredArgsConstructor
public class CodeGeneratorService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final int DATE_LEN = 8; // yyyyMMdd 长度

    private final SampleMapper sampleMapper;
    private final TestTaskMapper taskMapper;
    private final TestReportMapper reportMapper;

    private final AtomicInteger sampleSeq = new AtomicInteger(0);
    private final AtomicInteger taskSeq = new AtomicInteger(0);
    private final AtomicInteger reportSeq = new AtomicInteger(0);

    private String today = "";

    public String nextSampleCode() {
        return next("SMP", sampleSeq, () -> maxSeq(sampleMapper.selectList(
                new LambdaQueryWrapper<Sample>().likeRight(Sample::getSampleCode, "SMP" + todayStr()))));
    }

    public String nextTaskCode() {
        return next("TSK", taskSeq, () -> maxSeq(taskMapper.selectList(
                new LambdaQueryWrapper<TestTask>().likeRight(TestTask::getTaskCode, "TSK" + todayStr()))));
    }

    public String nextReportCode() {
        return next("RPT", reportSeq, () -> maxSeq(reportMapper.selectList(
                new LambdaQueryWrapper<TestReport>().likeRight(TestReport::getReportNo, "RPT" + todayStr()))));
    }

    /**
     * 生成编号：以当天数据库最大流水号为基准 + 进程内递增序号，跨天自动重置。
     */
    private synchronized String next(String prefix, AtomicInteger seq, LongSupplier maxSupplier) {
        String d = todayStr();
        if (!d.equals(today)) {
            today = d;
            seq.set(0);
        }
        long base = maxSupplier.getAsLong();
        int s = seq.incrementAndGet();
        return prefix + d + String.format("%04d", base + s);
    }

    private String todayStr() {
        return LocalDate.now().format(FMT);
    }

    /**
     * 从编号列表中解析最大流水号（编号格式：前缀 + 8 位日期 + 流水号）
     */
    private long maxSeq(List<?> list) {
        long max = 0;
        for (Object obj : list) {
            String code = null;
            if (obj instanceof Sample s) {
                code = s.getSampleCode();
            } else if (obj instanceof TestTask t) {
                code = t.getTaskCode();
            } else if (obj instanceof TestReport r) {
                code = r.getReportNo();
            }
            if (code != null && code.length() > DATE_LEN) {
                String seqPart = code.substring(code.length() - 4); // 取末尾 4 位流水号
                try {
                    max = Math.max(max, Long.parseLong(seqPart));
                } catch (NumberFormatException ignored) {
                    // 忽略异常编号
                }
            }
        }
        return max;
    }
}
