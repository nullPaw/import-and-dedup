package com.example.importer.model;

/** 
 * DTO (Data Transfer Object) holding paths to the import log, (optional) duplicate report, and (optional) Excel import report.
 * 
 * logPath: Path to the import log file.
 * duplicatePath: Path to the duplicate report file.
 * excelReportPath: Path to the Excel import report file containing imported metadata and URLs.
 * 
 */
public record ImportResult(String logPath, String duplicatePath, String excelReportPath) {}
