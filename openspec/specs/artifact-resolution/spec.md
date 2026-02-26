# Artifact Resolution Specification

## Purpose

`ArtifactResolver` and `ResourceList` provide Maven artifact resolution, archive extraction, and classpath resource scanning capabilities used by the plugin to locate JSL models, template cartridges, and dependency artifacts.

## Architecture

`ArtifactResolver` is a `@Builder`-annotated class that wraps the Eclipse Aether `RepositorySystem` for Maven artifact resolution. It resolves artifacts via `mvn:` URLs, extracts files/directories from JAR/ZIP/TAR/BZ2 archives, and matches dependencies by coordinates. `ResourceList` is a static utility that scans classpath URLs (directories and JAR files) for resources matching a regex pattern.

Key relationships:
- `ArtifactResolver` depends on `MavenProject`, `RepositorySystem`, `RepositorySystemSession`, and `List<RemoteRepository>`
- `ResourceList` operates independently on a `Set<URL>` of classpath entries
- `TransformerWorkflowMojo` uses both to resolve JSL files and template directories

## Requirements

### Requirement: Maven Artifact URL Resolution

`ArtifactResolver.getArtifact()` SHALL resolve artifacts from `mvn:` URLs, optionally extracting files from within archives.

#### Scenario: Simple mvn: URL
- **GIVEN** URL `mvn:hu.blackbelt.judo.meta:hu.blackbelt.judo.meta.jsl.model:1.0.0`
- **WHEN** `getArtifact()` is called
- **THEN** the artifact is resolved via Aether `RepositorySystem.resolveArtifact()` and the artifact's local `File` is returned

#### Scenario: mvn: URL with archive sub-path
- **GIVEN** URL `mvn:group:artifact:1.0!path/inside/archive.jsl`
- **WHEN** `getArtifact()` is called
- **THEN** the artifact JAR is resolved, then `getFileFromArchive()` extracts the entry at `path/inside/archive.jsl` to a temp file

#### Scenario: Local file URL
- **GIVEN** URL `/absolute/path/to/file.jsl` (not starting with `mvn:`)
- **WHEN** `getArtifact()` is called
- **THEN** the file is returned directly as `new File(url)`, with a warning if it doesn't exist

### Requirement: Dependency Coordinate Matching

`ArtifactResolver.resolveArtifactFromDependencies()` SHALL match artifact coordinates against the project's dependency set.

#### Scenario: Match by groupId and artifactId
- **GIVEN** coordinates `org.hsqldb:hsqldb` and project has hsqldb as a dependency
- **WHEN** `resolveArtifactFromDependencies()` is called
- **THEN** an Aether `Artifact` with the dependency's version is returned

#### Scenario: No matching dependency
- **GIVEN** coordinates `com.unknown:artifact` not present in dependencies
- **WHEN** `resolveArtifactFromDependencies()` is called
- **THEN** `null` is returned

#### Scenario: Invalid coordinate format
- **GIVEN** coordinates that don't match `groupId:artifactId[:<ext>:<classifier>][:<version>]`
- **WHEN** `resolveArtifactFromDependencies()` is called
- **THEN** `IllegalArgumentException` is thrown with "Bad artifact coordinates"

### Requirement: Archive File Extraction

`ArtifactResolver.getFileFromArchive()` SHALL extract a single file from supported archive formats.

#### Scenario: Extract from JAR/ZIP
- **GIVEN** a `.jar` or `.zip` archive containing entry `model/Test.jsl`
- **WHEN** `getFileFromArchive(archive, "model/Test.jsl")` is called
- **THEN** the entry is extracted to a temp file and returned

#### Scenario: Extract from TAR.GZ
- **GIVEN** a `.tar.gz` archive
- **WHEN** `getFileFromArchive()` is called
- **THEN** the archive is decompressed with `GzipCompressorInputStream` then read with `TarArchiveInputStream`

#### Scenario: Extract from BZ2
- **GIVEN** a `.bz2` or `.tar.bzip2` archive
- **WHEN** `getFileFromArchive()` is called
- **THEN** the archive is decompressed with `BZip2CompressorInputStream` then read with `TarArchiveInputStream`

#### Scenario: Entry not found
- **GIVEN** a requested path that doesn't exist in the archive
- **WHEN** `getFileFromArchive()` is called
- **THEN** `null` is returned

### Requirement: Template Directory Extraction

`ArtifactResolver.getResolvedTemplateDirectory()` SHALL extract entire directories from JAR/ZIP archives for template cartridge resolution.

#### Scenario: JAR cartridge with sub-path
- **GIVEN** URL `mvn:group:cartridge:1.0!/templates`
- **WHEN** `getResolvedTemplateDirectory()` is called
- **THEN** all files under `templates/` in the JAR are extracted to a temp directory

#### Scenario: Non-archive artifact
- **GIVEN** a resolved artifact that is a plain directory (not JAR/ZIP)
- **WHEN** `getResolvedTemplateDirectory()` is called
- **THEN** the directory `File` is returned directly

### Requirement: Classpath Resource Scanning

`ResourceList.getResources()` SHALL scan classpath URLs for resources matching a regex pattern.

#### Scenario: Scan directory for JSL files
- **GIVEN** a `file://` URL pointing to a directory containing `Model.jsl` and `README.md`
- **WHEN** `getResources(log, urls, Pattern.compile(".*\\.jsl$"))` is called
- **THEN** the canonical path of `Model.jsl` is returned, `README.md` is excluded

#### Scenario: Scan JAR for JSL files
- **GIVEN** a `file://` URL pointing to a JAR containing `model/Base.jsl`
- **WHEN** `getResources()` is called with pattern `.*\.jsl$`
- **THEN** `"/path/to/jar.jar!model/Base.jsl"` is returned (absolute path + `!` + entry name)

#### Scenario: Recursive directory scanning
- **GIVEN** a directory with nested subdirectories containing matching files
- **WHEN** `getResourcesFromDirectory()` is called
- **THEN** all matching files in all subdirectories are included

#### Scenario: Unsupported URL protocol
- **GIVEN** a URL with a non-`file` protocol (e.g., `http://`)
- **WHEN** `getResources()` processes it
- **THEN** a warning "URL is not supported" is logged and the URL is skipped
