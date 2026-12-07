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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class PortfolioService {

    private final PortfolioRepository portfolioRepository;

    public PortfolioService(PortfolioRepository portfolioRepository) {
        this.portfolioRepository = portfolioRepository;
    }

    public Portfolio getPortfolio(Long userId) {
        return portfolioRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Portfolio introuvable"));
    }

    public Portfolio setVisibility(Long userId, boolean visible) {
        Portfolio portfolio = getPortfolio(userId);
        portfolio.setVisible(visible);
        return portfolioRepository.save(portfolio);
    }

    public Portfolio addParticipation(ParticipationRequest request) {
        Portfolio portfolio = portfolioRepository.findByUserId(request.userId())
                .orElseGet(() -> new Portfolio(request.userId()));
        List<Participation> participations = new ArrayList<>(portfolio.getParticipations());
        participations.removeIf(participation -> Objects.equals(
                participation.getHackathonId(), request.hackathonId()));
        participations.add(new Participation(
                request.hackathonId(),
                request.titreHackathon(),
                request.rang(),
                request.score(),
                request.problemesResolus()));
        portfolio.setParticipations(participations);
        return portfolioRepository.save(portfolio);
    }

    public List<CandidatResponse> findCandidates(Long hackathonId, Integer top, Boolean problemeResolu) {
        return portfolioRepository.findAllByVisibleTrue().stream()
                .filter(Portfolio::isVisible)
                .map(portfolio -> candidateForHackathon(portfolio, hackathonId))
                .flatMap(Optional::stream)
                .filter(candidate -> problemeResolu == null
                        || (problemeResolu
                        ? candidate.participation().getProblemesResolus() > 0
                        : candidate.participation().getProblemesResolus() == 0))
                .sorted(Comparator
                        .comparingInt((CandidatResponse candidate) -> candidate.participation().getRang())
                        .thenComparing(Comparator.comparingDouble(
                                (CandidatResponse candidate) -> candidate.participation().getScore()).reversed()))
                .limit(top == null ? Long.MAX_VALUE : top)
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