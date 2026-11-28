package com.mdip;

/** Reproducibility settings corresponding to config.py. */
public final class Config {
    private Config(){}
    public static final long SEED=42L;
    public static final long PGD_SEED=0L; // attack_pgd.py overrides the general seed.
    public static final int DEFAULT_EPSILON=8;
    public static final int DEFAULT_STEPS=80;
    public static final int DEFAULT_STEP_SIZE=1;
    public static final String TARGET_LABEL="clock";
    public static final String SOURCE_LABEL="car";
    public static final double CONFIDENCE_THRESHOLD=0.60;
}
