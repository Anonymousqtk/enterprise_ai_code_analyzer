package com.enterprise.codeintelligence.modules.ingestion.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.ingestion.api.IngestionDtos.*;
import com.enterprise.codeintelligence.modules.ingestion.domain.SourceGuard;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.SourceRepository;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.GithubArchiveFetcher;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.LocalQuarantineStore;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class IngestionService {
    private final SourceRepository repository;
    private final GithubArchiveFetcher github;
    private final LocalQuarantineStore quarantine;
    private final TransactionTemplate transaction;
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;

    public IngestionService(SourceRepository repository,AuthorizationGate gate,
                            AuthenticatedIdentity identity,GithubArchiveFetcher github,
                            TransactionTemplate transaction,LocalQuarantineStore quarantine) {
        this.repository=repository;this.gate=gate;this.identity=identity;
        this.github=github;this.transaction=transaction;this.quarantine=quarantine;
    }

    @Transactional(readOnly=true)
    public List<SnapshotView> list(Authentication actor,UUID org,UUID project) {
        gate.require(actor,org,project,"project:read");
        return repository.list(org,project);
    }

    public void requireImport(Authentication actor,UUID org,UUID project) {
        gate.require(actor,org,project,"source:import");
    }

    private SnapshotView store(Authentication actor,UUID org,UUID project,String kind,
                               String filename,String provenance,
                               LocalQuarantineStore.Staged staged,int entries) {
        requireImport(actor,org,project);
        IdentityKey user=identity.resolve(actor);
        if(user==null) throw new IllegalStateException("Verified actor required");
        UUID id=UUID.randomUUID();
        String key;
        try {
            key=quarantine.promote(staged,id);
        } catch(IOException problem) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Cannot quarantine source");
        }
        try {
            return transaction.execute(tx->{
                repository.save(id,org,project,kind,filename,provenance,staged.sha256(),
                    staged.byteCount(),entries,key,user);
                return repository.find(org,project,id);
            });
        } catch(RuntimeException failure) {
            quarantine.remove(key);
            throw failure;
        }
    }

    public SnapshotView file(Authentication actor,UUID org,UUID project,
                             String name,InputStream input) throws IOException {
        requireImport(actor,org,project);
        var staged=quarantine.stage(input);
        try {
            int count=SourceGuard.checkFile(name,staged.file());
            return store(actor,org,project,"FILE",name,null,staged,count);
        } finally {quarantine.discard(staged);}
    }

    public SnapshotView zip(Authentication actor,UUID org,UUID project,
                            String name,InputStream input) throws IOException {
        requireImport(actor,org,project);
        SourceGuard.checkUploadName(name);
        var staged=quarantine.stage(input);
        try {
            int count=SourceGuard.checkZip(staged.file());
            return store(actor,org,project,"ZIP",name,null,staged,count);
        } finally {quarantine.discard(staged);}
    }

    public SnapshotView snippet(Authentication actor,UUID org,UUID project,
                                SnippetRequest request) throws IOException {
        requireImport(actor,org,project);
        if(request==null) throw new SourceGuard.InvalidSourceException("Missing snippet request");
        int count=SourceGuard.checkSnippet(request.name(),request.code());
        try(var input=new ByteArrayInputStream(request.code().getBytes(StandardCharsets.UTF_8))) {
            var staged=quarantine.stage(input);
            try {return store(actor,org,project,"SNIPPET",request.name(),null,staged,count);}
            finally {quarantine.discard(staged);}
        }
    }

    public SnapshotView github(Authentication actor,UUID org,UUID project,
                               GithubRequest request) throws IOException {
        requireImport(actor,org,project);
        try(InputStream input=github.fetch(request)) {
            var staged=quarantine.stage(input);
            try {
                int entries=SourceGuard.checkZip(staged.file());
                String provenance="https://github.com/"+request.owner()+"/"+request.repository()
                    +"/tree/"+request.commitSha();
                return store(actor,org,project,"GITHUB",request.repository()+".zip",
                    provenance,staged,entries);
            } finally {quarantine.discard(staged);}
        }
    }
}
