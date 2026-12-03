package com.enterprise.codeintelligence.modules.ingestion.api;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class IngestionDtos {
    private IngestionDtos() {}
    public record SnippetRequest(String name,String code) {}
    public record GithubRequest(String owner,String repository,String commitSha) {}
    public record SnapshotView(UUID id,UUID projectId,String kind,String displayName,
        String provenance,String sha256,int byteCount,int entryCount,
        String state,OffsetDateTime createdAt) {}
}
