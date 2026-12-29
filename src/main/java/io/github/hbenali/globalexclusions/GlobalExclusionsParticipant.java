package io.github.hbenali.globalexclusions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;
import org.apache.maven.AbstractMavenLifecycleParticipant;
import org.apache.maven.MavenExecutionException;
import org.apache.maven.RepositoryUtils;
import org.apache.maven.artifact.handler.manager.ArtifactHandlerManager;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.model.Dependency;
import org.apache.maven.model.DependencyManagement;
import org.apache.maven.model.Exclusion;
import org.apache.maven.model.Plugin;
import org.apache.maven.model.Profile;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.artifact.ArtifactTypeRegistry;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.collection.DependencyCollectionException;
import org.eclipse.aether.graph.DependencyNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Adds the banned artifacts as exclusions to every declared dependency before Maven resolves them. */
@Named
@Singleton
public class GlobalExclusionsParticipant extends AbstractMavenLifecycleParticipant {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExclusionsParticipant.class);
    private static final String PLUGIN_KEY = "io.github.hbenali:global-exclusions-maven-plugin";
    private static final String PREFIX = "globalExclusions.";
    /** Deliberately outside the {@code globalExclusions.} namespace, where every property is a ban. */
    private static final String FAIL = "global-exclusions.fail";
    private static final Pattern PART = Pattern.compile("[A-Za-z0-9_.-]+|\\*");

    private final RepositorySystem repositorySystem;
    private final ArtifactHandlerManager artifactHandlers;

    @Inject
    public GlobalExclusionsParticipant(RepositorySystem repositorySystem, ArtifactHandlerManager artifactHandlers) {
        this.repositorySystem = repositorySystem;
        this.artifactHandlers = artifactHandlers;
    }

    @Override
    public void afterProjectsRead(MavenSession session) throws MavenExecutionException {
        Map<MavenProject, List<Rule>> configured = new LinkedHashMap<>();
        List<String> declared = new ArrayList<>();
        for (MavenProject project : session.getProjects()) {
            rejectConfiguration(project);
            List<Rule> rules = rules(project);
            if (rules.isEmpty()) {
                continue;
            }
            configured.put(project, rules);
            // Dependencies differing only by classifier or type give the same message. Keep one per module, not per
            // build: two modules can share an artifactId.
            Set<String> messages = new LinkedHashSet<>();
            for (Dependency dependency : project.getDependencies()) {
                for (Rule rule : rules) {
                    if (rule.matches(dependency.getGroupId(), dependency.getArtifactId())) {
                        messages.add(project.getArtifactId() + " declares " + dependency.getGroupId() + ":"
                                + dependency.getArtifactId() + ", banned by " + rule);
                    }
                }
            }
            declared.addAll(messages);
        }
        failOn(declared);

        Set<Rule> unused = new LinkedHashSet<>();
        configured.values().forEach(unused::addAll);
        boolean complete = true;
        List<String> found = new ArrayList<>();
        for (Map.Entry<MavenProject, List<Rule>> entry : configured.entrySet()) {
            // Report first: once the exclusions are in place the banned artifacts are gone from the graph.
            MavenProject project = entry.getKey();
            boolean fail = failMode(session, project);
            Set<String> relocated = new LinkedHashSet<>();
            Set<String> banned = new LinkedHashSet<>();
            boolean read = report(session, project, entry.getValue(), unused, relocated, fail ? banned : null);
            declared.addAll(relocated);
            found.addAll(banned);
            complete &= read;
            if (!fail) {
                exclude(project, entry.getValue());
            } else if (!read) {
                found.add(project.getArtifactId() + ": the dependency graph could not be read, so it cannot be checked");
            }
        }
        if (complete) {
            unused.forEach(rule -> LOG.warn("Global exclusion {} matched nothing in this build", rule));
        }
        failOn(declared);
        if (!found.isEmpty()) {
            throw new MavenExecutionException(
                    "Banned dependencies found:\n  " + String.join("\n  ", found), (Throwable) null);
        }
    }

    /** On if the command line, the project, an active profile or any parent asks for it: nothing can turn it off. */
    private static boolean failMode(MavenSession session, MavenProject project) throws MavenExecutionException {
        List<Properties> sources = new ArrayList<>();
        sources.add(session.getUserProperties());
        for (MavenProject current = project; current != null; current = current.getParent()) {
            sources.add(current.getModel().getProperties());
            sources.add(current.getOriginalModel().getProperties());
            current.getActiveProfiles().forEach(profile -> sources.add(profile.getProperties()));
        }
        boolean fail = false;
        for (Properties properties : sources) {
            String value = properties.getProperty(FAIL);
            if (value == null || value.contains("${")) {
                continue;
            }
            if (!value.trim().equals("true") && !value.trim().equals("false")) {
                throw invalid(FAIL + " is '" + value + "', expected true or false", project);
            }
            fail |= value.trim().equals("true");
        }
        return fail;
    }

    /** Ignoring a configuration block would mean bans that silently do not apply. */
    private static void rejectConfiguration(MavenProject project) throws MavenExecutionException {
        Plugin plugin = project.getPlugin(PLUGIN_KEY);
        if (plugin != null && (plugin.getConfiguration() != null || !plugin.getExecutions().isEmpty())) {
            throw invalid("the plugin takes no <configuration> or <executions>, use " + PREFIX + "* properties",
                    project);
        }
    }

    /** An exclusion cannot remove a direct declaration, so the ban would silently not apply. */
    private static void failOn(List<String> declared) throws MavenExecutionException {
        if (!declared.isEmpty()) {
            throw new MavenExecutionException(
                    "Banned dependencies declared directly:\n  " + String.join("\n  ", declared), (Throwable) null);
        }
    }

    /**
     * The rules of the project and of all its parents, one per {@code globalExclusions.*} property. Maven merges
     * properties by name, so a child or a profile reusing a name would replace a ban: read what each POM says too.
     */
    private static List<Rule> rules(MavenProject project) throws MavenExecutionException {
        Set<Rule> rules = new LinkedHashSet<>();
        for (MavenProject current = project; current != null; current = current.getParent()) {
            add(rules, current.getModel().getProperties(), current);
            addWritten(rules, current.getOriginalModel().getProperties(), current);
            // Two active profiles can reuse a name too.
            for (Profile profile : current.getActiveProfiles()) {
                addWritten(rules, profile.getProperties(), current);
            }
        }
        return List.copyOf(rules);
    }

    /** A placeholder is only meaningful once interpolated, which the effective model has already done. */
    private static void addWritten(Set<Rule> rules, Properties written, MavenProject project)
            throws MavenExecutionException {
        Properties literal = new Properties();
        literal.putAll(written);
        literal.values().removeIf(value -> value.toString().contains("${"));
        add(rules, literal, project);
    }

    private static void add(Set<Rule> rules, Properties properties, MavenProject project)
            throws MavenExecutionException {
        for (String name : new TreeSet<>(properties.stringPropertyNames())) {
            if (name.startsWith(PREFIX)) {
                rules.add(parse(name, properties.getProperty(name), project));
            } else if (name.toLowerCase(Locale.ROOT).startsWith("globalexclusion")) {
                throw invalid("property " + name + " must start with '" + PREFIX + "'", project);
            }
        }
    }

    private static Rule parse(String name, String value, MavenProject project) throws MavenExecutionException {
        String[] parts = value.trim().split(":", -1);
        if (parts.length != 2 || !PART.matcher(parts[0]).matches() || !PART.matcher(parts[1]).matches()
                || (parts[0].equals("*") && parts[1].equals("*"))) {
            throw invalid(name + " is '" + value + "', expected groupId:artifactId where one of them may be '*'",
                    project);
        }
        return new Rule(parts[0], parts[1]);
    }

    private static MavenExecutionException invalid(String problem, MavenProject project) {
        return new MavenExecutionException(
                "Invalid global exclusion in " + project.getArtifactId() + ": " + problem, project.getFile());
    }

    private static void exclude(MavenProject project, List<Rule> rules) {
        for (Dependency dependency : project.getDependencies()) {
            for (Rule rule : rules) {
                boolean present = dependency.getExclusions().stream()
                        .anyMatch(e -> rule.groupId().equals(e.getGroupId())
                                && rule.artifactId().equals(e.getArtifactId()));
                if (!present) {
                    Exclusion exclusion = new Exclusion();
                    exclusion.setGroupId(rule.groupId());
                    exclusion.setArtifactId(rule.artifactId());
                    dependency.addExclusion(exclusion);
                }
            }
        }
    }

    /**
     * Finds each banned artifact, with one path per direct dependency that brings it in. They are logged, or added to
     * {@code found} in fail mode. Returns false if the graph could not be read.
     */
    private boolean report(
            MavenSession session, MavenProject project, List<Rule> rules, Set<Rule> unused, Set<String> declared,
            Set<String> found) {
        ArtifactTypeRegistry types = RepositoryUtils.newArtifactTypeRegistry(artifactHandlers);
        CollectRequest request = new CollectRequest();
        request.setRepositories(project.getRemoteProjectRepositories());
        project.getDependencies()
                .forEach(d -> request.addDependency(RepositoryUtils.toDependency(d, types)));
        DependencyManagement management = project.getDependencyManagement();
        if (management != null) {
            management.getDependencies()
                    .forEach(d -> request.addManagedDependency(RepositoryUtils.toDependency(d, types)));
        }
        try {
            DefaultRepositorySystemSession repositorySession =
                    new DefaultRepositorySystemSession(session.getRepositorySession());
            repositorySession.setWorkspaceReader(
                    new ReactorPoms(session.getAllProjects(), repositorySession.getWorkspaceReader()));
            // In fail mode nothing is removed, so only what really ends up in the tree may fail the build.
            Map<String, String> winners = found == null ? null : resolved(repositorySession, request);
            // No conflict resolution: a subtree that loses a version conflict now can win it once a banned node is
            // gone, so its bans are in effect and must be seen.
            repositorySession.setDependencyGraphTransformer(null);
            // Maven 4's collector also leaves such subtrees unread unless told not to.
            repositorySession.setConfigProperty("aether.dependencyCollector.bf.skipper", "false");
            DependencyNode root = repositorySystem
                    .collectDependencies(repositorySession, request)
                    .getRoot();
            Map<String, Set<String>> removed = new LinkedHashMap<>();
            for (DependencyNode child : root.getChildren()) {
                Map<String, String> paths = new LinkedHashMap<>();
                Set<List<DependencyNode>> visited = Collections.newSetFromMap(new IdentityHashMap<>());
                if (winners != null) {
                    // A ban that only sits below a version-conflict loser is still wanted: not "matched nothing".
                    markUsed(child, rules, unused, Collections.newSetFromMap(new IdentityHashMap<>()));
                }
                find(child, "", rules, unused, winners, paths, visited);
                paths.forEach((artifact, path) ->
                        removed.computeIfAbsent(artifact, key -> new LinkedHashSet<>()).add(path));
            }
            // A root child that still matches was declared under other coordinates and relocated here.
            for (DependencyNode child : root.getChildren()) {
                Artifact artifact = child.getArtifact();
                for (Rule rule : rules) {
                    if (rule.matches(artifact.getGroupId(), artifact.getArtifactId())) {
                        String coordinates =
                                artifact.getGroupId() + ":" + artifact.getArtifactId() + ":" + artifact.getVersion();
                        removed.remove(coordinates);
                        declared.add(project.getArtifactId() + " gets " + coordinates
                                + ", reached by a direct declaration (relocated from " + child.getRelocations()
                                + "), banned by " + rule);
                        break;
                    }
                }
            }
            removed.forEach((artifact, paths) -> paths.forEach(path -> {
                if (found == null) {
                    LOG.info("{}: excluding {} {}", project.getArtifactId(), artifact, path);
                } else {
                    found.add(project.getArtifactId() + ": " + artifact + " " + path);
                }
            }));
            return true;
        } catch (DependencyCollectionException e) {
            LOG.warn("{}: {}the dependency graph could not be read: {}", project.getArtifactId(),
                    found == null ? "exclusions applied, but the report is unavailable, " : "", e.getMessage());
            return false;
        }
    }

    /** The version that wins each artifact's conflict, for everything left in the tree. */
    private Map<String, String> resolved(DefaultRepositorySystemSession repositorySession, CollectRequest request)
            throws DependencyCollectionException {
        List<DependencyNode> pending = new ArrayList<>(
                repositorySystem.collectDependencies(repositorySession, request).getRoot().getChildren());
        Map<String, String> winners = new HashMap<>();
        Set<DependencyNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        while (!pending.isEmpty()) {
            DependencyNode node = pending.remove(pending.size() - 1);
            if (seen.add(node)) {
                winners.put(conflictKey(node.getArtifact()), node.getArtifact().getBaseVersion());
                pending.addAll(node.getChildren());
            }
        }
        return winners;
    }

    private static String conflictKey(Artifact artifact) {
        return artifact.getGroupId() + ":" + artifact.getArtifactId() + ":" + artifact.getExtension() + ":"
                + artifact.getClassifier();
    }

    /** {@code visited} holds child lists already walked: without conflict resolution the graph repeats them. */
    private static void find(DependencyNode node, String path, List<Rule> rules, Set<Rule> unused,
            Map<String, String> winners, Map<String, String> removed, Set<List<DependencyNode>> visited) {
        Artifact artifact = node.getArtifact();
        String coordinates = artifact.getGroupId() + ":" + artifact.getArtifactId() + ":" + artifact.getVersion();
        // In fail mode: the version Maven picks for this artifact, null if it is not in the tree at all.
        String winner = winners == null ? null : winners.get(conflictKey(artifact));
        if (winners != null && winner == null) {
            return;
        }
        // Nothing below another version than the picked one reaches the tree. A banned artifact is still listed when
        // a path asks for another version: that dependency brings it in too.
        boolean loser = winner != null && !winner.equals(artifact.getBaseVersion());
        for (Rule rule : rules) {
            if (matches(rule, node)) {
                markUsed(node, rules, unused, Collections.newSetFromMap(new IdentityHashMap<>()));
                removed.putIfAbsent(coordinates, "via " + path);
                if (winners == null) {
                    return; // excluding it takes its whole subtree
                }
                break; // nothing is removed in fail mode: what is below the picked version is in the tree too
            }
        }
        if (!loser && visited.add(node.getChildren())) {
            String next = path.isEmpty() ? coordinates : path + " > " + coordinates;
            node.getChildren().forEach(child -> find(child, next, rules, unused, winners, removed, visited));
        }
    }

    /** Rules matching below an excluded artifact are still wanted: they must not be reported as unused. */
    private static void markUsed(
            DependencyNode node, List<Rule> rules, Set<Rule> unused, Set<List<DependencyNode>> visited) {
        rules.stream().filter(rule -> matches(rule, node)).forEach(unused::remove);
        if (visited.add(node.getChildren())) {
            node.getChildren().forEach(child -> markUsed(child, rules, unused, visited));
        }
    }

    /** A ban on a relocated (old) name still removes the artifact, so it counts as a match. */
    private static boolean matches(Rule rule, DependencyNode node) {
        return Stream.concat(Stream.of(node.getArtifact()), node.getRelocations().stream())
                .anyMatch(artifact -> rule.matches(artifact.getGroupId(), artifact.getArtifactId()));
    }
}
