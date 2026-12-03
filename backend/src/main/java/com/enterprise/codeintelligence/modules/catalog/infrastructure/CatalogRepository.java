package com.enterprise.codeintelligence.modules.catalog.infrastructure;

import com.enterprise.codeintelligence.modules.catalog.api.CatalogDtos.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("rbac")
public class CatalogRepository {
    private final JdbcTemplate jdbc;
    private final JsonMapper json;

    public CatalogRepository(JdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public List<TypeView> types(UUID org) {
        return jdbc.query("""
            select id,code,name,description from sys_catalog_type
            where organization_id=? and active=true order by code
            """, (rs,n)->new TypeView(rs.getObject("id",UUID.class),rs.getString("code"),
                rs.getString("name"),rs.getString("description")),org);
    }

    public boolean activeType(UUID org, String code) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            select exists(select 1 from sys_catalog_type
                where organization_id=? and code=? and active=true)
            """,Boolean.class,org,code));
    }

    public UUID createType(UUID org, TypeCreate request) {
        UUID id=UUID.randomUUID();
        int inserted=jdbc.update("""
            insert into sys_catalog_type(id,organization_id,code,name,description)
            values(?,?,?,?,?)
            on conflict(organization_id,code) do nothing
            """,id,org,request.code(),request.name(),request.description());
        return inserted==1?id:null;
    }

    public List<ItemView> items(UUID org, String typeCode) {
        return jdbc.query("""
            select i.item_id as id,i.code,i.name,i.description,i.sort_order,
                   i.metadata::text as metadata,i.version
            from v_sys_catalog i
            where i.organization_id=? and i.catalog_type_code=?
            order by i.sort_order,i.code
            """, (rs,n)->new ItemView(rs.getObject("id",UUID.class),
                rs.getString("code"),rs.getString("name"),rs.getString("description"),
                rs.getInt("sort_order"),parse(rs.getString("metadata")),
                rs.getLong("version")),org,typeCode);
    }

    public UUID createItem(UUID org, String typeCode, ItemCreate request) {
        UUID id=UUID.randomUUID();
        int changed=jdbc.update("""
            insert into sys_catalog_item(id,organization_id,catalog_type_id,code,name,
                  description,sort_order,metadata)
            select ?,t.organization_id,t.id,?,?,?,?,cast(? as jsonb)
            from sys_catalog_type t
            where t.organization_id=? and t.code=? and t.active=true
            on conflict(catalog_type_id,code) do nothing
            """,id,request.code(),request.name(),request.description(),request.sortOrder(),
                write(request.metadata()),org,typeCode);
        return changed==1?id:null;
    }

    public int updateItem(UUID org, String typeCode, UUID id, ItemUpdate request) {
        return jdbc.update("""
            update sys_catalog_item i
            set name=?,description=?,sort_order=?,metadata=cast(? as jsonb),
                version=version+1,updated_at=now()
            from sys_catalog_type t
            where i.catalog_type_id=t.id and i.organization_id=t.organization_id
              and i.id=? and i.organization_id=? and t.code=?
              and t.active=true and i.active=true and i.version=?
            """,request.name(),request.description(),request.sortOrder(),
                write(request.metadata()),id,org,typeCode,request.expectedVersion());
    }

    public int deactivateItem(UUID org, String typeCode, UUID id, long expectedVersion) {
        return jdbc.update("""
            update sys_catalog_item i set active=false,version=version+1,updated_at=now()
            from sys_catalog_type t
            where i.catalog_type_id=t.id and i.organization_id=t.organization_id
              and i.id=? and i.organization_id=? and t.code=?
              and t.active=true and i.active=true and i.version=?
            """,id,org,typeCode,expectedVersion);
    }

    public void audit(UUID org,String issuer,String subject,String action,
                      String entityType,UUID entityId) {
        jdbc.update("""
            insert into sys_catalog_audit(organization_id,actor_issuer,actor_subject,
                action,entity_type,entity_id) values(?,?,?,?,?,?)
            """,org,issuer,subject,action,entityType,entityId);
    }

    private JsonNode parse(String value) {
        try { return json.readTree(value); }
        catch(JacksonException exception) {
            throw new IllegalStateException("Catalog metadata in database is invalid",exception);
        }
    }

    private String write(JsonNode value) {
        return value==null?"{}":value.toString();
    }
}
