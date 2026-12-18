package edu.campusshield.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Lightweight, deterministic rule-based classifier inside Spring Boot.
 */
@Component
public class RuleBasedTextClassifier implements TextClassifier {

    private record Rule(String categoryCode, List<String> keywords) {}

    private static final List<Rule> RULES = List.of(
            new Rule("HARASSMENT", List.of("harass", "stalking", "stalked", "catcall", "unwanted")),
            new Rule("PHYSICAL_ASSAULT", List.of("assault", "attacked", "hit", "beaten", "fight", "violence")),
            new Rule("THEFT", List.of("stolen", "theft", "robbed", "missing laptop", "missing phone")),
            new Rule("MEDICAL_EMERGENCY", List.of("ambulance", "fainted", "bleeding", "injury", "unconscious")),
            new Rule("LIGHTING_HAZARD", List.of("dark", "street light", "broken light", "unlit", "no light")),
            new Rule("INFRASTRUCTURE_HAZARD", List.of("broken", "wire", "spark", "slippery", "railing", "flooded")));

    @Override
    public Optional<CategorySuggestion> classify(String narrative) {
        if (narrative == null || narrative.isBlank()) {
            return Optional.empty();
        }
        String lower = narrative.toLowerCase(Locale.ROOT);
        for (Rule rule : RULES) {
            for (String kw : rule.keywords()) {
                if (lower.contains(kw)) {
                    double confidence = 0.65;
                    return Optional.of(new CategorySuggestion(
                            rule.categoryCode(),
                            confidence,
                            Map.of(rule.categoryCode(), confidence)));
                }
            }
        }
        return Optional.empty();
    }
}
