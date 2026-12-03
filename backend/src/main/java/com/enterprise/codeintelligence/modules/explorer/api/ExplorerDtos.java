package com.enterprise.codeintelligence.modules.explorer.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class ExplorerDtos {
    private ExplorerDtos() {}

    public record FileView(String path,String language,int byteCount,int lineCount,
                           int symbolCount,boolean truncated) {}
    public record DependencyView(String filePath,String kind,String reference) {}
    public record LanguageView(String language,long files,long lines) {}
    public record IndexView(UUID snapshotId,String sha256,OffsetDateTime indexedAt,
                            int fileCount,int lineCount,int dependencyCount,
                            List<LanguageView> languages,
                            List<FileView> files,List<DependencyView> dependencies) {}
}
