package com.enterprise.codeintelligence.modules.ingestion.infrastructure;

import com.enterprise.codeintelligence.modules.ingestion.api.IngestionDtos.SnapshotView;
import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class SourceRepository {
    private final JdbcTemplate jdbc;
    public SourceRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    public void save(UUID id,UUID org,UUID project,String kind,String filename,
                     String provenance,String digest,byte[] content,int count,IdentityKey actor) {
        jdbc.update("""
            insert into source_snapshot(id,organization_id,project_id,kind,display_name,
                provenance,sha256,byte_count,entry_count,content,actor_issuer,actor_subject)
            values(?,?,?,?,?,?,?,?,?,?,?,?)
            """,id,org,project,kind,filename,provenance,digest,content.length,
            count,content,actor.issuer(),actor.subject());
        jdbc.update("""
            insert into source_ingestion_audit
                (organization_id,project_id,snapshot_id,actor_issuer,actor_subject)
            values(?,?,?,?,?)
            """,org,project,id,actor.issuer(),actor.subject());
    }

    public List<SnapshotView> list(UUID org,UUID project) {
        return jdbc.query("""
            select id,project_id,kind,display_name,provenance,sha256,
                   byte_count,entry_count,state,created_at from source_snapshot
            where organization_id=? and project_id=?
            order by created_at desc,id desc limit 100
            """,(rs,n)->new SnapshotView(rs.getObject("id",UUID.class),
                rs.getObject("project_id",UUID.class),rs.getString("kind"),
                rs.getString("display_name"),rs.getString("provenance"),
                rs.getString("sha256"),rs.getInt("byte_count"),
                rs.getInt("entry_count"),rs.getString("state"),
                rs.getObject("created_at",java.time.OffsetDateTime.class)),org,project);
    }
}
