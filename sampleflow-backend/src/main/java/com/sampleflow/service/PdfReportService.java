package com.sampleflow.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 检测报告 PDF 渲染服务（OpenPDF）。
 *
 * <p>使用 OpenPDF 内置 Adobe CJK 标准字体 {@code STSong-Light / UniGB-UCS2-H}，
 * 无需在项目中嵌入 TTF 字体文件即可正确输出中文。</p>
 */
@Slf4j
@Service
public class PdfReportService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 报告正文字体（中文） */
    private final Font baseFont;
    private final Font titleFont;
    private final Font sectionFont;
    private final Font smallFont;

    public PdfReportService() {
        try {
            // NOT_EMBEDDED：引用阅读器自带 CJK 字体，避免引入数 MB 字体资源
            BaseFont bf = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
            this.baseFont = new Font(bf, 10);
            this.titleFont = new Font(bf, 18, Font.BOLD);
            this.sectionFont = new Font(bf, 12, Font.BOLD);
            this.smallFont = new Font(bf, 8);
        } catch (Exception e) {
            throw new IllegalStateException("PDF 中文字体初始化失败", e);
        }
    }

    /**
     * 渲染检测报告 PDF。
     *
     * @param data 报告数据
     * @return PDF 字节流
     */
    public byte[] render(ReportData data) {
        try {
            Document document = new Document(PageSize.A4, 42, 42, 48, 48);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PdfWriter.getInstance(document, out);
            document.open();

            // 标题
            Paragraph title = new Paragraph("检 测 报 告", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(16);
            document.add(title);

            // 样品基本信息
            document.add(sectionTitle("样品信息"));
            PdfPTable infoTable = new PdfPTable(4);
            infoTable.setWidthPercentage(100);
            infoTable.setWidths(new float[]{15, 35, 15, 35});
            infoTable.getDefaultCell().setPadding(5);
            addInfoRow(infoTable, "报告编号", data.getReportNo(), "样品编号", data.getSampleCode());
            addInfoRow(infoTable, "样品名称", data.getSampleName(), "送检单位", data.getSourceUnit());
            addInfoRow(infoTable, "收样时间", data.getReceivedTime(), "报告时间", data.getGeneratedTime());
            document.add(infoTable);
            document.add(spacer(12));

            // 检测结果明细
            document.add(sectionTitle("检测结果明细"));
            PdfPTable table = new PdfPTable(new float[]{6, 18, 18, 18, 12, 28});
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            addHeaderCell(table, "序号");
            addHeaderCell(table, "任务编号");
            addHeaderCell(table, "检测项目");
            addHeaderCell(table, "检测结果");
            addHeaderCell(table, "单位");
            addHeaderCell(table, "检测方法");

            int index = 1;
            for (ReportRow row : data.getRows()) {
                addBodyCell(table, String.valueOf(index++));
                addBodyCell(table, row.getTaskCode());
                addBodyCell(table, row.getItemName());
                addBodyCell(table, row.getTestValue());
                addBodyCell(table, row.getTestUnit());
                addBodyCell(table, row.getTestMethod());
            }
            document.add(table);
            document.add(spacer(12));

            // 签署信息
            document.add(sectionTitle("签署信息"));
            PdfPTable signTable = new PdfPTable(4);
            signTable.setWidthPercentage(100);
            signTable.setWidths(new float[]{15, 35, 15, 35});
            signTable.getDefaultCell().setPadding(5);
            addInfoRow(signTable, "检测人员", join(data.getTesterNames()), "审核人员", join(data.getReviewerNames()));
            addInfoRow(signTable, "审核状态", data.getReviewStatusText(), "备注", data.getRemark());
            document.add(signTable);

            // 页脚声明
            Paragraph footer = new Paragraph("本报告仅对送检样品负责，未经授权不得复制。", smallFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(24);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            log.error("生成检测报告 PDF 失败", e);
            throw new IllegalStateException("生成检测报告 PDF 失败", e);
        }
    }

    private Paragraph sectionTitle(String text) {
        Paragraph p = new Paragraph(text, sectionFont);
        p.setSpacingBefore(6);
        p.setSpacingAfter(6);
        return p;
    }

    private Paragraph spacer(float height) {
        Paragraph p = new Paragraph();
        p.setSpacingAfter(height);
        return p;
    }

    private void addInfoRow(PdfPTable table, String label1, String value1, String label2, String value2) {
        addLabelCell(table, label1);
        addValueCell(table, value1);
        addLabelCell(table, label2);
        addValueCell(table, value2);
    }

    private void addLabelCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, baseFont));
        cell.setBackgroundColor(new java.awt.Color(240, 243, 247));
        cell.setPadding(5);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private void addValueCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, baseFont));
        cell.setPadding(5);
        table.addCell(cell);
    }

    private void addHeaderCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, sectionFont));
        cell.setBackgroundColor(new java.awt.Color(226, 232, 240));
        cell.setPadding(5);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private void addBodyCell(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, baseFont));
        cell.setPadding(5);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private String join(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "-";
        }
        return String.join("、", values);
    }

    /**
     * 报告渲染数据
     */
    public static class ReportData {
        private String reportNo;
        private String sampleCode;
        private String sampleName;
        private String sourceUnit;
        private String receivedTime;
        private String generatedTime;
        private String reviewStatusText;
        private String remark;
        private List<ReportRow> rows = List.of();
        private List<String> testerNames = List.of();
        private List<String> reviewerNames = List.of();

        public String getReportNo() { return reportNo; }
        public void setReportNo(String reportNo) { this.reportNo = reportNo; }
        public String getSampleCode() { return sampleCode; }
        public void setSampleCode(String sampleCode) { this.sampleCode = sampleCode; }
        public String getSampleName() { return sampleName; }
        public void setSampleName(String sampleName) { this.sampleName = sampleName; }
        public String getSourceUnit() { return sourceUnit; }
        public void setSourceUnit(String sourceUnit) { this.sourceUnit = sourceUnit; }
        public String getReceivedTime() { return receivedTime; }
        public void setReceivedTime(String receivedTime) { this.receivedTime = receivedTime; }
        public String getGeneratedTime() { return generatedTime; }
        public void setGeneratedTime(String generatedTime) { this.generatedTime = generatedTime; }
        public String getReviewStatusText() { return reviewStatusText; }
        public void setReviewStatusText(String reviewStatusText) { this.reviewStatusText = reviewStatusText; }
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
        public List<ReportRow> getRows() { return rows; }
        public void setRows(List<ReportRow> rows) { this.rows = rows; }
        public List<String> getTesterNames() { return testerNames; }
        public void setTesterNames(List<String> testerNames) { this.testerNames = testerNames; }
        public List<String> getReviewerNames() { return reviewerNames; }
        public void setReviewerNames(List<String> reviewerNames) { this.reviewerNames = reviewerNames; }
    }

    /**
     * 报告明细行
     */
    public static class ReportRow {
        private String taskCode;
        private String itemName;
        private String testValue;
        private String testUnit;
        private String testMethod;

        public String getTaskCode() { return taskCode; }
        public void setTaskCode(String taskCode) { this.taskCode = taskCode; }
        public String getItemName() { return itemName; }
        public void setItemName(String itemName) { this.itemName = itemName; }
        public String getTestValue() { return testValue; }
        public void setTestValue(String testValue) { this.testValue = testValue; }
        public String getTestUnit() { return testUnit; }
        public void setTestUnit(String testUnit) { this.testUnit = testUnit; }
        public String getTestMethod() { return testMethod; }
        public void setTestMethod(String testMethod) { this.testMethod = testMethod; }
    }
}
