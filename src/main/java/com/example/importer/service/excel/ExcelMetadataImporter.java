package com.example.importer.service.excel;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.example.importer.exception.ExcelParsingException;
import com.example.importer.util.ColumnAliasResolver;

/**
 * Component responsible for parsing Excel files into metadata records.
 * This class reads the first sheet of an Excel (.xlsx) file and, for each data row,
 * builds a map of MODS field paths to cell values using provided mappings.
 * It handles required and optional columns and throws exceptions on errors.
 */
@Component
public class ExcelMetadataImporter {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExcelMetadataImporter.class);

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd");
    private final ColumnAliasResolver aliasResolver;

    public ExcelMetadataImporter() {
        this.aliasResolver = new ColumnAliasResolver("column-aliases.yaml");
    }

    /**
     * Parses the first sheet of the given Excel file and, for each data row,
     * builds a map of MODS field → cell value, using the provided mappings.
     * Each mapping must contain:
     * 
     *  "header" (or "column"): the Excel column name
     *  "path"   (or "field"):  the MODS field path
     *  "required" (true/false): whether the column is mandatory
     * 
     *
     * @param filePath path to the .xlsx file
     * @param mappings list of maps with keys "header"|"column", "path"|"field", and "required"
     * @return list of records, each a Map<modsField,cellValue>
     * @throws ExcelParsingException on I/O error or missing required column
     */
    public List<Map<String, String>> parseExcelFile(String filePath,
                                                    List<Map<String, String>> mappings) {
        List<Map<String, String>> records = new ArrayList<>();
        try (FileInputStream fis = new FileInputStream(Path.of(filePath).toFile());
             Workbook wb = new XSSFWorkbook(fis)) {

            Sheet sheet = wb.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new ExcelParsingException("Missing header row in file: " + filePath);
            }

            // Build a map of header name → column index (case-insensitive, with alias resolution)
            Map<String, Integer> headerIndex = new HashMap<>();
            for (Cell cell : headerRow) {
                if (cell.getCellType() == CellType.STRING) {
                    String headerName = cell.getStringCellValue();
                    if (headerName != null) {
                        // Resolve alias (already normalized to lowercase) and normalize result
                        String resolvedName = aliasResolver.resolve(headerName.toLowerCase().trim());
                        String finalKey = resolvedName.toLowerCase().trim();
                        headerIndex.put(finalKey, cell.getColumnIndex());
                    }
                }
            }

            // Process each data row

            // Process each data row
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;

                Map<String, String> record = new LinkedHashMap<>();
                
                // Add source file information
                record.put("sourceFileName", Path.of(filePath).getFileName().toString());
                record.put("sourceFilePath", Path.of(filePath).toAbsolutePath().toString());
                record.put("sourceRowNumber", String.valueOf(i + 1)); // +1 because Excel rows are 1-indexed
                
                for (Map<String, String> map : mappings) {
                    // fallback: header ← column
                    String columnName = map.getOrDefault("header", map.get("column"));
                    // fallback: path ← field
                    String fieldPath  = map.getOrDefault("path",   map.get("field"));
                    if (columnName == null || fieldPath == null) {
                        throw new ExcelParsingException(
                            "Invalid mapping: each entry needs 'header'/'column' and 'path'/'field'");
                    }

                    boolean required = Boolean.parseBoolean(map.getOrDefault("required", "false"));
                    // Perform case-insensitive lookup (mapping already uses canonical German names)
                    Integer idx = headerIndex.get(columnName.toLowerCase().trim());
                    if (idx == null) {
                        if (required) {
                            throw new ExcelParsingException(
                                "Column '" + columnName + "' not found in Excel file: " + filePath);
                        } else {
                            // optional: if a default value is provided in the mapping, use it
                            String defaultVal = map.get("default");
                            if (defaultVal != null) {
                                record.put(fieldPath, defaultVal);
                            }
                            // otherwise do not add field if column is missing
                            continue;
                        }
                    }

                    Cell cell = row.getCell(idx);
                    String value = getCellValueAsString(cell);
                    // if cell is blank and mapping defines a default, use the default
                    if ((value == null || value.isEmpty()) && map.get("default") != null) {
                        value = map.get("default");
                    }
                    
                    // Check if this field has a delimiter for multi-value splitting
                    String delimiter = map.get("delimiter");
                    if (value == null) {
                        value = "";
                    }
                    if (delimiter != null && !delimiter.isEmpty() && !value.isEmpty()) {
                        // Split the value by delimiter and trim each part
                        String[] parts = value.split(delimiter);
                        List<String> trimmedParts = new ArrayList<>();
                        for (String part : parts) {
                            String trimmed = part.trim();
                            if (!trimmed.isEmpty()) {
                                trimmedParts.add(trimmed);
                            }
                        }
                        // Store as JSON array string for multi-value fields
                        if (trimmedParts.size() > 1) {
                            record.put(fieldPath, String.join(delimiter + " ", trimmedParts));
                            // Also store individual parts for duplicate checking
                            record.put(fieldPath + ".array", trimmedParts.toString());
                        } else if (trimmedParts.size() == 1) {
                            record.put(fieldPath, trimmedParts.get(0));
                        } else {
                            record.put(fieldPath, "");
                        }
                    } else {
                        record.put(fieldPath, value);
                    }
                }

                // Trasformazione post mapping per autore e publicationstyp
                populateAuthorFields(record);

                String pubType = record.getOrDefault("mods.type", "").trim();
                if (!pubType.isEmpty()) {
                    record.put("mods.genre", pubType);
                }

                // Add logging to verify the parsed record
                LOGGER.debug("Parsed record from Excel row {}: {}", i, record);
                records.add(record);
            }

        } catch (IOException e) {
            throw new ExcelParsingException("I/O error reading Excel file: " + filePath, e);
        }
        return records;
    }

    /**
     * Result container for validation: lists of valid and invalid records.
     */
    public static class ValidationResult {
        public final List<Map<String, String>> validRecords;
        public final List<Map<String, String>> invalidRecords; // each invalid record contains an additional key "validationErrors"

        public ValidationResult(List<Map<String, String>> validRecords, List<Map<String, String>> invalidRecords) {
            this.validRecords = validRecords;
            this.invalidRecords = invalidRecords;
        }
    }

    /**
     * Validate parsed records against the provided mappings.
     * Each mapping entry may include 'field' (path), 'required' (true/false) and 'validator' (regex).
     * Records that fail any required/validator check are collected as invalid and annotated with
     * a 'validationErrors' key describing the failure(s). Returns a ValidationResult containing
     * the valid and invalid record lists.
     */
    public ValidationResult validateRecords(List<Map<String, String>> records, List<Map<String, String>> mappings) {
        List<Map<String, String>> valid = new ArrayList<>();
        List<Map<String, String>> invalid = new ArrayList<>();

        // Build validators and required flags by field path
        java.util.Map<String, java.util.regex.Pattern> validators = new java.util.HashMap<>();
        java.util.Set<String> requiredFields = new java.util.HashSet<>();

        for (Map<String, String> m : mappings) {
            String fieldPath = m.getOrDefault("path", m.get("field"));
            if (fieldPath == null) continue;
            String req = m.getOrDefault("required", "false");
            if (Boolean.parseBoolean(req)) requiredFields.add(fieldPath);
            String validator = m.get("validator");
            if (validator != null && !validator.isBlank()) {
                try {
                    validators.put(fieldPath, java.util.regex.Pattern.compile(validator));
                } catch (Exception e) {
                    // If regex is invalid, ignore validator but log
                    LOGGER.warn("Invalid validator regex for field {}: {}", fieldPath, e.getMessage(), e);
                }
            }
        }

        for (Map<String, String> rec : records) {
            List<String> errors = new ArrayList<>();
            for (String field : requiredFields) {
                String val = rec.getOrDefault(field, "");
                if (val == null || val.trim().isEmpty()) {
                    errors.add("Missing required field: " + field);
                }
            }
            for (java.util.Map.Entry<String, java.util.regex.Pattern> ve : validators.entrySet()) {
                String field = ve.getKey();
                java.util.regex.Pattern pat = ve.getValue();
                String val = rec.getOrDefault(field, "");
                if (val != null && !val.trim().isEmpty()) {
                    if (!pat.matcher(val.trim()).matches()) {
                        errors.add("Field '" + field + "' does not match validator: " + pat.pattern());
                    }
                }
            }

            if (errors.isEmpty()) {
                valid.add(rec);
            } else {
                Map<String, String> clone = new java.util.LinkedHashMap<>(rec);
                clone.put("validationErrors", String.join("; ", errors));
                invalid.add(clone);
            }
        }

        return new ValidationResult(valid, invalid);
    }

    /**
     * Parse only specific row numbers from the given Excel file using the provided mappings.
     * The rowNumbers set must contain Excel-style row numbers (1-based), the same format used in
     * records' "sourceRowNumber" values.
     *
     * @param filePath path to the .xlsx file
     * @param mappings list of mapping definitions (header/path/required/default)
     * @param rowNumbers set of 1-based Excel row numbers to parse (e.g. 2..n)
     * @return list of records parsed for the requested rows
     * @throws ExcelParsingException on I/O or parsing errors
     */
    public List<Map<String, String>> parseRowsFromOriginal(String filePath,
                                                            List<Map<String, String>> mappings,
                                                            java.util.Set<Integer> rowNumbers) {
        List<Map<String, String>> records = new ArrayList<>();
        try (FileInputStream fis = new FileInputStream(Path.of(filePath).toFile());
             Workbook wb = new XSSFWorkbook(fis)) {

            Sheet sheet = wb.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new ExcelParsingException("Missing header row in file: " + filePath);
            }

            // Build a map of header name → column index (case-insensitive, with alias resolution)
            Map<String, Integer> headerIndex = new java.util.HashMap<>();
            for (Cell cell : headerRow) {
                if (cell.getCellType() == CellType.STRING) {
                    String headerName = cell.getStringCellValue();
                    if (headerName != null) {
                        // Resolve alias (already normalized to lowercase) and normalize result
                        String resolvedName = aliasResolver.resolve(headerName.toLowerCase().trim());
                        String finalKey = resolvedName.toLowerCase().trim();
                        headerIndex.put(finalKey, cell.getColumnIndex());
                    }
                }
            }

            for (Integer excelRowNum : rowNumbers) {
                if (excelRowNum == null) continue;
                int sheetIndex = excelRowNum - 1; // stored as 1-based
                if (sheetIndex < 1 || sheetIndex > sheet.getLastRowNum()) {
                    // Row may have been removed or out of range; skip with a warning
                    LOGGER.warn("Requested row {} not present in file: {}", excelRowNum, filePath);
                    continue;
                }
                Row row = sheet.getRow(sheetIndex);
                if (row == null) continue;

                Map<String, String> record = new LinkedHashMap<>();
                record.put("sourceFileName", Path.of(filePath).getFileName().toString());
                record.put("sourceFilePath", Path.of(filePath).toAbsolutePath().toString());
                record.put("sourceRowNumber", String.valueOf(excelRowNum));

                for (Map<String, String> map : mappings) {
                    String columnName = map.getOrDefault("header", map.get("column"));
                    String fieldPath  = map.getOrDefault("path",   map.get("field"));
                    if (columnName == null || fieldPath == null) {
                        throw new ExcelParsingException(
                            "Invalid mapping: each entry needs 'header'/'column' and 'path'/'field'");
                    }

                    boolean required = Boolean.parseBoolean(map.getOrDefault("required", "false"));
                    // Perform case-insensitive lookup (aliases already resolved in headerIndex)
                    Integer idx = headerIndex.get(columnName.toLowerCase().trim());
                    if (idx == null) {
                        if (required) {
                            throw new ExcelParsingException(
                                "Column '" + columnName + "' not found in Excel file: " + filePath);
                        } else {
                            // optional: if a default value is provided in the mapping, use it
                            String defaultVal = map.get("default");
                            if (defaultVal != null) {
                                record.put(fieldPath, defaultVal);
                            }
                            // otherwise do not add field if column is missing
                            continue;
                        }
                    }

                    Cell cell = row.getCell(idx);
                    String value = getCellValueAsString(cell);
                    if ((value == null || value.isEmpty()) && map.get("default") != null) {
                        value = map.get("default");
                    }
                    String delimiter = map.get("delimiter");
                    if (value == null) value = "";
                    if (delimiter != null && !delimiter.isEmpty() && !value.isEmpty()) {
                        String[] parts = value.split(delimiter);
                        List<String> trimmedParts = new ArrayList<>();
                        for (String part : parts) {
                            String trimmed = part.trim();
                            if (!trimmed.isEmpty()) trimmedParts.add(trimmed);
                        }
                        if (trimmedParts.size() > 1) {
                            record.put(fieldPath, String.join(delimiter + " ", trimmedParts));
                            record.put(fieldPath + ".array", trimmedParts.toString());
                        } else if (trimmedParts.size() == 1) {
                            record.put(fieldPath, trimmedParts.get(0));
                        } else {
                            record.put(fieldPath, "");
                        }
                    } else {
                        record.put(fieldPath, value);
                    }
                }

                // post-processing same as parseExcelFile
                populateAuthorFields(record);

                String pubType = record.getOrDefault("mods.type", "").trim();
                if (!pubType.isEmpty()) {
                    record.put("mods.genre", pubType);
                }

                LOGGER.debug("Parsed record from Excel row {}: {}", excelRowNum, record);
                records.add(record);
            }

        } catch (IOException e) {
            throw new ExcelParsingException("I/O error reading Excel file: " + filePath, e);
        }
        return records;
    }

    /**
     * Retrieves the value of a cell as a clean string:
     * - If numeric and integral, removes the trailing .0
     * - If date-formatted, formats as yyyy-MM-dd
     * - Otherwise, returns the trimmed string value
     */
    private static String getCellValueAsString(Cell cell) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType();
        switch (type) {
            case STRING:
                return cell.getStringCellValue().trim();

            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return DATE_FORMAT.format(cell.getDateCellValue());
                } else {
                    double d = cell.getNumericCellValue();
                    if (d == (long) d) {
                        return String.valueOf((long) d);
                    } else {
                        return String.valueOf(d);
                    }
                }

            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());

            case FORMULA:
                // Evaluate formula result
                return String.valueOf(cell.getNumericCellValue());

            case BLANK:
            case _NONE:
            case ERROR:
            default:
                return "";
        }
    }

    /**
     * Finds the index of the column named 'name' in the header row,
     * case-insensitive match.
     *
     * @param header the header row
     * @param name   the column name to find
     * @return the column index or -1 if not found
     */
    @SuppressWarnings("unused")
    private int findColumnIndex(Row header, String name) {
        for (Cell cell : header) {
            if (cell.getCellType() == CellType.STRING
                    && cell.getStringCellValue().equalsIgnoreCase(name)) {
                return cell.getColumnIndex();
            }
        }
        return -1;
    }

    private void populateAuthorFields(Map<String, String> record) {
        String author = record.getOrDefault("mods.author", "").trim();
        record.put("mods.author.displayForm", author);

        List<String> authors = splitAuthors(author);
        String primaryAuthor = authors.isEmpty() ? "" : authors.get(0);
        if (primaryAuthor.contains(",")) {
            String[] parts = primaryAuthor.split(",", 2);
            record.put("mods.author.family", parts[0].trim());
            record.put("mods.author.given", parts[1].trim());
        } else {
            record.put("mods.author.family", "");
            record.put("mods.author.given", "");
        }

        record.put("mods.author.names", buildAuthorNamesXml(authors));
    }

    private List<String> splitAuthors(String author) {
        if (author == null || author.isBlank()) {
            return java.util.Collections.emptyList();
        }
        String[] parts = author.split(";");
        List<String> authors = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                authors.add(trimmed);
            }
        }
        if (authors.isEmpty()) {
            authors.add(author.trim());
        }
        return authors;
    }

    private String buildAuthorNamesXml(List<String> authors) {
        if (authors == null || authors.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String author : authors) {
            if (author == null || author.isBlank()) {
                continue;
            }
            String displayForm = author.trim();
            String family = "";
            String given = "";
            if (displayForm.contains(",")) {
                String[] parts = displayForm.split(",", 2);
                family = parts[0].trim();
                given = parts[1].trim();
            }
            sb.append("          <mods:name type=\"personal\" xlink:type=\"simple\">\n")
              .append("            <mods:role>\n")
              .append("              <mods:roleTerm type=\"code\" authority=\"marcrelator\">aut</mods:roleTerm>\n")
              .append("            </mods:role>\n")
              .append("            <mods:displayForm>").append(displayForm).append("</mods:displayForm>\n")
              .append("            <mods:namePart type=\"family\">").append(family).append("</mods:namePart>\n")
              .append("            <mods:namePart type=\"given\">").append(given).append("</mods:namePart>\n")
              .append("          </mods:name>\n");
        }
        return sb.toString();
    }
}
