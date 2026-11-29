package com.example.chroner.db;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

final class JsonText {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE =
            new TypeReference<Map<String, Object>>() {
            };

    private JsonText() {
    }

    static String write(Map<String, Object> value) {
        if (value == null || value.isEmpty()) {
            return "{}";
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            throw new DatabaseException("cannot encode step config", ex);
        }
    }

    static Map<String, Object> read(String value) {
        if (value == null || value.isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(value, MAP_TYPE);
        } catch (Exception ex) {
            throw new DatabaseException("cannot decode step config", ex);
        }
    }
}
