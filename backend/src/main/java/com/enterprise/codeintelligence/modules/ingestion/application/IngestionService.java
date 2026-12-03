package com.enterprise.codeintelligence.modules.ingestion.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.ingestion.api.IngestionDtos.*;
import com.enterprise.codeintelligence.modules.ingestion.domain.SourceGuard;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.SourceRepository;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.GithubArchiveFetcher;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Profile("rbac")
public class IngestionService {
    private final SourceRepository repository;
    private final GithubArchiveFetcher github;
    private final TransactionTemplate transaction;
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;
    public IngestionService(SourceRepository repository,AuthorizationGate gate,
                            AuthenticatedIdentity identity,GithubArchiveFetcher github,
                            TransactionTemplate transaction) {
        this.repository=repository;this.gate=gate;this.identity=identity;this.github=github;this.transaction=transaction;
    }

    @Transactional(readOnly=true)
    public List<SnapshotView> list(Authentication actor,UUID org,UUID project) {
        gate.require(actor,org,project,"project:read");
        return repository.list(org,project);
    }

    public SnapshotView store(Authentication actor,UUID org,UUID project,String kind,
                              String filename,String provenance,byte[] bytes,int entries) {
        gate.require(actor,org,project,"source:import");
        IdentityKey user=identity.resolve(actor);
        if(user==null) throw new IllegalStateException("Verified actor required");
        UUID id=UUID.randomUUID();
        String sha;
        try {
            sha=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch(NoSuchAlgorithmException failure) {throw new IllegalStateException(failure);}
        return transaction.execute(status->{
            repository.save(id,org,project,kind,filename,provenance,sha,bytes,entries,user);
            return repository.list(org,project).stream().filter(v->v.id().equals(id))
                .findFirst().orElseThrow();
        });
    }

    public void requireImport(Authentication actor,UUID org,UUID project) {
        gate.require(actor,org,project,"source:import");
    }

    public SnapshotView file(Authentication actor,UUID org,UUID project,
                             String name,byte[] bytes) {
        int count=SourceGuard.checkFile(name,bytes);
        return store(actor,org,project,"FILE",name,null,bytes,count);
    }

    public SnapshotView zip(Authentication actor,UUID org,UUID project,
                            String name,byte[] bytes) {
        int count=SourceGuard.checkZip(bytes);
        return store(actor,org,project,"ZIP",name,null,bytes,count);
    }

    public SnapshotView snippet(Authentication actor,UUID org,UUID project,
                                SnippetRequest request) {
        if(request==null) throw new IllegalArgumentException("Missing snippet request");
        int count=SourceGuard.checkSnippet(request.name(),request.code());
        return store(actor,org,project,"SNIPPET",request.name(),null,
            request.code().getBytes(java.nio.charset.StandardCharsets.UTF_8),count);
    }
    public SnapshotView github(Authentication actor,UUID org,UUID project,
                               GithubRequest request) {
        requireImport(actor,org,project);
        byte[] bytes=github.fetch(request);
        int entries=SourceGuard.checkZip(bytes);
        String provenance="https://github.com/"+request.owner()+"/"+request.repository()
            +"/tree/"+request.commitSha();
        return store(actor,org,project,"GITHUB",request.repository()+".zip",
            provenance,bytes,entries);
    }
}
