# CI/CD Flow — Development Version and Branch Handling

This document describes the GitHub Actions workflows, branching strategy, and version management used to build, test, and release the judo-spring-maven-plugin.

## Branch Model

The project uses a GitFlow-based branching strategy. All branches have specific purposes and version management rules.

```mermaid
gitDiagram
    commit id: "init"
    branch develop
    checkout develop
    commit id: "dev-1"
    branch feature/JNG-1
    checkout feature/JNG-1
    commit id: "feat-1"
    commit id: "feat-2"
    checkout develop
    merge feature/JNG-1 id: "merge-feat-1"
    branch feature/JNG-3
    checkout feature/JNG-3
    commit id: "feat-3"
    checkout develop
    merge feature/JNG-3 id: "merge-feat-3"
    branch release/1.0-beta1
    checkout release/1.0-beta1
    commit id: "stabilize"
    branch bugfix/JNG-4
    checkout bugfix/JNG-4
    commit id: "fix"
    checkout release/1.0-beta1
    merge bugfix/JNG-4 id: "merge-fix"
    checkout master
    merge release/1.0-beta1 id: "v1.0"
    checkout develop
    merge release/1.0-beta1 id: "back-merge"
```

| Branch Pattern | Base | Purpose |
|---------------|------|---------|
| `develop` | — | Latest development sources of the active version |
| `feature/JNG-xxx_summary` | `develop` | New feature development |
| `release/x.y-qualifier` | `develop` | Release stabilization (prefix `release/` reserved for CI) |
| `bugfix/JNG-xxx_summary` | release branch | Bug fixes during release testing — must be applied to newer versions too |
| `support/JNG-xxx_summary` | release branch | Minor changes for a previous release — merged back to release branch on update |
| `hotfix/JNG-xxx_summary` | `master` | Urgent fixes applied to both release and master branches |
| `master` | — | Latest released (stable) sources |

## Version Numbering

Versions follow semantic versioning with branch-specific rules:

| Event | Version Change |
|-------|---------------|
| Start a feature branch | No change |
| Start a release branch | 2nd number incremented on `develop` |
| Start a bugfix branch | No change (fixes applied pre-release) |
| Start a support branch | 3rd number incremented |
| Start a hotfix branch | 4th number incremented |

On `develop` and `increment/*` branches, CI generates dynamic versions in the format: `major.minor.qualifier.YYYYMMDD_commitId_branchName`.

On `master` and `release/*` branches, the version comes directly from `pom.xml` (with `-SNAPSHOT` stripped).

## GitHub Actions Workflows

### build.yml — Main CI Pipeline

The primary build workflow runs on every push to `develop` and on pull requests targeting `develop`, `master`, `increment/*`, or `release/*`.

```mermaid
flowchart TD
    Trigger["Push to develop / PR to develop, master,<br/>increment/*, release/*"]
    Trigger --> BranchCheck{Branch type?}

    BranchCheck -->|master, release/*| StaticVersion["Version from pom.xml<br/>(without -SNAPSHOT)"]
    BranchCheck -->|develop, increment/*| DynamicVersion["Version: major.minor.qual<br/>.date_commitId_branch"]

    StaticVersion --> Build
    DynamicVersion --> Build

    Build["Build & Deploy to Nexus<br/>(with GPG signing)"]
    Build --> Tag["Create git tag<br/>v&lt;version&gt;"]
    Tag --> MergeCheck{increment/* or release/*?}

    MergeCheck -->|Yes| MergeTag["Create merge-pr/&lt;version&gt; tag"]
    MergeTag --> TriggerMerge["Triggers merge-pr-tagged.yml"]
    MergeCheck -->|No| DevCheck{develop?}

    DevCheck -->|Yes| Release["Build changelog<br/>Create GitHub prerelease"]
    DevCheck -->|No| Done["Done"]
```

**Key steps:** checkout, JDK 21 setup, Maven build with `deploy`, artifact signing (`-Psign-artifacts`), deploy to Judong Nexus (`-Prelease-judong`), optional Sonar analysis (develop only), Discord notification.

**Runtime:** `judong` self-hosted runner, 30-minute timeout.

### merge-pr-tagged.yml — PR Merge Automation

Triggered when a `merge-pr/*` tag is pushed (created by `build.yml` for increment/release branches).

```mermaid
flowchart TD
    Trigger["Push on merge-pr/* tag"]
    Trigger --> Extract["Extract version from tag name"]
    Extract --> VersionCheck{Version format?}

    VersionCheck -->|"major.minor.qualifier<br/>(release)"| MergeMaster["Merge PR to master"]
    MergeMaster --> TriggerRelease["Triggers create-release-on-master.yml"]

    VersionCheck -->|"Other<br/>(increment)"| SquashDevelop["Squash PR to develop"]
    SquashDevelop --> TriggerBuild["Triggers build.yml"]

    MergeMaster --> Cleanup["Delete merge-pr tag"]
    SquashDevelop --> Cleanup
```

### create-release-on-master.yml — Release Publication

Triggered when code is pushed to `master` (typically via merge from a release branch).

```mermaid
flowchart LR
    Push["Push to master"] --> Version["Get version from tag"]
    Version --> Changelog["Build changelog"]
    Changelog --> Release["Create GitHub release<br/>(latest)"]
```

### release.yml — Release Management

Manually triggered to promote `develop` into a release. Accepts an optional version parameter (`auto` uses the POM version).

```mermaid
flowchart TD
    Manual["Manual trigger<br/>(version: 'auto' or specific)"]
    Manual --> VersionCalc{Given version?}

    VersionCalc -->|auto| FromPOM["Release version from pom.xml"]
    VersionCalc -->|specific| Given["Use given version"]

    FromPOM --> Next["Next version = qualifier + 1"]
    Given --> Next

    Next --> PRMaster["Create PR to master<br/>with release version"]
    Next --> PRDevelop["Create PR to develop<br/>with next version"]

    PRMaster --> BuildA["Triggers build.yml"]
    PRDevelop --> BuildB["Triggers build.yml"]
```

### Other Workflows

| Workflow | Purpose |
|----------|---------|
| `bump-version.yml` | Manages version number updates for next development cycle |
| `build-dependabot.yml` | Runs build verification on Dependabot PRs |
| `jira-description-to-pr.yml` | Syncs JIRA issue descriptions to GitHub PR bodies |
| `delete-old-draft-releases.yml` | Cleans up old draft GitHub releases |
| `sync-labels.yml` | Synchronizes GitHub issue/PR labels |

## Development Rules

> **Important:** Every commit must reference a JIRA ticket number. The golden rule: *there is no commit without a ticket number* (`JNG-xxx`).

Issue tracking is managed in [JIRA](https://blackbelt.atlassian.net/jira/dashboards).
