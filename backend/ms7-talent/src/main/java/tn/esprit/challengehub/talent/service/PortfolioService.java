package tn.esprit.challengehub.talent.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.talent.document.Participation;
import tn.esprit.challengehub.talent.document.Portfolio;
import tn.esprit.challengehub.talent.dto.CandidatResponse;
import tn.esprit.challengehub.talent.dto.ParticipationRequest;
import tn.esprit.challengehub.talent.repository.PortfolioRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class PortfolioService {

    private final PortfolioRepository portfolioRepository;
    private final org.springframework.data.mongodb.core.MongoTemplate mongo;
    private final tn.esprit.challengehub.talent.client.ClassementClient classements;

    public PortfolioService(PortfolioRepository portfolioRepository,
            org.springframework.data.mongodb.core.MongoTemplate mongo,
            tn.esprit.challengehub.talent.client.ClassementClient classements) {
        this.portfolioRepository = portfolioRepository;
        this.mongo = mongo;
        this.classements = classements;
    }

    private static List<Object> compatibleIds(String id) {
        var ids=new java.util.ArrayList<Object>();
        ids.add(id);
        try { ids.add(Long.valueOf(id)); } catch (NumberFormatException ignored) { }
        return ids;
    }

    public Portfolio getPortfolio(String userId) {
        return portfolioRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Portfolio introuvable"));
    }

    public Portfolio create(String userId) {
        var query=org.springframework.data.mongodb.core.query.Query.query(
                org.springframework.data.mongodb.core.query.Criteria.where("userId").in(compatibleIds(userId)));
        try {
            mongo.upsert(query,new org.springframework.data.mongodb.core.query.Update().setOnInsert("userId",userId)
                    .setOnInsert("visible",false),Portfolio.class);
        } catch(org.springframework.dao.DuplicateKeyException ignored) { }
        return getPortfolio(userId);
    }

    public void delete(String userId) {
        mongo.remove(org.springframework.data.mongodb.core.query.Query.query(
                org.springframework.data.mongodb.core.query.Criteria.where("userId").in(compatibleIds(userId))),Portfolio.class);
    }

    public Portfolio setVisibility(String userId, boolean visible) {
        return modify(userId,new org.springframework.data.mongodb.core.query.Update().set("visible",visible));
    }

    public Portfolio update(String userId, tn.esprit.challengehub.talent.dto.PortfolioUpdate request) {
        return modify(userId,new org.springframework.data.mongodb.core.query.Update()
                .set("badges",request.badges()).set("competences",request.competences()));
    }

    private Portfolio modify(String userId, org.springframework.data.mongodb.core.query.Update update) {
        var query=org.springframework.data.mongodb.core.query.Query.query(
                org.springframework.data.mongodb.core.query.Criteria.where("userId").in(compatibleIds(userId)));
        var result=mongo.findAndModify(query,update,
                org.springframework.data.mongodb.core.FindAndModifyOptions.options().returnNew(true),Portfolio.class);
        if(result==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Portfolio introuvable");
        return result;
    }

    public Portfolio addParticipation(ParticipationRequest request) {
        var participation=new Participation(request.hackathonId(),request.titreHackathon(),request.rang(),
                request.score(),request.problemesResolus());
        participation.setEquipeId(request.equipeId());
        // One atomic pipeline replaces only this hackathon, preserving concurrent profile edits.
        org.bson.Document document=new org.bson.Document();
        mongo.getConverter().write(participation,document);
        var filter=new org.bson.Document("$filter",new org.bson.Document("input",
                new org.bson.Document("$ifNull",List.of("$participations",List.of())))
                .append("as","p").append("cond",new org.bson.Document("$ne",List.of("$$p.hackathonId",request.hackathonId()))));
        var assignments=new org.bson.Document("userId",request.userId())
                .append("participations",new org.bson.Document("$concatArrays",List.of(filter,
                        new org.bson.Document("$literal",List.of(document)))));
        var pipeline=List.of(new org.bson.Document("$set",assignments));
        try {
            mongo.getCollection("portfolios").updateOne(new org.bson.Document("userId",new org.bson.Document("$in",compatibleIds(request.userId()))),pipeline,
                    new com.mongodb.client.model.UpdateOptions().upsert(true));
        } catch(org.springframework.dao.DuplicateKeyException exception) {
            mongo.getCollection("portfolios").updateOne(new org.bson.Document("userId",new org.bson.Document("$in",compatibleIds(request.userId()))),pipeline);
        } catch(com.mongodb.MongoWriteException exception) {
            if(exception.getCode()!=11000) throw exception;
            mongo.getCollection("portfolios").updateOne(new org.bson.Document("userId",new org.bson.Document("$in",compatibleIds(request.userId()))),pipeline);
        }
        return getPortfolio(request.userId());
    }

    public List<CandidatResponse> findCandidates(Long hackathonId, Integer top, Boolean problemeResolu) {
        return findCandidates(hackathonId,top,problemeResolu,null);
    }

    public List<CandidatResponse> findCandidates(Long hackathonId, Integer top, Boolean problemeResolu, Long problemeId) {
        java.util.Set<Long> teams;
        try {
            teams = problemeId == null ? null : new java.util.HashSet<>(classements.getEquipesResolveuses(hackathonId,problemeId));
            if(top!=null) {
                var topTeams=classements.getClassement(hackathonId).stream().filter(row->row.rang()<=top)
                        .map(row->Long.valueOf(row.equipeId())).collect(java.util.stream.Collectors.toSet());
                if(teams==null) teams=topTeams; else teams.retainAll(topTeams);
            }
        } catch(feign.FeignException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Classement MS6 indisponible",exception);
        }
        final java.util.Set<Long> allowedTeams=teams;
        return portfolioRepository.findAllByVisibleTrue().stream()
                .filter(Portfolio::isVisible)
                .map(portfolio -> candidateForHackathon(portfolio, hackathonId))
                .flatMap(Optional::stream)
                .filter(candidate -> allowedTeams == null || (candidate.participation().getEquipeId()!=null
                        && allowedTeams.contains(candidate.participation().getEquipeId())))
                .filter(candidate -> problemeResolu == null
                        || (problemeResolu
                        ? candidate.participation().getProblemesResolus() > 0
                        : candidate.participation().getProblemesResolus() == 0))
                .sorted(Comparator
                        .comparingInt((CandidatResponse candidate) -> candidate.participation().getRang())
                        .thenComparing(Comparator.comparingDouble(
                                (CandidatResponse candidate) -> candidate.participation().getScore()).reversed()))
                .toList();
    }

    private Optional<CandidatResponse> candidateForHackathon(Portfolio portfolio, Long hackathonId) {
        return portfolio.getParticipations().stream()
                .filter(participation -> Objects.equals(participation.getHackathonId(), hackathonId))
                .findFirst()
                .map(participation -> new CandidatResponse(
                        portfolio.getUserId(),
                        List.copyOf(portfolio.getBadges()),
                        List.copyOf(portfolio.getCompetences()),
                        participation));
    }
}