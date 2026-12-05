
package tn.esprit.challengehub.probleme.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import tn.esprit.challengehub.probleme.dto.CasDeTestRequest;
import tn.esprit.challengehub.probleme.entity.CasDeTest;
import tn.esprit.challengehub.probleme.service.CasDeTestService;

import java.util.List;

@RestController
@RequestMapping("/api/problemes")
@RequiredArgsConstructor
public class CasDeTestController {

    private final CasDeTestService service;

    @GetMapping("/{problemeId}/cas-tests")
    public List<CasDeTest> getByProbleme(
            @PathVariable Long problemeId) {
        return service.getByProbleme(problemeId);
    }

    @GetMapping("/cas-tests/{id}")
    public CasDeTest getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @PostMapping("/{problemeId}/cas-tests")
    @ResponseStatus(HttpStatus.CREATED)
    public CasDeTest add(
            @PathVariable Long problemeId,
            @Valid @RequestBody CasDeTestRequest request) {
        return service.add(problemeId, request);
    }

    @PutMapping("/cas-tests/{id}")
    public CasDeTest update(
            @PathVariable Long id,
            @Valid @RequestBody CasDeTestRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/cas-tests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
