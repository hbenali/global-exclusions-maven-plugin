# global-exclusions-maven-plugin

Ban an artifact once and remove it from every module's dependency tree, instead of repeating `<exclusion>` on each
dependency ([apache/maven#4412](https://github.com/apache/maven/issues/4412)).

**Status: early release**, on
[Maven Central](https://central.sonatype.com/artifact/io.github.hbenali/global-exclusions-maven-plugin): declare the
plugin and Maven downloads it. MIT licensed.

## Requirements

Maven 3.9 or later, running on Java 17 or later. CI tests the newest release of each Maven line from 3.9 on, weekly and
on every push (today 3.9.16, 3.10.3 and 4.0.0-rc-7). 3.9.0 to 3.9.15 are untested.

## Use

In the parent POM, declare the plugin once, then one property per banned artifact:

```xml
<properties>
  <!-- use jcl-over-slf4j -->
  <globalExclusions.logging>commons-logging:commons-logging</globalExclusions.logging>
</properties>

<build>
  <plugins>
    <plugin>
      <groupId>io.github.hbenali</groupId>
      <artifactId>global-exclusions-maven-plugin</artifactId>
      <version>0.2.1</version>
      <extensions>true</extensions>
    </plugin>
  </plugins>
</build>
```

The property name after `globalExclusions.` is free. The value is `groupId:artifactId`; one of the two may be `*`, and
`*` must be the whole value. A module gets its own bans, those of its active profiles and those of all its parents. A
child can add bans, not remove them, even by reusing a property name. A malformed value fails the build, and so does a
banned artifact that a module declares directly, including one Maven relocates to a banned name.

Property names starting with `globalexclusion` (any case) are reserved, so that a misspelled prefix fails the build.

The build log shows each removed artifact with one path for each direct dependency that brings it in, and warns about
bans that matched nothing in the projects of that build.

### Fail instead of removing

```xml
<global-exclusions.fail>true</global-exclusions.fail>
```

With this property (or `-Dglobal-exclusions.fail=true`) nothing is removed: the build fails and lists every banned
artifact in the dependency tree, with one path for each direct dependency that brings it in. The version shown is the
one that path asks for, which may not be the one Maven picks. What sits below a version-conflict loser does not count.
A child or profile can turn this on, never off. The build also fails if a dependency graph cannot be read.

A ban applies only to the modules that declare or inherit it: put it in the common parent.

## Overhead

On Apache Flink 1.20.0 (about 180 modules), `mvn -o validate` took 4.0 s without the plugin, 4.2 s with one ban and
4.4 s in fail mode: medians of five runs, warm local repository, Java 25, Maven 3.9.16.

## Limits

- **Consumers of your published artifacts are not affected.** The installed and deployed POMs are your original ones.
- Plugin dependencies are not touched, only project dependencies.
- A ban covers every classifier of an artifact: you cannot swap one variant for another (guice for `guice:no_aop`).
- IDE import: IntelliJ IDEA Community 2026.3.2 with its bundled Maven 3 leaves banned artifacts out of the module
  classpaths. Other IDEs, and IntelliJ with Maven 4, are untested.
- `-DglobalExclusions.x=...` on the command line is not read: bans live in POMs or settings profiles.
- A property written with a `${...}` placeholder can be replaced by a child or profile reusing its name.
- If Maven cannot read a module's dependency graph, then in the default mode the exclusions still apply, but there is
  no report for it and a direct declaration of a relocated artifact goes unnoticed (a warning says the report is
  unavailable).
- A `${...}` placeholder in a ban must be resolvable in the POM that declares it, not only in a child.
