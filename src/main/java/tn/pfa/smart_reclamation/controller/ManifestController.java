package tn.pfa.smart_reclamation.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ManifestController {
    @GetMapping(value="/manifest.webmanifest", produces="application/manifest+json")
    public ClassPathResource manifest() {
        return new ClassPathResource("static/manifest.webmanifest");
    }
}