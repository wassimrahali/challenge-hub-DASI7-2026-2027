package tn.esprit.challengehub.probleme.controller;

import org.springframework.web.bind.annotation.*;
import tn.esprit.challengehub.probleme.service.ProblemeService;

@RestController
@RequestMapping("/api/problemes")
public class ProblemeController {

    private final ProblemeService service;

    public ProblemeController(ProblemeService service) {
        this.service = service;
    }

    @GetMapping("/test")
    public String test() {
        return service.test();
    }
}