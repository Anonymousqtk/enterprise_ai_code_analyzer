package com.enterprise.codeintelligence.modules.policy.application;

import com.enterprise.codeintelligence.modules.iam.application.AuthenticatedIdentity;
import com.enterprise.codeintelligence.modules.iam.application.AuthorizationGate;
import com.enterprise.codeintelligence.modules.iam.domain.IdentityKey;
import com.enterprise.codeintelligence.modules.policy.api.PolicyDtos.*;
import com.enterprise.codeintelligence.modules.policy.infrastructure.PolicyRepository;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("rbac")
public class PolicyService {
    private final PolicyRepository repo;
    private final AuthorizationGate gate;
    private final AuthenticatedIdentity identity;
    public PolicyService(PolicyRepository repo,AuthorizationGate gate,AuthenticatedIdentity identity) {
        this.repo=repo;this.gate=gate;this.identity=identity;
    }

    @Transactional(readOnly=true)
    public List<RuleView> rules(Authentication actor,UUID org,UUID project) {
        gate.require(actor,org,project,"project:read");
        return repo.rules();
    }
    @Transactional(readOnly=true)
    public List<ProfileView> profiles(Authentication actor,UUID org,UUID project) {
        gate.require(actor,org,project,"project:read");
        return repo.profiles(org,project);
    }
    @Transactional(readOnly=true)
    public List<RevisionView> revisions(Authentication actor,UUID org,UUID project,UUID profile) {
        gate.require(actor,org,project,"project:read");
        if(repo.profile(org,project,profile)==null)throw notFound();
        return repo.revisions(profile);
    }
    @Transactional
    public ProfileView create(Authentication actor,UUID org,UUID project,ProfileCreate body) {
        gate.require(actor,org,project,"policy:manage");
        if(body==null||body.name()==null||!validProfileName(body.name().trim()))
            throw bad("Tên policy phải có 2-120 ký tự, bắt đầu bằng chữ hoặc số; cho phép dấu cách, chấm, gạch nối, gạch dưới và ngoặc.");
        var rules=validate(body.rules());
        UUID id=UUID.randomUUID();
        try {
            if(!repo.insertProfile(id,org,project,body.name().trim()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Inactive or missing project");
        } catch(DataIntegrityViolationException conflict) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Policy profile name already exists");
        }
        auditRevision(actor,id,1,rules);
        return repo.profile(org,project,id);
    }
    @Transactional
    public ProfileView update(Authentication actor,UUID org,UUID project,UUID id,
                              ProfileUpdate body) {
        gate.require(actor,org,project,"policy:manage");
        if(body==null||body.expectedVersion()<1)throw bad("Valid expectedVersion required");
        var rules=validate(body.rules());
        if(repo.advance(org,project,id,body.expectedVersion())!=1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Profile not found in project or version changed");
        auditRevision(actor,id,body.expectedVersion()+1,rules);
        return repo.profile(org,project,id);
    }
    private static boolean validProfileName(String name) {
        return name.length()>=2&&name.length()<=120
            &&name.matches("[\\p{L}0-9][\\p{L}0-9 ._()/-]*");
    }
    private List<RuleChoice> validate(List<RuleChoice> selection) {
        var definitions=repo.rules();
        if(selection==null||selection.size()!=definitions.size())
            throw bad("Policy cần đủ "+definitions.size()+" quy tắc, mỗi quy tắc xuất hiện đúng một lần.");
        Set<String> expected=new HashSet<>();
        for(RuleView rule:definitions) expected.add(rule.code());
        Set<String> observed=new HashSet<>();
        for(RuleChoice choice:selection) {
            if(choice==null||!expected.contains(choice.ruleCode())
                ||!observed.add(choice.ruleCode())
                ||choice.severity()==null
                ||!Set.of("INFO","LOW","MEDIUM","HIGH","CRITICAL").contains(choice.severity()))
                throw bad("Có mã quy tắc trùng/không tồn tại hoặc mức độ không hợp lệ. Chỉ chấp nhận INFO, LOW, MEDIUM, HIGH, CRITICAL.");
        }
        return selection.stream().sorted(Comparator.comparing(RuleChoice::ruleCode)).toList();
    }
    private void auditRevision(Authentication actor,UUID id,int version,List<RuleChoice> rules) {
        IdentityKey key=identity.resolve(actor);
        if(key==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        repo.insertRevision(id,version,key.issuer(),key.subject(),rules);
    }
    private static ResponseStatusException bad(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,reason);
    }
    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND,"Policy profile not found");
    }
}
