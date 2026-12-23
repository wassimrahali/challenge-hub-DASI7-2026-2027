package tn.esprit.challengehub.soumission.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import feign.RetryableException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.challengehub.soumission.client.ExecutionClient;
import tn.esprit.challengehub.soumission.client.HackathonClient;
import tn.esprit.challengehub.soumission.client.ProblemeClient;
import tn.esprit.challengehub.soumission.client.RemoteServiceGateway;
import tn.esprit.challengehub.soumission.document.StatutSoumission;
import tn.esprit.challengehub.soumission.document.Soumission;
import tn.esprit.challengehub.soumission.dto.ExecutionTrigger;
import tn.esprit.challengehub.soumission.dto.MeilleureSolutionResponse;
import tn.esprit.challengehub.soumission.dto.SoumissionRequest;
import tn.esprit.challengehub.soumission.dto.SoumissionResponse;
import tn.esprit.challengehub.soumission.exception.RemoteServiceUnavailableException;
import tn.esprit.challengehub.soumission.repository.SoumissionRepository;

import java.nio.charset.StandardCharsets;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeoutException;

@Service
public class SoumissionService {

    private static final Logger log = LoggerFactory.getLogger(SoumissionService.class);

    private final SoumissionRepository repository;
    private final RemoteServiceGateway remoteServices;
    private final RabbitTemplate rabbitTemplate;
    private final SecurityAccessService accessService;
    private final String executionMode;
    private final String exchange;
    private final String routingKey;
    private final String internalToken;
    private final boolean validateProblemHackathon;

    public SoumissionService(
            SoumissionRepository repository,
            RemoteServiceGateway remoteServices,
            RabbitTemplate rabbitTemplate,
            SecurityAccessService accessService,
            @Value("${soumission.execution.mode}") String executionMode,
            @Value("${soumission.rabbitmq.exchange}") String exchange,
            @Value("${soumission.rabbitmq.routing-key}") String routingKey,
            @Value("${soumission.internal-token}") String internalToken,
            @Value("${soumission.validation.problem-hackathon-match:true}") boolean validateProblemHackathon) {
        this.repository = repository;
        this.remoteServices = remoteServices;
        this.rabbitTemplate = rabbitTemplate;
        this.accessService = accessService;
        this.executionMode = executionMode;
        this.exchange = exchange;
        this.routingKey = routingKey;
        this.internalToken = internalToken;
        this.validateProblemHackathon = validateProblemHackathon;
    }

    public Soumission create(SoumissionRequest request, Authentication authentication) {
        Long userId = accessService.userId(authentication).orElse(null);
        String keycloakId = accessService.keycloakId(authentication)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "A Keycloak subject is required"));

        HackathonClient.HackathonInfo hackathon = remoteServices.getHackathon(request.hackathonId());
        if (hackathon == null) {
            throw new RemoteServiceUnavailableException("hackathon-service returned no hackathon data", null);
        }
        if (!"EN_COURS".equals(hackathon.statut())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hackathon is not EN_COURS");
        }

        HackathonClient.RegistrationInfo inscription = remoteServices.getInscriptions(
                request.equipeId(), request.hackathonId());
        if (inscription == null || !request.hackathonId().equals(inscription.hackathonId())
                || !request.equipeId().equals(inscription.equipeId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Team is not registered for this hackathon");
        }
        HackathonClient.TeamInfo team = remoteServices.getTeam(request.equipeId());
        if (team == null || !keycloakId.equals(team.chefId())
                || !isTeamMember(remoteServices.getTeamMembers(request.equipeId()), keycloakId,
                accessService.ms1UserId(authentication).orElse(null))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the team leader may submit");
        }

        ProblemeClient.ProblemeInfo probleme = remoteServices.getProbleme(request.problemeId());
        if (probleme == null) {
            throw new RemoteServiceUnavailableException("probleme-service returned no problem data", null);
        }
        if (validateProblemHackathon && !request.hackathonId().equals(probleme.hackathonId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Problem does not belong to the requested hackathon");
        }
        if (probleme.langagesAcceptes() == null
                || !probleme.langagesAcceptes().contains(request.langage())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Problem does not declare support for the requested language");
        }

        Soumission soumission = new Soumission(null, request.hackathonId(), request.problemeId(),
                request.equipeId(), userId, request.langage(), request.code(),
                LocalDateTime.now(), StatutSoumission.EN_ATTENTE);
        soumission.setParticipantKeycloakId(keycloakId);
        Soumission saved = repository.save(soumission);
        dispatch(saved);
        return saved;
    }

    public SoumissionResponse getById(String id, Authentication authentication, String internalToken) {
        Soumission soumission = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));
        boolean serviceCredential = hasServiceRole(authentication) || matchesInternalToken(internalToken);
        Long userId = accessService.userId(authentication).orElse(null);
        String subject = accessService.keycloakId(authentication).orElse(null);
        boolean author = subject != null && subject.equals(soumission.getParticipantKeycloakId());
        author = author || (userId != null && userId.equals(soumission.getUserId()));
        boolean teamMember = !serviceCredential && !author && subject != null
                && isTeamMember(remoteServices.getTeamMembers(soumission.getEquipeId()), subject,
                accessService.ms1UserId(authentication).orElse(null));
        boolean organizer = !serviceCredential && !author && !teamMember
                && accessService.hasRole(authentication, "ORGANISATEUR")
                && isOrganizerOf(authentication, soumission.getHackathonId());
        if (!serviceCredential && !author && !teamMember && !organizer) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return SoumissionResponse.from(soumission);
    }

    public List<MeilleureSolutionResponse> getBestSolutions(Long problemeId, Authentication authentication) {
        if (!accessService.hasRole(authentication, "ORGANISATEUR")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the hackathon organizer may view solutions");
        }
        ProblemeClient.ProblemeInfo probleme = remoteServices.getProbleme(problemeId);
        if (probleme == null) {
            throw new RemoteServiceUnavailableException("probleme-service returned no problem data", null);
        }
        if (!accessService.hasRole(authentication, "ORGANISATEUR")
                || !isOrganizerOf(authentication, probleme.hackathonId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the hackathon organizer may view solutions");
        }

        List<ExecutionClient.ExecutionResult> executions;
        try {
            executions = remoteServices.getBestExecutions(problemeId);
        } catch (RemoteServiceUnavailableException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Best executions are temporarily unavailable", exception);
        }
        if (executions == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Best executions are temporarily unavailable");
        }

        List<MeilleureSolutionResponse> solutions = new ArrayList<>();
        for (ExecutionClient.ExecutionResult execution : executions) {
            Optional<Soumission> stored = repository.findById(execution.soumissionId());
            if (stored.isEmpty()) {
                log.warn("Execution {} references a missing submission", execution.soumissionId());
                continue;
            }
            Soumission soumission = stored.get();
            solutions.add(new MeilleureSolutionResponse(soumission.getId(), soumission.getProblemeId(),
                    soumission.getEquipeId(), soumission.getLangage(), soumission.getCode(),
                    soumission.getStatut(), execution.verdict(), execution.pourcentage(),
                    execution.dureeMs(), execution.executeeLe()));
        }
        return solutions;
    }

    public void updateStatus(String id, StatutSoumission statut, String suppliedToken,
                             Authentication authentication) {
        if (!matchesInternalToken(suppliedToken) && !hasServiceRole(authentication)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid internal service token");
        }
        Soumission soumission = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));
        if (statut == StatutSoumission.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid execution status update");
        }
        soumission.setStatut(statut);
        repository.save(soumission);
    }

    public List<Soumission> findPendingSubmissions(LocalDateTime before) {
        return repository.findByStatutAndDateSoumissionBefore(StatutSoumission.EN_ATTENTE, before);
    }

    public void retryDispatch(Soumission soumission) {
        dispatch(soumission);
    }

    private void dispatch(Soumission soumission) {
        String soumissionId = soumission.getId();
        try {
            if ("rabbitmq".equalsIgnoreCase(executionMode)) {
                rabbitTemplate.convertAndSend(exchange, routingKey, new ExecutionTrigger(soumissionId), message -> {
                    message.getMessageProperties().setContentType(MessageProperties.CONTENT_TYPE_JSON);
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    return message;
                });
            } else if ("rest".equalsIgnoreCase(executionMode)) {
                remoteServices.dispatchToExecution(soumissionId);
            } else {
                throw new IllegalStateException("Unsupported soumission.execution.mode: " + executionMode);
            }
        } catch (Exception exception) {
            int retryCount = soumission.getRetryCount() + 1;
            soumission.setRetryCount(retryCount);
            if (retryCount >= 10) {
                soumission.setStatut(StatutSoumission.ERREUR);
            }
            repository.save(soumission);

            if (isConnectionTimeoutOrNoFallback(exception)) {
                log.warn("Could not trigger execution for submission {}: {}", soumissionId, exception.getMessage());
            } else {
                log.warn("Could not trigger execution for submission {}; it will be retried",
                        soumissionId, exception);
            }
        }
    }

    private boolean isConnectionTimeoutOrNoFallback(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException || cause instanceof SocketException
                    || cause instanceof SocketTimeoutException || cause instanceof UnknownHostException
                    || cause instanceof TimeoutException
                    || cause instanceof RetryableException
                    || cause.getClass().getSimpleName().equals("NoFallbackAvailableException")) {
                return true;
            }
        }
        return false;
    }

    private boolean isOrganizerOf(Authentication authentication, Long hackathonId) {
        HackathonClient.HackathonInfo hackathon = remoteServices.getHackathon(hackathonId);
        if (hackathon == null) {
            return false;
        }
        String subject = accessService.keycloakId(authentication).orElse(null);
        if (subject != null && subject.equals(hackathon.organisateurSub())) {
            return true;
        }
        return accessService.ms1UserId(authentication)
                .map(userId -> userId.equals(hackathon.organisateurId()))
                .orElse(false);
    }

    private boolean isTeamMember(List<HackathonClient.MemberInfo> members, String subject, String ms1UserId) {
        return members != null && members.stream().anyMatch(member ->
                (subject != null && subject.equals(member.sub()))
                        || (ms1UserId != null && ms1UserId.equals(member.utilisateurId())));
    }

    private boolean matchesInternalToken(String suppliedToken) {
        if (internalToken == null || internalToken.isBlank() || suppliedToken == null) {
            return false;
        }
        return MessageDigest.isEqual(internalToken.getBytes(StandardCharsets.UTF_8),
                suppliedToken.getBytes(StandardCharsets.UTF_8));
    }

    private boolean hasServiceRole(Authentication authentication) {
        return accessService.hasRole(authentication, "MS5") || accessService.hasRole(authentication, "ADMIN");
    }
}