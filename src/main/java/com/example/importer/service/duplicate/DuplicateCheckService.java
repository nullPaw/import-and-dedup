package com.example.importer.service.duplicate;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

 /* Service to provide standalone duplicate check functionality.
 * This service wraps the existing {@link DuplicateChecker} component,
 * providing a simplified interface for performing duplicate checks on metadata records.
 * 
 */
@Service
public class DuplicateCheckService {

    private final DuplicateChecker duplicateChecker;

    /**
     * Constructs a DuplicateCheckService with the given DuplicateChecker.
     *
     * @param duplicateChecker the DuplicateChecker component to delegate duplicate checks to
     */
    public DuplicateCheckService(DuplicateChecker duplicateChecker) {
        this.duplicateChecker = duplicateChecker;
    }

    /**
     * Performs a duplicate check on the given list of metadata records.
     *
     * @param records list of metadata records to check for duplicates
     * @return list of records flagged as duplicates
     */
    public List<Map<String, String>> performDuplicateCheck(List<Map<String, String>> records) {
        return duplicateChecker.checkDuplicates(records);
    }
}
