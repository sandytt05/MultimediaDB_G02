package com.mdip.ported;

/** Equivalent of config.py; random seed settings. */
public final class ConfigModule {
    private ConfigModule(){}
    public static final long SEED=42;
    public static java.util.Random seededRandom(){return new java.util.Random(SEED);}
}
