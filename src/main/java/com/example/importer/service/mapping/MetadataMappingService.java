package com.example.importer.service.mapping;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.importer.exception.MappingNotFoundException;

/**
 * Service responsible for loading and managing metadata field mappings.
 * 
 * This service loads YAML mapping files from the classpath, merges core field mappings
 * with specific publication type mappings, and provides access to available mapping types.
 * 
 */
@Service
public class MetadataMappingService {
    private static final String MAPPINGS_DIR = "mappings/";
    private static final String YAML_EXT = ".yaml";
    private static final String CORE_FIELDS = "core_fields";
    private static final String TYPE_LABELS = "type-labels";

    private final YamlMappingLoader yamlMappingLoader;
    private final TypeLabelsProvider typeLabelsProvider;
    private final MappingResourceScanner mappingResourceScanner;
    private final MappingMerger mappingMerger;

    public MetadataMappingService(YamlMappingLoader yamlMappingLoader,
                                  TypeLabelsProvider typeLabelsProvider,
                                  MappingResourceScanner mappingResourceScanner,
                                  MappingMerger mappingMerger) {
        this.yamlMappingLoader = yamlMappingLoader;
        this.typeLabelsProvider = typeLabelsProvider;
        this.mappingResourceScanner = mappingResourceScanner;
        this.mappingMerger = mappingMerger;
    }

    /**
     * Checks if a mapping YAML file exists for the given publication type.
     *
     * @param pubType the publication type key (e.g., "bachelor_thesis")
     * @return true if the mapping file exists, false otherwise
     */
    public boolean mappingExists(String pubType) {
        return yamlMappingLoader.mappingResourceExists(MAPPINGS_DIR + pubType + YAML_EXT);
    }

    /**
     * Loads and merges the core_fields.yaml and the specific {pubType}.yaml mapping files.
     * 
     * The specific mapping takes precedence when keys collide. The merged result is flattened
     * into a list of maps with string keys and values.
     * 
     *
     * @param pubType the publication type key
     * @return a list of flattened mapping entries as maps of string keys and values
     * @throws MappingNotFoundException if loading or merging fails
     */
    public List<Map<String, String>> loadMapping(String pubType) {
        try {
            Map<String, Map<String, Object>> coreFields = yamlMappingLoader.loadFields(MAPPINGS_DIR + CORE_FIELDS + YAML_EXT);
            Map<String, Map<String, Object>> specFields = yamlMappingLoader.loadFields(MAPPINGS_DIR + pubType + YAML_EXT);
            mappingMerger.mergeCoreIntoSpecific(coreFields, specFields);
            return mappingMerger.flattenFields(specFields);

        } catch (IOException | IllegalStateException e) {
            throw new MappingNotFoundException(
                "Error loading/merging mapping for type '" + pubType + "'", e);
        }
    }

    /**
     * Scans the classpath for all mapping YAML files and returns their base names as available types.
     * Results are ordered according to the 'order' list in type-labels.yaml if available.
     *
     * @return a list of available publication type keys in display order
     * @throws MappingNotFoundException if scanning fails
     */
    public List<String> getAvailableTypes() {
        try {
            List<String> types = mappingResourceScanner.listMappingTypes(
                MAPPINGS_DIR,
                YAML_EXT,
                Arrays.asList(CORE_FIELDS, TYPE_LABELS)
            );
            
            // Apply preferred order from type-labels.yaml if available
            List<String> preferredOrder = getTypeOrder();
            if (!preferredOrder.isEmpty()) {
                return applyPreferredOrder(types, preferredOrder);
            }
            
            return types;
        } catch (IOException e) {
            throw new MappingNotFoundException(
                "Error scanning mapping files", e);
        }
    }

    /**
     * Loads optional display labels for publication types from type-labels.yaml.
     * If the file is missing or malformed, returns an empty map.
     */
    public Map<String, String> getTypeLabels() {
        return typeLabelsProvider.getLabels();
    }

    /**
     * Loads the preferred display order for publication types from type-labels.yaml.
     * Returns empty list if not defined, in which case the caller should use default order.
     */
    public List<String> getTypeOrder() {
        return typeLabelsProvider.getOrder();
    }

    private static List<String> applyPreferredOrder(List<String> types, List<String> preferredOrder) {
        List<String> ordered = new ArrayList<>();
        var typeSet = new java.util.HashSet<>(types);
        var orderedSet = new java.util.HashSet<String>();
        // Add types in preferred order
        for (String orderedType : preferredOrder) {
            if (typeSet.contains(orderedType)) {
                ordered.add(orderedType);
                orderedSet.add(orderedType);
            }
        }
        // Add any remaining types not in preferred order (fallback to maintain all types)
        for (String type : types) {
            if (orderedSet.add(type)) {
                ordered.add(type);
            }
        }
        return ordered;
    }

}
