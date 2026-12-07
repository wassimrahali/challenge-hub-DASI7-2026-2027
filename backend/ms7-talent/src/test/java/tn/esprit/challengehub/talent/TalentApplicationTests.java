package tn.esprit.challengehub.talent;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.challengehub.talent.client.UtilisateurClient;
import tn.esprit.challengehub.talent.document.Participation;
import tn.esprit.challengehub.talent.document.Portfolio;
import tn.esprit.challengehub.talent.dto.CandidatureRequest;
import tn.esprit.challengehub.talent.dto.CandidatResponse;
import tn.esprit.challengehub.talent.dto.ParticipationRequest;
import tn.esprit.challengehub.talent.repository.CandidatureRepository;
import tn.esprit.challengehub.talent.repository.PortfolioRepository;
import tn.esprit.challengehub.talent.service.MailService;
import tn.esprit.challengehub.talent.service.PortfolioService;
import tn.esprit.challengehub.talent.service.RecrutementService;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TalentApplicationTests {

    @Test
    void filtersCandidatesByVisibilityHackathonAndResolvedProblems() {
        Portfolio first = portfolio(10L, 5L, true, 2, 150, 2);
        Portfolio second = portfolio(20L, 5L, true, 3, 120, 0);
        Portfolio hidden = portfolio(30L, 5L, false, 1, 200, 3);
        Portfolio otherHackathon = portfolio(40L, 6L, true, 1, 200, 1);
        PortfolioRepository repository = mock(PortfolioRepository.class);
        when(repository.findAllByVisibleTrue()).thenReturn(List.of(first, second, hidden, otherHackathon));
        PortfolioService service = new PortfolioService(repository);

        List<CandidatResponse> candidates = service.findCandidates(5L, 1, true);

        assertEquals(1, candidates.size());
        assertEquals(10L, candidates.get(0).userId());
        assertEquals(2, candidates.get(0).participation().getProblemesResolus());
        verify(repository).findAllByVisibleTrue();
    }

    @Test
    void updatesExistingParticipationInsteadOfDuplicatingIt() {
        Portfolio portfolio = portfolio(10L, 5L, true, 1, 100, 1);
        PortfolioRepository repository = mock(PortfolioRepository.class);
        when(repository.findByUserId(10L)).thenReturn(Optional.of(portfolio));
        when(repository.save(portfolio)).thenReturn(portfolio);
        PortfolioService service = new PortfolioService(repository);

        service.addParticipation(new ParticipationRequest(10L, 5L, "Hackathon", 2, 80, 3));

        assertEquals(1, portfolio.getParticipations().size());
        assertEquals(2, portfolio.getParticipations().get(0).getRang());
        assertEquals(80, portfolio.getParticipations().get(0).getScore());
        verify(repository).save(portfolio);
    }

    @Test
    void refusesRecruitmentWhenPortfolioIsPrivate() {
        Portfolio portfolio = new Portfolio(10L);
        CandidatureRepository candidatureRepository = mock(CandidatureRepository.class);
        PortfolioRepository portfolioRepository = mock(PortfolioRepository.class);
        UtilisateurClient utilisateurClient = mock(UtilisateurClient.class);
        MailService mailService = mock(MailService.class);
        when(portfolioRepository.findByUserId(10L)).thenReturn(Optional.of(portfolio));
        RecrutementService service = new RecrutementService(
                candidatureRepository, portfolioRepository, utilisateurClient, mailService);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.preselect(new CandidatureRequest(20L, 10L, 5L)));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verifyNoInteractions(candidatureRepository, utilisateurClient, mailService);
    }

    @Test
    void refusesDuplicateRecruitmentBeforeSendingEmail() {
        Portfolio portfolio = new Portfolio(10L);
        portfolio.setVisible(true);
        CandidatureRepository candidatureRepository = mock(CandidatureRepository.class);
        PortfolioRepository portfolioRepository = mock(PortfolioRepository.class);
        UtilisateurClient utilisateurClient = mock(UtilisateurClient.class);
        MailService mailService = mock(MailService.class);
        when(portfolioRepository.findByUserId(10L)).thenReturn(Optional.of(portfolio));
        when(candidatureRepository.existsByUserIdAndHackathonId(10L, 5L)).thenReturn(true);
        RecrutementService service = new RecrutementService(
                candidatureRepository, portfolioRepository, utilisateurClient, mailService);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.preselect(new CandidatureRequest(20L, 10L, 5L)));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verifyNoInteractions(utilisateurClient, mailService);
    }

    private Portfolio portfolio(Long userId, Long hackathonId, boolean visible, int rank, double score, int solved) {
        Portfolio portfolio = new Portfolio(userId);
        portfolio.setVisible(visible);
        portfolio.setParticipations(List.of(new Participation(hackathonId, "Hackathon", rank, score, solved)));
        return portfolio;
    }
}