package com.adaptiverpg.analytics;

/**
 * Latent player competence categories estimated by the Bayesian skill model.
 */
public enum SkillLevel {
    BEGINNER(0.0),
    INTERMEDIATE(0.5),
    ADVANCED(1.0);

    private final double numericWeight;

    SkillLevel(double numericWeight) {
        this.numericWeight = numericWeight;
    }

    public double getNumericWeight() {
        return numericWeight;
    }
}
