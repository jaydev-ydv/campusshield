package edu.campusshield.controller;

import edu.campusshield.domain.enums.ReportKind;
import edu.campusshield.exception.ApiExceptions;
import edu.campusshield.service.CatalogService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/locations")
    public Map<String, Object> listLocations(
            @RequestParam(name = "location_type", required = false) String locationType) {
        var items = catalogService.listLocations(locationType).stream()
                .map(ResponseSerializer::location)
                .toList();
        return Map.of("items", items);
    }

    @GetMapping("/categories")
    public Map<String, Object> listCategories(
            @RequestParam(name = "kind", required = false) String kindRaw) {
        ReportKind kind = null;
        if (kindRaw != null && !kindRaw.isBlank()) {
            try {
                kind = ReportKind.fromValue(kindRaw);
            } catch (IllegalArgumentException ex) {
                throw ApiExceptions.validationField(
                        "The request body failed validation.",
                        "kind",
                        "Must be one of: incident, concern.");
            }
        }
        var items = catalogService.listCategories(kind).stream()
                .map(ResponseSerializer::category)
                .toList();
        return Map.of("items", items);
    }
}
