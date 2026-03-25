package com.example.importer.service.duplicate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.importer.exception.DuplicateCheckException;

public class DuplicateCheckServiceTest {

    private DuplicateChecker duplicateChecker;
    private DuplicateCheckService duplicateCheckService;

    @BeforeEach
    public void setup() {
        duplicateChecker = mock(DuplicateChecker.class);
        duplicateCheckService = new DuplicateCheckService(duplicateChecker);
    }

    @Test
    public void testPerformDuplicateCheck_ReturnsDuplicates() {
        Map<String, String> record = new HashMap<>();
        record.put("mods.title.main", "Title");
        record.put("mods.author", "Author");
        record.put("mods.dateIssued", "2020");
        record.put("mods.type", "Type");

        List<Map<String, String>> inputRecords = List.of(record);
        List<Map<String, String>> expectedDuplicates = List.of(record);

        when(duplicateChecker.checkDuplicates(inputRecords)).thenReturn(expectedDuplicates);

        List<Map<String, String>> actualDuplicates = duplicateCheckService.performDuplicateCheck(inputRecords);

        assertEquals(expectedDuplicates, actualDuplicates);
    }

    @Test
    public void testPerformDuplicateCheck_ThrowsException() {
        Map<String, String> record = new HashMap<>();
        record.put("mods.title.main", "Title");
        record.put("mods.author", "Author");
        record.put("mods.dateIssued", "2020");
        record.put("mods.type", "Type");

        List<Map<String, String>> inputRecords = List.of(record);

        when(duplicateChecker.checkDuplicates(inputRecords)).thenThrow(new DuplicateCheckException("Error", null));

        try {
            duplicateCheckService.performDuplicateCheck(inputRecords);
        } catch (DuplicateCheckException e) {
            assertEquals("Error", e.getMessage());
        }
    }
}
