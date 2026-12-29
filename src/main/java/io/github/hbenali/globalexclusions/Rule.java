package io.github.hbenali.globalexclusions;

/** One banned artifact. {@code groupId} or {@code artifactId} may be {@code *}, not both. */
record Rule(String groupId, String artifactId) {

    boolean matches(String group, String artifact) {
        return (groupId.equals("*") || groupId.equals(group))
                && (artifactId.equals("*") || artifactId.equals(artifact));
    }

    @Override
    public String toString() {
        return groupId + ":" + artifactId;
    }
}
