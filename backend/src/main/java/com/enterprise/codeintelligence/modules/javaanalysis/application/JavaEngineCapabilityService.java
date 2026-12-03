package com.enterprise.codeintelligence.modules.javaanalysis.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import java.io.IOException;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Reports verified advertised capabilities; does not start or pretend to run engines. */
@Service
@Profile("rbac")
public class JavaEngineCapabilityService {
    private final AuthorizationGate gate;
    private final JsonNode capabilities;

    public JavaEngineCapabilityService(AuthorizationGate gate,ObjectMapper mapper)
        throws IOException{
        this.gate=gate;
        try(var input=new ClassPathResource(
            "java-analysis/P10_ENGINE_CAPABILITY_MATRIX.json").getInputStream()){
            capabilities=mapper.readTree(input);
        }
        if(!"AST_ONLY".equals(capabilities.path("scanReadiness").asText()))
            throw new IllegalStateException("Deep scan requires a verified execution adapter");
    }

    public JsonNode view(Authentication actor,UUID org,UUID project){
        gate.require(actor,org,project,"project:read");
        return capabilities.deepCopy();
    }
}
