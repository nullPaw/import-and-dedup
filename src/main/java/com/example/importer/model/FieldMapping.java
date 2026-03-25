package com.example.importer.model;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Configuration for mapping one Excel column to one metadata field in the repository.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class FieldMapping {

    /**
     * Header name in the Excel file.
     */
    @JsonProperty("column")
    private String header;

    /**
     * Path of the target metadata field (e.g. "mods.title.main").
     */
    @JsonProperty("field")
    private String path;

    /**
     * Whether this field is mandatory.
     */
    private boolean required;

    /**
     * Regular-expression validator for the cell value.
     */
    private String validator;

    /**
     * Default value to use when cell is empty.
     */
    @JsonProperty("default")
    private String defaultValue;

    /**
     * Additional XML‐attributes to set, as key→value.
     */
    private Map<String, String> attributes;

    /**
     * Character used to split multi-valued cells (e.g. "; ").
     */
    private String delimiter;

    // ─── Getters and Setters ──────────────────────────────────────────────────────

    public String getHeader() {
        return header;
    }

    public void setHeader(String header) {
        this.header = header;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public boolean isRequired() {
        return required;
    }

    public void setRequired(boolean required) {
        this.required = required;
    }

    public String getValidator() {
        return validator;
    }

    public void setValidator(String validator) {
        this.validator = validator;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    public Map<String, String> getAttributes() {
        return attributes;
    }

    public void setAttributes(Map<String, String> attributes) {
        this.attributes = attributes;
    }
    
    // quando non altrimenti definito
    public String getDelimiter() {
        return delimiter;
    }

    public void setDelimiter(String delimiter) {
        this.delimiter = delimiter;
    }
}
