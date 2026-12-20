package tn.esprit.challengehub.talent.service;

import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import tn.esprit.challengehub.talent.document.Candidature;
import tn.esprit.challengehub.talent.document.Portfolio;
import tn.esprit.challengehub.talent.document.StatutCandidature;

@Service
public class DataReadService {
    private final MongoTemplate mongo;
    private final SecurityAccessService access;

    public DataReadService(MongoTemplate mongo, SecurityAccessService access) {
        this.mongo=mongo;
        this.access=access;
    }

    private boolean admin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    private List<Object> compatibleIds(String value) {
        var result=new ArrayList<Object>();
        result.add(value);
        try {
            long number=Long.parseLong(value);
            if(Long.toString(number).equals(value)) result.add(number);
        } catch(NumberFormatException ignored) { }
        return result;
    }

    private List<Object> ownerIds(Authentication authentication) {
        var ids=new ArrayList<Object>();
        if(authentication instanceof JwtAuthenticationToken jwt) {
            if(jwt.getToken().getSubject()!=null) ids.addAll(compatibleIds(jwt.getToken().getSubject()));
            for(String claim:List.of("ms1_user_id","userId","user_id")) {
                Object value=jwt.getToken().getClaims().get(claim);
                if(value!=null) ids.addAll(compatibleIds(String.valueOf(value)));
            }
        }
        return ids;
    }

    public List<Portfolio> portfolios(Authentication authentication, String userId, Long hackathonId, int limit, int offset) {
        var query=new Query();
        if(!admin(authentication)) {
            Criteria own=Criteria.where("userId").in(ownerIds(authentication));
            query.addCriteria(access.isRecruiterOrAdmin(authentication)
                    ? new Criteria().orOperator(own,Criteria.where("visible").is(true)) : own);
        }
        if(userId!=null) query.addCriteria(new Criteria().andOperator(Criteria.where("userId").in(compatibleIds(userId))));
        if(hackathonId!=null) query.addCriteria(Criteria.where("participations.hackathonId").is(hackathonId));
        query.with(Sort.by("_id")).skip(offset).limit(limit);
        return mongo.find(query,Portfolio.class);
    }

    public List<Candidature> candidatures(Authentication authentication, String userId, String entrepriseId,
                                         Long hackathonId, StatutCandidature statut, int limit, int offset) {
        var query=new Query();
        if(!admin(authentication)) {
            var ids=ownerIds(authentication);
            var own=Criteria.where("userId").in(ids);
            query.addCriteria(access.isRecruiterOrAdmin(authentication)
                    ? new Criteria().orOperator(own,Criteria.where("entrepriseId").in(ids)) : own);
        }
        var filters=new ArrayList<Criteria>();
        if(userId!=null) filters.add(Criteria.where("userId").in(compatibleIds(userId)));
        if(entrepriseId!=null) filters.add(Criteria.where("entrepriseId").in(compatibleIds(entrepriseId)));
        if(!filters.isEmpty()) query.addCriteria(new Criteria().andOperator(filters.toArray(Criteria[]::new)));
        if(hackathonId!=null) query.addCriteria(Criteria.where("hackathonId").is(hackathonId));
        if(statut!=null) query.addCriteria(Criteria.where("statut").is(statut));
        query.with(Sort.by(Sort.Direction.DESC,"_id")).skip(offset).limit(limit);
        return mongo.find(query,Candidature.class);
    }
}
