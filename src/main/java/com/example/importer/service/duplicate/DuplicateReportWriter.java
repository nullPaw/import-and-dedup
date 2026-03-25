package com.example.importer.service.duplicate;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.example.importer.exception.DuplicateCheckException;

@Component
public class DuplicateReportWriter {

    private static final Logger logger = LoggerFactory.getLogger(DuplicateReportWriter.class);
    private static final List<String> STANDARD_COLUMNS = List.of(
        "sourceFileName",
        "sourceRowNumber",
        "mods.title",
        "mods.author",
        "mods.yearIssued",
        "mods.type"
    );
    private static final List<String> EXCLUDED_KEYS = Collections.unmodifiableList(Arrays.asList(
        "duplicateType", "duplicateIds", "duplicateQueryUrl",
        "mods.author.displayForm", "mods.author.family", "mods.author.given", "mods.author.names"
    ));

    public Path writeDuplicates(List<Map<String, String>> duplicates, String filename) {
        return writeReport(duplicates, filename, "Duplicates", "No duplicates found", true);
    }

    public Path writeNonDuplicates(List<Map<String, String>> records, String filename) {
        return writeReport(records, filename, "NonDuplicates", "No non-duplicate records found", false);
    }

    private Path writeReport(List<Map<String, String>> records,
                             String filename,
                             String sheetName,
                             String emptyMessage,
                             boolean includeDuplicateColumns) {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet(sheetName);
            Row headerRow = sheet.createRow(0);
            if (records != null && !records.isEmpty()) {
                Map<String, String> first = records.get(0);

                List<String> orderedKeys = new ArrayList<>();
                for (String column : STANDARD_COLUMNS) {
                    if (first.containsKey(column)) {
                        orderedKeys.add(column);
                    }
                }
                for (String key : first.keySet()) {
                    if (!STANDARD_COLUMNS.contains(key) && !EXCLUDED_KEYS.contains(key)) {
                        orderedKeys.add(key);
                    }
                }

                if (includeDuplicateColumns) {
                    orderedKeys.add("duplicateType");
                    orderedKeys.add("duplicateIds");
                    orderedKeys.add("duplicateQueryUrl");
                }

                int columnIndex = 0;
                for (String key : orderedKeys) {
                    headerRow.createCell(columnIndex++).setCellValue(key);
                }

                int rowIndex = 1;
                for (Map<String, String> rec : records) {
                    Row row = sheet.createRow(rowIndex++);
                    columnIndex = 0;
                    for (String key : orderedKeys) {
                        row.createCell(columnIndex++).setCellValue(rec.getOrDefault(key, ""));
                    }
                }
            } else {
                headerRow.createCell(0).setCellValue("Message");
                Row row = sheet.createRow(1);
                row.createCell(0).setCellValue(emptyMessage);
                logger.info(emptyMessage);
            }

            Path outputDir = Paths.get("reports", "dubCheckReports");
            if (!Files.exists(outputDir)) {
                Files.createDirectories(outputDir);
            }
            Path filePath = outputDir.resolve(filename);
            try (FileOutputStream fos = new FileOutputStream(filePath.toFile())) {
                workbook.write(fos);
            }
            return filePath;
        } catch (IOException e) {
            throw new DuplicateCheckException("Failed to write report Excel file", e);
        }
    }
}
