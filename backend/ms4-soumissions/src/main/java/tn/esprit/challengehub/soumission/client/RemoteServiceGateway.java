package tn.esprit.challengehub.soumission.client;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.stereotype.Component;
import tn.esprit.challengehub.soumission.exception.RemoteServiceUnavailableException;

import java.util.List;

@Component
public class RemoteServiceGateway {

    private final HackathonClient hackathonClient;
    private final ProblemeClient problemeClient;
    private final ExecutionClient executionClient;

    public RemoteServiceGateway(HackathonClient hackathonClient, ProblemeClient problemeClient,
                                ExecutionClient executionClient) {
        this.hackathonClient = hackathonClient;
        this.problemeClient = problemeClient;
        this.executionClient = executionClient;
    }

    @CircuitBreaker(name = "hackathonService", fallbackMethod = "hackathonFallback")
    public HackathonClient.HackathonInfo getHackathon(Long id) {
        return hackathonClient.getHackathon(id);
    }

    @CircuitBreaker(name = "hackathonService", fallbackMethod = "inscriptionsFallback")
    public HackathonClient.RegistrationInfo getInscriptions(Long equipeId, Long hackathonId) {
        return hackathonClient.getInscriptionsByTeam(equipeId, hackathonId);
    }

    @CircuitBreaker(name = "hackathonService", fallbackMethod = "membersFallback")
    public List<HackathonClient.MemberInfo> getTeamMembers(Long equipeId) {
        return hackathonClient.getTeamMembers(equipeId);
    }

    @CircuitBreaker(name = "hackathonService", fallbackMethod = "teamFallback")
    public HackathonClient.TeamInfo getTeam(Long equipeId) {
        return hackathonClient.getTeam(equipeId);
    }

    @CircuitBreaker(name = "problemeService", fallbackMethod = "problemeFallback")
    public ProblemeClient.ProblemeInfo getProbleme(Long id) {
        return problemeClient.getProbleme(id);
    }

    @CircuitBreaker(name = "executionService", fallbackMethod = "executionsFallback")
    public List<ExecutionClient.ExecutionResult> getBestExecutions(Long problemeId) {
        return executionClient.getBestExecutions(problemeId);
    }

    @CircuitBreaker(name = "executionService", fallbackMethod = "dispatchFallback")
    public void dispatchToExecution(String soumissionId) {
        executionClient.startExecution(new ExecutionClient.ExecutionRequest(soumissionId));
    }

    private HackathonClient.HackathonInfo hackathonFallback(Long id, Throwable cause) {
        throw unavailable("hackathon-service", cause);
    }

    private List<HackathonClient.MemberInfo> membersFallback(Long equipeId, Throwable cause) {
        throw unavailable("hackathon-service members", cause);
    }

    private HackathonClient.TeamInfo teamFallback(Long equipeId, Throwable cause) {
        throw unavailable("hackathon-service team", cause);
    }

    private HackathonClient.RegistrationInfo inscriptionsFallback(Long equipeId, Long hackathonId, Throwable cause) {
        throw unavailable("hackathon-service", cause);
    }

    private ProblemeClient.ProblemeInfo problemeFallback(Long id, Throwable cause) {
        throw unavailable("probleme-service", cause);
    }

    private List<ExecutionClient.ExecutionResult> executionsFallback(Long problemeId, Throwable cause) {
        throw unavailable("execution-service", cause);
    }

    private void dispatchFallback(String soumissionId, Throwable cause) {
        throw unavailable("execution-service", cause);
    }

    private RemoteServiceUnavailableException unavailable(String service, Throwable cause) {
        if (cause instanceof FeignException feignException && feignException.status() == 404) {
            return new RemoteServiceUnavailableException(
                    service + " does not expose the requested resource", cause);
        }
        return new RemoteServiceUnavailableException(service + " is unavailable; retry later", cause);
    }
}
