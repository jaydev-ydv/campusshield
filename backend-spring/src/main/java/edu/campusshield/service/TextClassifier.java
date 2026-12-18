package edu.campusshield.service;

import java.util.Map;
import java.util.Optional;

/**
 * Clean extension point for narrative classification inside Spring Boot,
 * avoiding a separate Python microservice.
 */
public interface TextClassifier {

    record CategorySuggestion(
            String categoryCode,
            double confidence,
            Map<String, Object> labelScores) {}

    Optional<CategorySuggestion> classify(String narrative);
}
