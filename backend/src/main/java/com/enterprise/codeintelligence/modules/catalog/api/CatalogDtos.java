package com.enterprise.codeintelligence.modules.catalog.api;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record TypeView(UUID id, String code, String name, String description) {}
    public record TypeCreate(String code, String name, String description) {}
    public record ItemView(UUID id, String code, String name, String description,
                           int sortOrder, JsonNode metadata, long version) {}
    public record ItemCreate(String code, String name, String description,
                             int sortOrder, JsonNode metadata) {}
    public record ItemUpdate(String name, String description, int sortOrder,
                             JsonNode metadata, long expectedVersion) {}
}
