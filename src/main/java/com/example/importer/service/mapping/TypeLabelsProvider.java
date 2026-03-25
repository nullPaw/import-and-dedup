package com.example.importer.service.mapping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

@Service
public class TypeLabelsProvider {
    private final YamlMappingLoader yamlMappingLoader;

    public TypeLabelsProvider(YamlMappingLoader yamlMappingLoader) {
        this.yamlMappingLoader = yamlMappingLoader;
    }

    public Map<String, String> getLabels() {
        Map<?, ?> labelsObj = getSection("labels");
        if (labelsObj == null) {
            return Collections.emptyMap();
        }
        Map<String, String> labels = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : labelsObj.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                labels.put(entry.getKey().toString(), entry.getValue().toString());
            }
        }
        return labels;
    }

    public List<String> getOrder() {
        List<?> orderObj = getList("order");
        if (orderObj == null) {
            return Collections.emptyList();
        }
        List<String> order = new ArrayList<>();
        for (Object item : orderObj) {
            if (item != null) {
                order.add(item.toString());
            }
        }
        return order;
    }

    private Map<?, ?> getSection(String key) {
        Map<String, Object> root = yamlMappingLoader.loadTypeLabelsRoot();
        Object section = root.get(key);
        if (!(section instanceof Map<?, ?>)) {
            return null;
        }
        return (Map<?, ?>) section;
    }

    private List<?> getList(String key) {
        Map<String, Object> root = yamlMappingLoader.loadTypeLabelsRoot();
        Object section = root.get(key);
        if (!(section instanceof List<?>)) {
            return null;
        }
        return (List<?>) section;
    }
}
