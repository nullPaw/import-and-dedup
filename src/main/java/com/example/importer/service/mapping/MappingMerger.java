package com.example.importer.service.mapping;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

@Service
public class MappingMerger {

    public void mergeCoreIntoSpecific(Map<String, Map<String, Object>> coreFields,
                                      Map<String, Map<String, Object>> specFields) {
        for (var entry : coreFields.entrySet()) {
            String key = entry.getKey();
            Map<String, Object> coreVal = entry.getValue();
            Map<String, Object> specVal = specFields.get(key);
            specFields.put(key, mergeField(coreVal, specVal));
        }
    }

    public List<Map<String, String>> flattenFields(Map<String, Map<String, Object>> fields) {
        List<Map<String, String>> result = new ArrayList<>();
        for (var fieldMap : fields.values()) {
            result.add(flattenFieldMap(fieldMap));
        }
        return result;
    }

    private Map<String, Object> mergeField(Map<String, Object> coreVal,
                                           Map<String, Object> specVal) {
        if (specVal == null) {
            return coreVal;
        }
        if (!specVal.containsKey("<<")) {
            return specVal;
        }
        var merged = new LinkedHashMap<>(coreVal);
        var specCopy = new LinkedHashMap<>(specVal);
        specCopy.remove("<<");
        merged.putAll(specCopy);
        return merged;
    }

    private Map<String, String> flattenFieldMap(Map<String, Object> fieldMap) {
        return fieldMap.entrySet().stream()
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                e -> e.getValue() != null ? e.getValue().toString() : "",
                (a, b) -> b,
                LinkedHashMap::new
            ));
    }
}
