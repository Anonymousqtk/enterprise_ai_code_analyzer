-- P09: immutable rule catalog and project-scoped, versioned policy profiles.
insert into iam_permission(code,description) values
 ('policy:manage','Create and version project-scoped rule policies')
on conflict(code) do nothing;
insert into iam_role_permission(role_id,permission_id)
select r.id,p.id from iam_role r join iam_permission p on p.code='policy:manage'
where r.code in ('ORG_OWNER','ORG_MANAGER')
on conflict do nothing;

create table policy_rule (
 code varchar(64) primary key,
 title varchar(160) not null,
 category varchar(32) not null,
 language varchar(32) not null,
 default_severity varchar(16) not null
   check (default_severity in ('INFO','LOW','MEDIUM','HIGH','CRITICAL')),
 description varchar(500) not null,
 rule_version integer not null default 1 check (rule_version > 0),
 active boolean not null default true
);
insert into policy_rule(code,title,category,language,default_severity,description) values
 ('JAVA_UNUSED_IMPORT','Unused imports','QUALITY','JAVA','LOW','Detect unnecessary Java imports when the Java analyzer is available'),
 ('JAVA_COMPLEX_METHOD','Complex method','MAINTAINABILITY','JAVA','MEDIUM','Flag excessively complex Java methods after analyzer support is added'),
 ('JAVA_SQL_CONCAT','SQL string concatenation','SECURITY','JAVA','HIGH','Flag dynamic SQL string concatenation in the Java analyzer'),
 ('JAVA_HARDCODED_SECRET','Potential embedded secret','SECURITY','JAVA','HIGH','Detect suspicious constant credentials with evidence in future analyzer'),
 ('JAVA_RESOURCE_LEAK','Unclosed resource','RELIABILITY','JAVA','MEDIUM','Detect resource lifetime risks in the Java analyzer')
on conflict(code) do nothing;

create table policy_profile (
 id uuid primary key,
 organization_id uuid not null,
 project_id uuid not null,
 name varchar(120) not null,
 current_version integer not null default 1 check(current_version > 0),
 created_at timestamptz not null default now(),
 unique (id,organization_id,project_id),
 unique (organization_id,project_id,name),
 foreign key(project_id,organization_id)
   references iam_project(id,organization_id)
);
create table policy_revision (
 id uuid primary key,
 profile_id uuid not null references policy_profile(id),
 version integer not null check(version > 0),
 actor_issuer varchar(512) not null,
 actor_subject varchar(256) not null,
 created_at timestamptz not null default now(),
 unique(profile_id,version),
 unique(id,profile_id)
);
create table policy_revision_rule (
 revision_id uuid not null references policy_revision(id),
 rule_code varchar(64) not null references policy_rule(code),
 rule_version integer not null check(rule_version > 0),
 enabled boolean not null,
 severity varchar(16) not null
   check(severity in ('INFO','LOW','MEDIUM','HIGH','CRITICAL')),
 primary key(revision_id,rule_code)
);
create index ix_policy_profile_project on policy_profile(organization_id,project_id,name);
create index ix_policy_revision_history on policy_revision(profile_id,version desc);
