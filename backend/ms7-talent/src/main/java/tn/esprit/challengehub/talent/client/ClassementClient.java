package tn.esprit.challengehub.talent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "classement-service", path = "/api/classements")
public interface ClassementClient {

    @GetMapping("/{hackathonId}")
    List<Ranking> getClassement(@PathVariable("hackathonId") Long hackathonId);

    record Ranking(String equipeId, int rang, double totalPoints) {}

    @GetMapping("/{hackathonId}/resolveurs")
    List<Long> getEquipesResolveuses(
            @PathVariable("hackathonId") Long hackathonId,
            @RequestParam("problemeId") Long problemeId);
}