package com.example.importer.testutil;

import java.io.FileOutputStream;
import java.io.IOException;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Utility class to create a test Excel file with German headers for testing
 */
public class TestExcelCreator {
    
    public static void createTestExcel(String filePath) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Test Data");
            
            // Create header row with German headers
            Row headerRow = sheet.createRow(0);
            headerRow.createCell(0).setCellValue("Titel");
            headerRow.createCell(1).setCellValue("Autoren");
            headerRow.createCell(2).setCellValue("Erscheinungsjahr");
            headerRow.createCell(3).setCellValue("Publikationstyp");
            headerRow.createCell(4).setCellValue("Lizenz");
            
            // Create test data rows
            Row row1 = sheet.createRow(1);
            row1.createCell(0).setCellValue("Test Bachelor Thesis");
            row1.createCell(1).setCellValue("Max Mustermann");
            row1.createCell(2).setCellValue("2023");
            row1.createCell(3).setCellValue("bachelor_thesis");
            row1.createCell(4).setCellValue("rights_reserved");
            
            Row row2 = sheet.createRow(2);
            row2.createCell(0).setCellValue("Another Research Work");
            row2.createCell(1).setCellValue("Anna Schmidt; Peter Weber");
            row2.createCell(2).setCellValue("2024");
            row2.createCell(3).setCellValue("master_thesis");
            row2.createCell(4).setCellValue("cc_by");
            
            // Auto-size columns
            for (int i = 0; i < 5; i++) {
                sheet.autoSizeColumn(i);
            }
            
            // Write to file
            try (FileOutputStream fos = new FileOutputStream(filePath)) {
                workbook.write(fos);
            }
        }
    }
}
