package com.getxiaomi.sample.b;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Map;

public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());

    public Map<String, Object> parse(String yaml) throws IOException {
        log.info("parsing yaml of length {}", yaml.length());
        return yamlMapper.readValue(yaml, Map.class);
    }
}
