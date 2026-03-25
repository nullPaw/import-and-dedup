# Metadata Importer CLI - Detailed Usage Guide

## Preparing Excel Files

- Excel files must be in `.xlsx` format.
- The first sheet is used for import.
- The first row should contain column headers.
- Each subsequent row represents one metadata record.
- Required columns must be present; optional columns can be omitted.

### Flexible Column Names (Column Alias System)

The system automatically recognizes and translates column names in multiple languages:

**Supported Languages and Variations:**
- **English**: "Title", "Author", "Year", "Publisher", "Abstract", "Keywords", "License", etc.
- **German**: "Titel", "Autor", "Jahr", "Verlag", "Zusammenfassung", "Schlagwörter", "Lizenz", etc.
- **Italian**: "Titolo", "Autore", "Anno", "Editore", "Riassunto", "Parole chiave", "Licenza", etc.

**Features:**
- Case-insensitive: "TITLE", "Title", "title" are all recognized
- Automatically translates to canonical German names used in mapping files
- No need to rename Excel columns—just use natural language column names

**Examples:**
| Excel Column | System Recognizes As | Used In Mapping |
|--------------|---------------------|-----------------|
| Title | Titel | Mapping file uses "Titel" |
| AUTHOR | Autoren | Mapping file uses "Autoren" |
| year | Erscheinungsjahr | Mapping file uses "Erscheinungsjahr" |
| Titolo (Italian) | Titel | Mapping file uses "Titel" |

For the complete list of supported aliases, see the configuration file `src/main/resources/column-aliases.yaml`.

## Mapping Configuration Files

- Located in `src/main/resources/mappings/`.
- Each YAML file corresponds to a publication type (e.g., `bachelor_thesis.yaml`).
- Defines how Excel columns map to MODS metadata fields.
- The CLI lists available publication types based on these files.
- Column names in mappings use canonical German names (e.g., "Titel", "Autoren", "Erscheinungsjahr").
- The **Column Alias System** automatically translates Excel column names in any language to these canonical names.

Related configuration:
- **`column-aliases.yaml`**: Defines all supported column name variations and their canonical equivalents
- **`type-labels.yaml`**: Provides user-friendly display names for publication types in CLI menus
- **`type-normalization.yaml`**: Normalizes publication type values applied during import

## Running the Application

Launch the CLI as described in [README.md](README.md):

```bash
java -jar target/metadata-importer-0.0.1-SNAPSHOT.jar
```

### Safe Defaults and Local Overrides

The default repository configuration is safe for first runs:

- `mycore.import.dry-run=true`
- Placeholder local endpoints in `src/main/resources/application.properties`

To run against real services, create a local override:

1. Copy `application-local-example.properties` to `application-local.properties`.
2. Set `solr.server.url`, `mycore.api.url`, and `mycore.import.dry-run` as needed.

`application-local.properties` (and `config/application-local.properties`) is loaded automatically when present and is excluded from Git.

Windows quick launchers:

- Double-click `Start-ImportApplication.bat` to run the CLI in a new cmd window.
- Or run `Start-ImportApplication.ps1` with PowerShell (Right-click → Run with PowerShell).

The application will guide you through:

### Mode Selection
Choose from three operational modes:
1. **Import metadata only**
2. **Duplicate check only** 
3. **Import with duplicate check**

### Interactive Prompts
- **Publication Type**: Select from available mapping configurations
- **Excel File Path**: Provide absolute or relative paths
- **Credentials**: Enter MyCoRe username and password (password input is hidden when possible)

### User Input Guidelines
- Use `stop` at any prompt to exit safely
- File paths can be absolute (`C:\path\to\file.xlsx`) or relative (`./data/file.xlsx`)
- Ensure Excel files follow the mapping configuration requirements

### Duplicate Check Only Mode Notes

- Uses the `core_fields` mapping as the base for duplicate checking.
- If `mods.type` is missing in the Excel file, the CLI asks whether to apply a publication type.
- If a type is selected, it is normalized using `type-normalization.yaml`.

## Interpreting Logs and Reports

### Import Logs

- After import, a log file path is displayed.
- Contains detailed information about the import process.
- Check for errors or warnings in the log.
- Skipped rows (validation failures) are appended to the same log.

### Import Reports

- An Excel import report is generated in `reports/importReports/`.
- The report includes an `importedObjectUrl` column with a URL or a status like `SKIPPED` or `IMPORT_FAILED`.

### Duplicate Reports

- If duplicate checking is enabled, an Excel report is generated.
- Located in `reports/dubCheckReports/`.
- The report includes:
  - **duplicateType**: "exact" or "fuzzy"
  - **duplicateIds**: repository IDs of duplicate documents
  - **duplicateQueryUrl**: the Solr query used to find duplicates
- Lists all records flagged as duplicates with their corresponding repository IDs.
- If no duplicates are found, the report contains a message stating so.
- A non-duplicate report is generated alongside the duplicate report.

## Troubleshooting

- **File not found**: Ensure the Excel file path is correct and accessible.
- **Invalid publication type**: Verify the mapping YAML files exist in `resources/mappings/`.
- **Duplicate check failed**: Check network connectivity to the Solr server and verify it's running.
- **Import failed**: Review the import log for detailed error messages.
- **Password input not hidden**: If running in an environment without a console, password will be visible.
- **Empty duplicateIds column**: If IDs are missing, verify that the Solr response includes document IDs in the results.
- **Unexpected duplicate matches**: Review the duplicateQueryUrl to understand which Solr query was used.

## Tips

- Always validate your Excel files against the mapping configuration before import.
- Use the duplicate check mode to avoid importing duplicate records.
- Keep your mapping files up to date with your metadata schema.
- Use the `duplicateIds` column in reports to directly identify and manage specific duplicate documents.
- **Priority System**: Exact matches take priority over fuzzy matches - if both are found for the same record, only exact matches are reported.
- **Performance**: For large datasets, consider running duplicate checks separately before import to save time.

## Helper Methods Ordering Note

In the `ImportApplication.java` file, private helper methods are grouped by function (input, utility, output) according to a readability and maintainability convention.

## Contact and Support

For technical issues and development questions:
- Review [README.md](README.md) for basic usage
- Check [HELP.md](HELP.md) for architectural details  
- Consult [src/test/TEST_GUIDE.md](src/test/TEST_GUIDE.md) for testing information

For further assistance, please reach out to the project maintainer or consult the source code documentation.
