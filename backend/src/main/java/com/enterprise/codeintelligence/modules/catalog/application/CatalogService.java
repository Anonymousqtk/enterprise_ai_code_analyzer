package com.enterprise.codeintelligence.modules.catalog.application;

import com.enterprise.codeintelligence.modules.catalog.api.CatalogDtos.*;
import com.enterprise.codeintelligence.modules.catalog.infrastructure.CatalogRepository;
import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import tools.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class CatalogService {
    private final CatalogRepository repository;
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;

    public CatalogService(CatalogRepository repository,AuthorizationGate gate,
                          AuthenticatedIdentity identity) {
        this.repository=repository; this.gate=gate; this.identity=identity;
    }

    @Transactional(readOnly=true)
    public List<TypeView> types(Authentication actor,UUID org) {
        gate.require(actor,org,null,"catalog:read");
        return repository.types(org);
    }

    @Transactional(readOnly=true)
    public List<ItemView> items(Authentication actor,UUID org,String type) {
        gate.require(actor,org,null,"catalog:read");
        return repository.items(org,type);
    }

    @Transactional
    public UUID createType(Authentication actor,UUID org,TypeCreate request) {
        gate.require(actor,org,null,"catalog:manage");
        if(request==null) throw badRequest("Body required");
        validateCode(request.code()); validateName(request.name());
        UUID id=repository.createType(org,request);
        if(id==null) throw new ResponseStatusException(HttpStatus.CONFLICT,"Catalog type code already exists");
        audit(actor,org,"CREATE_TYPE","TYPE",id);
        return id;
    }

    @Transactional
    public UUID createItem(Authentication actor,UUID org,String type,ItemCreate request) {
        gate.require(actor,org,null,"catalog:manage");
        if(request==null) throw badRequest("Body required");
        validateCode(type);validateCode(request.code());
        validateName(request.name());validateContent(request.sortOrder(),request.metadata());
        UUID id=repository.createItem(org,type,request);
        if(id==null) {
            if(repository.activeType(org,type)) throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Catalog item code already exists");
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Catalog type not found");
        }
        audit(actor,org,"CREATE_ITEM","ITEM",id);
        return id;
    }

    @Transactional
    public void update(Authentication actor,UUID org,String type,UUID id,ItemUpdate request) {
        gate.require(actor,org,null,"catalog:manage");
        if(request==null || request.expectedVersion()<0) throw badRequest("Valid version required");
        validateCode(type);validateName(request.name());
        validateContent(request.sortOrder(),request.metadata());
        if(repository.updateItem(org,type,id,request)!=1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Item missing, inactive or version conflict");
        }
        audit(actor,org,"UPDATE_ITEM","ITEM",id);
    }

    @Transactional
    public void deactivate(Authentication actor,UUID org,String type,UUID id,long version) {
        gate.require(actor,org,null,"catalog:manage");
        if(version<0) throw badRequest("Valid expected version required");
        validateCode(type);
        if(repository.deactivateItem(org,type,id,version)!=1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Item missing, inactive or version conflict");
        }
        audit(actor,org,"DEACTIVATE_ITEM","ITEM",id);
    }

    private void audit(Authentication actor,UUID org,String action,String entity,UUID id) {
        IdentityKey key=identity.resolve(actor);
        if(key==null) throw new IllegalStateException("Unverified actor");
        repository.audit(org,key.issuer(),key.subject(),action,entity,id);
    }

    private static void validateCode(String value) {
        if(value==null || !value.matches("[A-Z][A-Z0-9_]{1,63}")) {
            throw badRequest("Code must be 2-64 uppercase letters, digits or underscore");
        }
    }
    private static void validateName(String value) {
        if(value==null || value.isBlank() || value.length()>160) throw badRequest("Name required (max 160)");
    }
    private static void validateContent(int sort,JsonNode metadata) {
        if(sort<0 || metadata!=null && (!metadata.isObject() || metadata.toString().length()>4096)) {
            throw badRequest("Sort order or metadata invalid");
        }
    }
    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);
    }
}
