# Releasing

1. `main` is green, with no open Dependabot or code-scanning alerts.
2. Set the version in `pom.xml` and `README.md`, commit, push.
3. `git tag -s X.Y.Z -m X.Y.Z && git tag -v X.Y.Z && git push origin X.Y.Z`. Never move a pushed tag.
4. The workflow creates a draft release. Publish it: `gh release edit X.Y.Z --notes-file notes.md --draft=false`.

## Maven Central

Enabled: each tag also uploads a signed deployment, which stays unpublished until you publish it at
<https://central.sonatype.com/publishing/deployments> (or drop it). A published version can never be removed.

Setup, for reference or after rotating a secret: create a Central Portal account and token, verify the `io.github.hbenali` namespace, publish a GPG
public key to a keyserver, then add the secrets `CENTRAL_USERNAME`, `CENTRAL_PASSWORD`, `GPG_PRIVATE_KEY` and
`MAVEN_GPG_PASSPHRASE` and set the repository variable `CENTRAL_PUBLISH` to `true`.
