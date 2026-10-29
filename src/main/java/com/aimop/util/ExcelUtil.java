package com.aimop.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.streaming.SXSSFCell;
import org.apache.poi.xssf.streaming.SXSSFRow;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.slf4j.MDC;

import java.util.List;

/**
 * Excel 导出工具（基于 SXSSF 流式写入）
 *
 * <p><b>【为什么用 SXSSF 而不是 XSSF】</b>
 * <ul>
 *   <li>XSSF：整个工作簿的 XML 树都在内存里，10万行数据内存可能几百 MB → OOM</li>
 *   <li>SXSSF：滑动窗口，只保留最近 N 行在内存，其余自动刷到临时文件 → 内存占用恒定</li>
 * </ul>
 *
 * <p><b>【用完必须 dispose()】</b>
 * SXSSF 会创建临时文件，不 dispose 会残留垃圾文件。
 *
 * <p><b>【为什么不做成通用工具类】</b>
 * 每个业务的表头和列定义不一样，这里只封装"创建 workbook / 写表头 / 写数据行"，
 * 业务特有的逻辑留在 Service 里。
 */
@Slf4j
public class ExcelUtil {

    public ExcelUtil() {
    }

    /**
     * 设置滑动窗口的大小 即内存中保留的行数
     */
    private static final int WINDOW_SIZE = 100;

    /**
     * 创建一个流式 workbook
     */
    public static SXSSFWorkbook createWorkbook() {
        return new SXSSFWorkbook(WINDOW_SIZE);
    }

    /**
     * 创建一个带样式的工作表格
     */
    public static Sheet createSheet(SXSSFWorkbook workbook, String sheetName, List<String> headers) {
        //  创建sheet
        SXSSFSheet sheet = workbook.createSheet(sheetName);
        //  确定 表头的样式
        CellStyle headerStyle = workbook.createCellStyle();
        //  字体样式
        Font font = workbook.createFont();
        //  加粗
        font.setBold(true);
        //  字体高度
        font.setFontHeightInPoints((short) 12);
        headerStyle.setFont(font);
        //  设置单元格的水平对齐类型 居中
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        //  设置单元格背景颜色
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        //  单元格颜色填充方案 完全填充
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        //  设置单元格边框的样式 细线边框
        headerStyle.setBorderBottom(BorderStyle.THIN);
        //  取出首行
        SXSSFRow headerRow = sheet.createRow(0);
        for (int i = 0; i < headers.size(); i++) {
            //  取出首行的每一个单元格
            SXSSFCell cell = headerRow.createCell(i);
            //  设置单元格的值
            cell.setCellValue(headers.get(i));
            //  设置单元格的样式
            cell.setCellStyle(headerStyle);
        }
        return sheet;
    }

    /**
     * 写行数据
     *
     * @param sheet    工作表
     * @param rowIndex 行号
     * @param values   单元格数据
     */
    public static void writeRow(Sheet sheet, int rowIndex, Object... values) {
        //  创建行
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            Object v = values[i];
            if (v == null) {
                cell.setBlank();
            } else if (v instanceof Number a) {
                cell.setCellValue(a.doubleValue());
            } else if (v instanceof Boolean a) {
                cell.setCellValue(a);
            } else {
                cell.setCellValue(v.toString());
            }
        }
    }

    /**
     * 设置列宽
     */
    public static void setColumnWidth(Sheet sheet, int columIndex, int width){
        sheet.setColumnWidth(columIndex, width * 256);
    }
    /**
     * 重要 一定要释放 临时文件,
     * 使用 SXSSF方式 会创建临时文件 不清理会有残留
     */
    public static void dispose(SXSSFWorkbook workbook){
        if (workbook != null){
            try{
                workbook.dispose();
            }catch (Exception e){
                //  异常捕获仅打印日志 不进行后续处理 不能影响主流程
                log.error("SXSSF临时文件清理失败 | traceId={} | errorMessage={}", MDC.get("traceId"), e.getMessage(), e);
            }
        }
    }

}
