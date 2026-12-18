package edu.campusshield.security;

public record VerifiedSubject(
        String uid,
        String email,
        boolean emailVerified) {
}
