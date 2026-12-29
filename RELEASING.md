# Releasing

1. `main` is green, with no open Dependabot or code-scanning alerts.
2. Set the version in `pom.xml` and `README.md`, commit, push.
3. `git tag -s X.Y.Z -m X.Y.Z && git tag -v X.Y.Z && git push origin X.Y.Z`. Never move a pushed tag.
4. The workflow creates a draft release. Publish it: `gh release edit X.Y.Z --notes-file notes.md --draft=false`.
