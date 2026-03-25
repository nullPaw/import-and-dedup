package com.example.importer.model;

import java.util.Map;

public final class RecordContext {
    private final String sourceFileName;
    private final String sourceRowNumber;

    private RecordContext(String sourceFileName, String sourceRowNumber) {
        this.sourceFileName = sourceFileName;
        this.sourceRowNumber = sourceRowNumber;
    }

    public static RecordContext from(Map<String, String> rec) {
        String fileName = rec.getOrDefault("sourceFileName", "?");
        String rowNumber = rec.getOrDefault("sourceRowNumber", "?");
        return new RecordContext(fileName, rowNumber);
    }

    public String toLogContext() {
        return " sourceFileName=" + sourceFileName + " sourceRowNumber=" + sourceRowNumber;
    }

    @Override
    public String toString() {
        return "RecordContext{" + "sourceFileName='" + sourceFileName + '\'' + ", sourceRowNumber='" + sourceRowNumber + '\'' + '}';
    }
}
