package com.example.importer.service.mapping;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

@Service
public class MappingResourceScanner {

    public List<String> listMappingTypes(String mappingsDir,
                                         String yamlExt,
                                         List<String> excluded) throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:/" + mappingsDir + "*" + yamlExt);
        List<String> types = new ArrayList<>();
        Set<String> excludedSet = excluded != null ? new HashSet<>(excluded) : new HashSet<>();
        for (Resource res : resources) {
            String fn = res.getFilename();
            if (fn != null && fn.endsWith(yamlExt)) {
                String baseName = fn.substring(0, fn.length() - yamlExt.length());
                if (!excludedSet.contains(baseName)) {
                    types.add(baseName);
                }
            }
        }
        Collections.sort(types);
        return types;
    }
}
