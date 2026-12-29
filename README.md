# global-exclusions-maven-plugin

Ban an artifact once and remove it from every module's dependency tree, instead of repeating `<exclusion>` on each
dependency ([apache/maven#4412](https://github.com/apache/maven/issues/4412)).

**Status: early release.** Not on Maven Central. Install it into your local repository from the
[latest release](https://github.com/hbenali/global-exclusions-maven-plugin/releases/latest):

```sh
mvn install:install-file -Dfile=global-exclusions-maven-plugin-0.2.0.jar -DpomFile=global-exclusions-maven-plugin-0.2.0.pom
```

or build it from source with `mvn install`. MIT licensed.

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
      <version>0.2.0</version>
      <extensions>true</extensions>
    </plugin>
  </plugins>
</build>
```

Property names starting with `globalexclusion` (any case) are reserved: a misspelled prefix fails the build.

The property name after `globalExclusions.` is free. The value is `groupId:artifactId`; one of the two may be `*`, and
`*` must be the whole value. A module gets its own bans, those of its active profiles and those of all its parents. A
child can add bans, not remove them, even by reusing a property name. A malformed value fails the build, and so does a
banned artifact that a module declares directly, including one Maven relocates to a banned name.

The build log shows each removed artifact with one path for each direct dependency that brings it in, and warns about
bans that matched nothing in the projects of that build.

### Fail instead of removing

```xml
<global-exclusions.fail>true</global-exclusions.fail>
```

With this property (or `-Dglobal-exclusions.fail=true`) nothing is removed: the build fails and lists every banned
artifact in the dependency tree with its paths. Paths only go through the versions Maven picks: what sits below a
version-conflict loser does not count. If two dependencies ask for different versions of a banned artifact, only the
path to the picked one is listed; the next run shows the other. A child or profile can turn this on, never off. The
build also fails if a dependency graph cannot be read.

A ban applies only to the modules that declare or inherit it: put it in the common parent.

## Limits

- **Consumers of your published artifacts are not affected.** The installed and deployed POMs are your original ones.
- Plugin dependencies are not touched, only project dependencies.
- A ban covers every classifier of an artifact: you cannot swap one variant for another (guice for `guice:no_aop`).
- IDEs may not run build extensions when importing a project, so their classpath can differ. Not tested.
- CI tests the newest release of each Maven line from 3.9 on, weekly and on every push (today 3.9.16, 3.10.3 and
  4.0.0-rc-7). 3.9.0 to 3.9.15 are untested.
- `-DglobalExclusions.x=...` on the command line is not read: bans live in POMs or settings profiles.
- A property written with a `${...}` placeholder can be replaced by a child or profile reusing its name.
- If Maven cannot read a module's dependency graph, then in the default mode the exclusions still apply, but there is no report for it and a
  direct declaration of a relocated artifact goes unnoticed (a warning says the report is unavailable).
- A `${...}` placeholder in a ban must be resolvable in the POM that declares it, not only in a child.
