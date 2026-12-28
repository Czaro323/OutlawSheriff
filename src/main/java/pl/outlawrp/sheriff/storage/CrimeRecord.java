package pl.outlawrp.sheriff.storage;

public record CrimeRecord(long date, String crime, int stars, int jailSeconds, int fine, String by) {}
