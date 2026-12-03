package com.enterprise.codeintelligence.modules.explorer.infrastructure;

import com.enterprise.codeintelligence.modules.explorer.api.ExplorerDtos.*;
import com.enterprise.codeintelligence.modules.explorer.domain.SourceIndexBuilder.Result;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class SourceIndexRepository {
    private final JdbcTemplate jdbc;
    public SourceIndexRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}

    public record Payload(String kind,String name,String sha256,String storageKey,byte[] legacy) {}
    public Payload payload(UUID org,UUID project,UUID snapshot) {
        return jdbc.query("""
            select kind,display_name,sha256,storage_key,content from source_snapshot
            where organization_id=? and project_id=? and id=? and state='QUARANTINED'
            """,(rs,n)->new Payload(rs.getString("kind"),rs.getString("display_name"),
                rs.getString("sha256"),rs.getString("storage_key"),rs.getBytes("content")),
            org,project,snapshot).stream().findFirst().orElse(null);
    }

    public boolean exists(UUID org,UUID project,UUID snapshot) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            select exists(select 1 from source_index
             where organization_id=? and project_id=? and snapshot_id=?)
            """,Boolean.class,org,project,snapshot));
    }

    public void save(UUID org,UUID project,UUID snapshot,String digest,Result result) {
        jdbc.update("""
            insert into source_index(snapshot_id,organization_id,project_id,sha256,
                file_count,line_count,dependency_count) values(?,?,?,?,?,?,?)
            """,snapshot,org,project,digest,result.files().size(),
            result.lineCount(),result.dependencyCount());
        for(var file:result.files()) {
            jdbc.update("""
                insert into source_file_index(snapshot_id,organization_id,project_id,
                    path,language,byte_count,line_count,symbol_count,truncated)
                values(?,?,?,?,?,?,?,?,?)
                """,snapshot,org,project,file.path(),file.language(),
                file.bytes(),file.lines(),file.symbols(),file.truncated());
            for(var ref:file.dependencies()) {
                jdbc.update("""
                    insert into source_dependency_index(snapshot_id,file_path,kind,reference)
                    values(?,?,?,?) on conflict do nothing
                    """,snapshot,file.path(),ref.kind(),ref.reference());
            }
        }
    }

    public IndexView view(UUID org,UUID project,UUID snapshot) {
        var summaries=jdbc.query("""
            select snapshot_id,sha256,indexed_at,file_count,line_count,dependency_count
            from source_index where organization_id=? and project_id=? and snapshot_id=?
            """,(rs,n)->new IndexView(rs.getObject("snapshot_id",UUID.class),
            rs.getString("sha256"),
            rs.getObject("indexed_at",java.time.OffsetDateTime.class),
            rs.getInt("file_count"),rs.getInt("line_count"),
            rs.getInt("dependency_count"),List.of(),List.of(),List.of()),org,project,snapshot);
        if(summaries.isEmpty()) return null;
        var files=jdbc.query("""
            select path,language,byte_count,line_count,symbol_count,truncated
            from source_file_index where snapshot_id=? and organization_id=? and project_id=?
            order by path
            """,(rs,n)->new FileView(rs.getString("path"),rs.getString("language"),
            rs.getInt("byte_count"),rs.getInt("line_count"),rs.getInt("symbol_count"),
            rs.getBoolean("truncated")),snapshot,org,project);
        var dependencies=jdbc.query("""
            select d.file_path,d.kind,d.reference from source_dependency_index d
            join source_file_index f on f.snapshot_id=d.snapshot_id and f.path=d.file_path
            where f.snapshot_id=? and f.organization_id=? and f.project_id=?
            order by d.file_path,d.kind,d.reference
            """,(rs,n)->new DependencyView(rs.getString("file_path"),
            rs.getString("kind"),rs.getString("reference")),snapshot,org,project);
        var languages=jdbc.query("""
            select language,count(*) as files,sum(line_count) as lines
            from source_file_index where snapshot_id=? and organization_id=? and project_id=?
            group by language order by files desc,language
            """,(rs,n)->new LanguageView(rs.getString("language"),
            rs.getLong("files"),rs.getLong("lines")),snapshot,org,project);
        var s=summaries.getFirst();
        return new IndexView(s.snapshotId(),s.sha256(),s.indexedAt(),s.fileCount(),
            s.lineCount(),s.dependencyCount(),languages,files,dependencies);
    }
}
