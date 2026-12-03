package com.enterprise.codeintelligence.modules.plugins.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.plugins.api.PluginDtos.*;
import com.enterprise.codeintelligence.modules.plugins.infrastructure.PluginRepository;
import com.enterprise.codeintelligence.modules.plugins.sandbox.MetadataProbeSandbox;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class PluginService {
    private static final Semaphore EXECUTION_SLOTS=new Semaphore(2);
    private final PluginRepository repo;
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identities;
    private final MetadataProbeSandbox sandbox;
    private final TransactionTemplate transaction;

    public PluginService(PluginRepository repo,AuthorizationGate gate,
                         AuthenticatedIdentity identities,MetadataProbeSandbox sandbox,
                         TransactionTemplate transaction){
        this.repo=repo;this.gate=gate;this.identities=identities;
        this.sandbox=sandbox;this.transaction=transaction;
    }

    public List<PluginView> registry(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        return repo.plugins();
    }

    public SandboxStatus status(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        return sandbox.status();
    }

    public List<RunView> runs(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        return repo.runs(org,project);
    }

    public RunView run(Authentication actor,UUID org,UUID project,UUID snapshot,
                       String pluginId){
        gate.require(actor,org,project,"plugin:run");
        PluginView plugin=repo.approved(pluginId);
        if(plugin==null || !"atlas-metadata-probe".equals(plugin.id()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Approved plugin not found");
        var indexed=repo.indexed(org,project,snapshot);
        if(indexed==null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Index the snapshot in P07 before using a plugin");
        IdentityKey actorKey=identities.resolve(actor);
        if(actorKey==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if(!EXECUTION_SLOTS.tryAcquire())
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Sandbox execution capacity reached");
        MetadataProbeSandbox.Outcome outcome;
        try{outcome=sandbox.probe(indexed);}
        finally{EXECUTION_SLOTS.release();}
        UUID runId=UUID.randomUUID();
        var result=outcome;
        return transaction.execute(tx->repo.insert(runId,org,project,snapshot,
            plugin,indexed,actorKey.issuer(),actorKey.subject(),
            result.status(),result.reason(),result.durationMs()));
    }
}
