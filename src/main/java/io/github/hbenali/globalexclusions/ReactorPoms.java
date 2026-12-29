package io.github.hbenali.globalexclusions;

import java.io.File;
import java.util.List;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.repository.WorkspaceReader;
import org.eclipse.aether.repository.WorkspaceRepository;

/**
 * Lets the report read the POMs of sibling modules. Maven registers its own reactor reader only after
 * {@code afterProjectsRead}, and a module it cannot read silently looks like it has no dependencies.
 */
final class ReactorPoms implements WorkspaceReader {

    private final List<MavenProject> projects;
    private final WorkspaceReader fallback;
    private final WorkspaceRepository repository = new WorkspaceRepository("global-exclusions");

    ReactorPoms(List<MavenProject> projects, WorkspaceReader fallback) {
        this.projects = projects;
        this.fallback = fallback;
    }

    @Override
    public WorkspaceRepository getRepository() {
        return repository;
    }

    @Override
    public File findArtifact(Artifact artifact) {
        if (artifact.getExtension().equals("pom")) {
            for (MavenProject project : projects) {
                if (project.getGroupId().equals(artifact.getGroupId())
                        && project.getArtifactId().equals(artifact.getArtifactId())
                        && project.getVersion().equals(artifact.getBaseVersion())) {
                    return project.getFile();
                }
            }
        }
        return fallback == null ? null : fallback.findArtifact(artifact);
    }

    @Override
    public List<String> findVersions(Artifact artifact) {
        return fallback == null ? List.of() : fallback.findVersions(artifact);
    }
}
