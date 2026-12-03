package com.enterprise.codeintelligence.modules.catalog.api;

import com.enterprise.codeintelligence.modules.catalog.api.CatalogDtos.*;
import com.enterprise.codeintelligence.modules.catalog.application.CatalogService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("rbac")
@RequestMapping("/api/v1/organizations/{orgId}/catalogs")
public class CatalogController {
    @ExceptionHandler(DataIntegrityViolationException.class)
    public void conflict() {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate catalog code or invalid foreign key");
    }

    private final CatalogService service;
    public CatalogController(CatalogService service) { this.service=service; }

    @GetMapping("/types")
    public List<TypeView> types(@PathVariable UUID orgId,Authentication actor) {
        return service.types(actor,orgId);
    }

    @GetMapping("/{typeCode}/items")
    public List<ItemView> items(@PathVariable UUID orgId,@PathVariable String typeCode,
                                Authentication actor) {
        return service.items(actor,orgId,typeCode);
    }

    @PostMapping("/types")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,UUID> addType(@PathVariable UUID orgId,
            @RequestBody TypeCreate request,Authentication actor) {
        return Map.of("id",service.createType(actor,orgId,request));
    }

    @PostMapping("/{typeCode}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,UUID> addItem(@PathVariable UUID orgId,@PathVariable String typeCode,
            @RequestBody ItemCreate request,Authentication actor) {
        return Map.of("id",service.createItem(actor,orgId,typeCode,request));
    }

    @PutMapping("/{typeCode}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable UUID orgId,@PathVariable String typeCode,
            @PathVariable UUID itemId,@RequestBody ItemUpdate request,Authentication actor) {
        service.update(actor,orgId,typeCode,itemId,request);
    }

    @DeleteMapping("/{typeCode}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable UUID orgId,@PathVariable String typeCode,
            @PathVariable UUID itemId,@RequestParam long expectedVersion,
            Authentication actor) {
        service.deactivate(actor,orgId,typeCode,itemId,expectedVersion);
    }
}
