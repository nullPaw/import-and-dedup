package com.example.importer.service.excel;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Component responsible for exporting results to Excel files.
 * Provides functionality to export metadata records and import reports with URLs.
 */
@Component
public class ExcelReportExporter {

    /**
     * Exports a list of records (maps of field to value) to an Excel file.
     * The columns are derived from the union of all keys in the records.
     *
     * @param records list of maps representing rows to export
     * @param outputFilePath path to the output Excel file
     * @throws IOException if writing the file fails
     */
    public void exportToExcel(List<Map<String, String>> records, String outputFilePath) throws IOException {
        exportToExcel(records, outputFilePath, "Results");
    }

    /**
     * Exports a list of records to an Excel file with a custom sheet name.
     *
     * @param records list of maps representing rows to export
     * @param outputFilePath path to the output Excel file
     * @param sheetName name of the Excel sheet
     * @throws IOException if writing the file fails
     */
    public void exportToExcel(List<Map<String, String>> records, String outputFilePath, String sheetName) throws IOException {
        if (records == null || records.isEmpty()) {
            throw new IllegalArgumentException("No records to export");
        }

        // Create parent directories if they do not exist
        java.nio.file.Path parentDir = java.nio.file.Paths.get(outputFilePath).getParent();
        if (parentDir != null && !java.nio.file.Files.exists(parentDir)) {
            java.nio.file.Files.createDirectories(parentDir);
        }

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet(sheetName);

            // Collect all unique keys for header columns, preserving order
            Set<String> headers = new LinkedHashSet<>();
            for (Map<String, String> record : records) {
                headers.addAll(record.keySet());
            }

            // Create header row
            Row headerRow = sheet.createRow(0);
            int colIndex = 0;
            for (String header : headers) {
                Cell cell = headerRow.createCell(colIndex++);
                cell.setCellValue(header);
            }

            // Create data rows
            int rowIndex = 1;
            for (Map<String, String> record : records) {
                Row row = sheet.createRow(rowIndex++);
                colIndex = 0;
                for (String header : headers) {
                    Cell cell = row.createCell(colIndex++);
                    String value = record.getOrDefault(header, "");
                    cell.setCellValue(value);
                }
            }

            // Autosize columns
            for (int i = 0; i < headers.size(); i++) {
                sheet.autoSizeColumn(i);
            }

            // Write to file
            try (FileOutputStream fos = new FileOutputStream(outputFilePath)) {
                workbook.write(fos);
            }
        }
    }
}
