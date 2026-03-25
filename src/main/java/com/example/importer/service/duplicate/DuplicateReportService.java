package com.example.importer.service.duplicate;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.importer.exception.DuplicateCheckException;

/**
 * Service for duplicate detection and report generation.
 */
@Service
public class DuplicateReportService {
    private final DuplicateChecker duplicateChecker;

    public DuplicateReportService(DuplicateChecker duplicateChecker) {
        this.duplicateChecker = duplicateChecker;
    }

    public ReportResult generateReports(List<Map<String, String>> records, String pubType) throws DuplicateCheckException {
        List<Map<String, String>> duplicates = duplicateChecker.checkDuplicates(records);
        Path dupFile = duplicateChecker.writeReport(duplicates, pubType + "_duplicates.xlsx");

        // compute non-duplicates = records - duplicates (by sourceFileName + sourceRowNumber)
        List<Map<String, String>> nonDuplicates = computeNonDuplicates(records, duplicates);
        Path nonDupPath = duplicateChecker.writeNonDuplicateReport(nonDuplicates, pubType + "_non_duplicates.xlsx");

        return new ReportResult(dupFile, nonDupPath);
    }

    private List<Map<String, String>> computeNonDuplicates(List<Map<String, String>> records,
                                                           List<Map<String, String>> duplicates) {
        java.util.Set<String> dupKeys = new java.util.HashSet<>();
        for (Map<String, String> d : duplicates) {
            String key = d.getOrDefault("sourceFileName", "") + "|" + d.getOrDefault("sourceRowNumber", "");
            dupKeys.add(key);
        }
        List<Map<String, String>> nonDuplicates = new ArrayList<>();
        for (Map<String, String> r : records) {
            String key = r.getOrDefault("sourceFileName", "") + "|" + r.getOrDefault("sourceRowNumber", "");
            if (!dupKeys.contains(key)) {
                nonDuplicates.add(r);
            }
        }
        return nonDuplicates;
    }

    public static class ReportResult {
        private final Path duplicatePath;
        private final Path nonDuplicatePath;

        public ReportResult(Path duplicatePath, Path nonDuplicatePath) {
            this.duplicatePath = duplicatePath;
            this.nonDuplicatePath = nonDuplicatePath;
        }

        public Path duplicatePath() {
            return duplicatePath;
        }

        public Path nonDuplicatePath() {
            return nonDuplicatePath;
        }
    }
}
