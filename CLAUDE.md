# global-exclusions-maven-plugin

Maven build extension that applies project-wide dependency exclusions.

## Commands

- Build and test: `mvn verify` (integration tests under `src/it/`, run by maven-invoker-plugin).
- Another Maven: `mvn verify -Dinvoker.mavenHome=/path/to/apache-maven-X`. CI does this for each line.
- The tests use an empty `src/it/settings.xml`, so they resolve from Maven Central, not from local mirrors.

## Layout

- `GlobalExclusionsParticipant.java`: reads the rules, reports, adds the exclusions in `afterProjectsRead`.
- `ReactorPoms.java`: lets the report read sibling module POMs.
- `META-INF/sisu/javax.inject.Named`: hand-written component index.

## Conventions and gotchas

- Maven registers its reactor reader after `afterProjectsRead`. Without `ReactorPoms`, the report silently sees sibling
  modules as having no dependencies. Guarded by `src/it/multi-module`.
- Report before adding the exclusions, or there is nothing left to report.
- Bans are properties, not plugin configuration: Maven merges configuration lists by position, which silently dropped
  bans. Effective properties still let a child or profile replace one by name, so each parent's and each active
  profile's written properties are read too (`src/it/*-reuse*`).
- The report graph is collected without conflict resolution: a subtree that loses now can win once a ban applies
  (`src/it/conflict-loser`).

## Releasing

See `RELEASING.md`.
