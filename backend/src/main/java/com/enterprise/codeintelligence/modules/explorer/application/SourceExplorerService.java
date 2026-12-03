package com.enterprise.codeintelligence.modules.explorer.application;

import com.enterprise.codeintelligence.modules.explorer.api.ExplorerDtos.IndexView;
import com.enterprise.codeintelligence.modules.explorer.domain.SourceIndexBuilder;
import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository;
import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository.Payload;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.ingestion.domain.SourceGuard;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.LocalQuarantineStore;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class SourceExplorerService {
    private final AuthorizationGate gate;
    private final SourceIndexRepository repository;
    private final LocalQuarantineStore quarantine;
    private final TransactionTemplate transaction;

    public SourceExplorerService(AuthorizationGate gate,SourceIndexRepository repository,
                                LocalQuarantineStore quarantine,TransactionTemplate transaction) {
        this.gate=gate;this.repository=repository;
        this.quarantine=quarantine;this.transaction=transaction;
    }

    public IndexView read(Authentication actor,UUID org,UUID project,UUID snapshot) {
        gate.require(actor,org,project,"project:read");
        IndexView index=repository.view(org,project,snapshot);
        if(index==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "Source not indexed yet; run index first");
        return index;
    }

    public IndexView index(Authentication actor,UUID org,UUID project,UUID snapshot)
        throws IOException {
        gate.require(actor,org,project,"source:import");
        Payload payload=repository.payload(org,project,snapshot);
        if(payload==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "Snapshot not in requested project");
        IndexView existing=repository.view(org,project,snapshot);
        if(existing!=null) return existing;
        var result=inspect(payload);
        try {
            return transaction.execute(status->{
                if(!repository.exists(org,project,snapshot))
                    repository.save(org,project,snapshot,payload.sha256(),result);
                return repository.view(org,project,snapshot);
            });
        } catch(DataIntegrityViolationException concurrentIndex) {
            IndexView committed=repository.view(org,project,snapshot);
            if(committed!=null) return committed;
            throw concurrentIndex;
        }
    }

    private SourceIndexBuilder.Result inspect(Payload payload) throws IOException {
        if(payload.storageKey()==null && payload.legacy()==null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Snapshot bytes missing");
        verifyDigest(payload);
        if("ZIP".equals(payload.kind())||"GITHUB".equals(payload.kind())) {
            if(payload.storageKey()!=null) {
                try(InputStream input=quarantine.open(payload.storageKey())) {
                    return SourceIndexBuilder.build(payload.kind(),payload.name(),input);
                }
            }
            SourceGuard.checkZip(payload.legacy());
        }
        try(InputStream input=open(payload)) {
            return SourceIndexBuilder.build(payload.kind(),payload.name(),input);
        }
    }

    private void verifyDigest(Payload payload) throws IOException {
        try(InputStream input=open(payload)) {
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] bytes=new byte[8192];int n;long count=0;
            while((n=input.read(bytes))!=-1) {
                count+=n;
                if(count>SourceGuard.MAX_BYTES) throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,"Snapshot exceeds intake limit");
                digest.update(bytes,0,n);
            }
            if(!HexFormat.of().formatHex(digest.digest()).equals(payload.sha256()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Snapshot integrity verification failed");
        } catch(NoSuchAlgorithmException e) {throw new IllegalStateException(e);}
    }

    private InputStream open(Payload payload) throws IOException {
        if(payload.storageKey()!=null) return quarantine.open(payload.storageKey());
        return new ByteArrayInputStream(payload.legacy());
    }
}
