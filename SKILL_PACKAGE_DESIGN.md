# Skill Cross-Language Version Management Solution (v3.0)

## 1. What This Solves / What It Doesn't Solve

### 1.1 Pain Points Addressed

**The Skill version management problem across the company's AI teams.**

The company already has multiple AI project teams (Python, TypeScript, Java) using Skill (Markdown + frontmatter + static resources) to drive AI Agent behavior. Currently, Skills are distributed by manually copying directories, leading to:

1. **Version loss of control.** Skill sources are in various product team repositories. After copying to consumer projects, they lose upstream version management. When upstream releases v2.8.0, consumers might still be using v2.3.0 with no mechanism to detect updates.

2. **Inability to deliver patches precisely.** Product teams release long-term support versions based on v1.0. Customers report serious logic errors in Skills. Meanwhile, the mainline is developing v2.0 (with major changes). Fixes must branch from v1.0 to create v1.0.1 patches. Manual copying cannot support this branch maintenance scenario.

3. **Cross-language consumption friction.** Python teams use pip, TS teams use npm, Java teams use Maven. If Skills are only published to one ecosystem's repository, other teams must either install unfamiliar toolchains or write scripts to pull from non-native repositories—both approaches create friction, which is the top killer of adoption.

4. **Unclear responsibilities.** Skill bugs should be fixed by product teams, but code resides in consumer repositories. After fixing their own repositories, product teams must remember to sync with all consumers, which often gets missed.

### 1.2 What This Doesn't Solve

1. **Runtime Skill loading mechanism.** How projects read Skill files, store them in databases, cache them in memory—these logic are outside this solution's scope. Projects maintain existing implementations unchanged. This solution only addresses **development/build phase** how to obtain correct version Skill files to local directories.

2. **Skill content specifications.** Skill Markdown format, template structure, and other content standards are defined by product teams themselves. This solution doesn't involve them.

3. **Dependencies between Skills.** Currently, there are no dependencies between Skills (Skill A doesn't depend on Skill B). This solution doesn't design dependency resolution mechanisms. If Skill dependencies emerge in the future, separate design is needed.

4. **Runtime hot updates for Skills.** Hot updates (applying new Skill versions without service restart) are the responsibility of respective products or services, not within this solution's scope.

## 2. Solution Overview: Multi-Publish from Single Source

### 2.1 Core Idea

Each business project (Gradle/TS/Python, etc.) maintains a `skills/` directory in its own repository. Under this directory, there are one or more Skill subdirectories, each with its own `SKILL.md`. **The frontmatter of SKILL.md is the sole metadata source**—no additional metadata files (like `skill.yaml`, `package.json`, etc.) are introduced. CI build scripts, when detecting Skill directories in the project, call the `skillPack` tool to parse SKILL.md frontmatter, automatically generate package description files for each language ecosystem, and publish them to Maven private repository, npm registry, and PyPI private repository respectively.

Each language team consumes using their familiar package managers: Java team uses `mvn`, TS team uses `npm`, Python team uses `pip`.

```
    my-ai-project/
    ├── src/
    ├── build.gradle.kts
    └── skills/
        ├── tan-report-creator/
        │   ├── SKILL.md        ← Sole metadata source (frontmatter)
        │   ├── templates/
        │   └── themes/
        └── slide-creator/
            ├── SKILL.md
            └── ...

                  │ CI build script detects skills/ directory, calls skillPack
                  ▼
    ┌─────────────────────────────────┐
    │        skillPack publish        │
    │     --source skills/*           │
    │                                 │
    │  Parse SKILL.md frontmatter     │
    │  Generate pom.xml + assembly.xml│
    │  Generate package.json          │
    │  Generate pyproject.toml + __init__.py│
    └───────┬─────────┬─────────┬─────┘
            │         │         │
            ▼         ▼         ▼
        Maven repo  npm repo  PyPI repo
            │         │         │
            ▼         ▼         ▼
        Java team  TS team   Python team
        (pom.xml)  (npm i)   (pip install)
```

SKILL.md's frontmatter is itself YAML format, with sufficient expressive power. Fields needed by build pipelines (`name`, `version`, `group`) placed in frontmatter are not abrupt—they are inherently Skill identity information.

### 2.3 Design Principles

1. **Single metadata source.** SKILL.md frontmatter is the sole definition location for Skill name, version, grouping, and all other metadata. `pom.xml`, `package.json`, `pyproject.toml` are all derived products from frontmatter by CI scripts and should not be manually edited.

2. **Zero burden for Skill authors.** Skill authors only need to maintain SKILL.md and content files (templates, themes, etc.). All packaging and publishing logic are handled by unified CI scripts. Skill authors don't need to understand Maven, npm, or PyPI packaging details.

3. **Native experience for consumers.** Each language team installs Skills using their own package manager, without needing to install other language toolchains.

4. **Version semantics consistent with code projects.** Skills use semver version numbers, support branch maintenance (v1.0.x patch line vs v2.0 development line), and support version range constraints (`^1.0.0` can get 1.0.1 patch but won't get 2.0.0).

## 3. SKILL.md Frontmatter Field Definitions

### 3.1 Build-Related Fields

The following fields are read by `skillPack` build tool for generating package description files for each ecosystem:

| Field | Required | Description |
|------|----------|-------------|
| `name` | Yes | Skill unique identifier, kebab-case. Mapped to package names in each ecosystem (see Section 4 for details) |
| `version` | Yes | Semver version number (e.g., `1.9.0`). Build script reads version from this field and writes to all package description files |
| `group` | Yes | Skill organization identifier, used to distinguish Skills from different product lines or teams in large teams. Mapping rules see below |
| `description` | Yes | Brief description of Skill. Serves both Skill runtime discovery and `description` field in package description files |

### 3.2 Cross-Ecosystem Mapping of `group` Field

`group` solves the problem: In large teams, multiple product lines develop Skills, needing a namespace to avoid name conflicts and identify ownership. This concept has counterparts in each language ecosystem:

| Ecosystem | `group` Mapping | Example (`group: com.mycompany.myai`, `name: tan-report-creator`) |
|-----------|----------------|------------------------------------------------------------------|
| Maven | `groupId` | `com.mycompany.myai:tan-report-creator` |
| npm | scope (`@` prefix) | `@mycompany-myai/tan-report-creator` |
| PyPI | Package name prefix | `mycompany-myai-tan-report-creator` |

`group` values should use reverse domain name format (e.g., `com.mycompany.myai`), consistent with Maven's `groupId` convention. `skill-pack` script is responsible for converting it to namespace format for each ecosystem:

- Maven: Use directly as `groupId`
- npm: Take last two segments, connect with `-`, add `@` prefix (`com.mycompany.myai` → `@mycompany-myai`)
- PyPI: Take last two segments, connect with `-` as package name prefix (`com.mycompany.myai` → `mycompany-myai-`)

Mapping rules are uniformly implemented in `skillPack`. Skill authors only need to write `group` once.

### 3.3 Runtime Fields (Don't Affect Build)

Product teams can define their own other fields in SKILL.md as needed. This solution doesn't constrain them and they don't affect packaging.

### 3.4 Frontmatter Example

Using `tan-report-creator` as example, modified SKILL.md header:

```yaml
---
name: tan-report-creator
version: 1.9.0
group: com.mycompany.myai
description: Generate structured HTML reports, supporting mixed content like text, charts, KPIs, timelines
trigger: "write report, generate report, do report, research report, data report"
not-for: "PPT/slides (use slide-creator), data analysis (use data-analysis)"
user-invocable: true
metadata:
  display_name: Report Generation
  icon:
    svg: '<svg ...>...</svg>'
---

# tan-report-creator

Generate beautiful, single-file HTML reports ...
```

Compared to common frontmatter, the only changes are adding `group` and `version` fields. `name`, `description`, etc. already exist and don't need modification.

## 4. Skill Directory Structure

Example Skill directory structure in business projects:

```
my-ai-project/
├── src/
├── build.gradle.kts
└── skills/
    ├── tan-report-creator/     ← Each Skill has a subdirectory
    │   ├── SKILL.md            ← Main Skill file (frontmatter = sole metadata source)
    │   ├── references/         ← Reference docs (optional)
    │   ├── templates/          ← Template files (optional)
    │   ├── themes/             ← Theme files (optional)
    │   └── examples/           ← Examples (optional)
    └── slide-creator/
        ├── SKILL.md
        └── templates/
```

`pom.xml`, `package.json`, `pyproject.toml` and other package description files **are not in the repository**. They are dynamically generated by `skillPack` to temporary directories during build.

### 4.1 Packaging Rules

`skillPack` packages all Git-tracked files in the specified Skill directory (i.e., output of `git ls-files` in that directory), plus `.gitignore` itself.

`.gitignore` already excludes most files that shouldn't be distributed (`node_modules/`, `__pycache__/`, `.DS_Store`, etc.). Skill authors only need to maintain `.gitignore` well, no additional packaging configuration needed.

Additionally, `skillPack` hard-codes exclusion of the following files that must be Git-tracked but shouldn't be packaged:

```
.github/
.gitlab-ci.yml
```

## 5. Unified Build Tool (skillPack)

`skillPack` is a standalone executable binary tool written in **Java** and compiled via **GraalVM Native Image** (doesn't depend on JVM). CI build scripts call it when detecting Skill directories in projects. All business projects share the same binary.

`skillPack` parses SKILL.md frontmatter, generates package description files for each ecosystem, and executes publishing.

**CLI Interface:**

```bash
# Publish single Skill
skillPack --source skills/report-creator publish

# Publish all Skills under skills/ directory (shell glob expansion)
skillPack --source skills/* publish

# Publish all Skills under skills/ directory (tool automatically traverses subdirectories)
skillPack --source skills/ publish

# Publish only to specified ecosystem (separate retry)
skillPack --source skills/report-creator publish --target maven
skillPack --source skills/report-creator publish --target npm
skillPack --source skills/report-creator publish --target pypi

# Build only, don't publish
skillPack --source skills/report-creator build
```

### 5.1 Maven Publishing

**Package coordinate mapping rules:**

| frontmatter field | Maven coordinate |
|-------------------|------------------|
| `group: com.mycompany.myai` | `groupId: com.mycompany.myai` |
| `name: tan-report-creator` | `artifactId: tan-report-creator` |
| `version: 1.9.0` | `<version>1.9.0</version>` |

`skillPack` generates `pom.xml` (`packaging: pom` + `maven-assembly-plugin`) and `assembly.xml`, packages content files into zip, attaches `classifier=skill` for precise filtering by consumers.

**Publish command:** `mvn package deploy`

Published artifact filename: `tan-report-creator-1.9.0-skill.zip`.

**Java Consumer (Maven):**

```xml
<!-- 1. Declare dependency (type and classifier both required) -->
<dependency>
  <groupId>com.mycompany.myai</groupId>
  <artifactId>tan-report-creator</artifactId>
  <version>1.9.0</version>
  <type>zip</type>
  <classifier>skill</classifier>
</dependency>
```

```xml
<!-- 2. Define extraction directory (default target/skills, modify as needed) -->
<properties>
  <skills.output.dir>${project.build.directory}/skills</skills.output.dir>
</properties>
```

```xml
<!-- 3. Auto-extract during build (only extract classifier=skill dependencies) -->
<plugin>
  <artifactId>maven-dependency-plugin</artifactId>
  <executions>
    <execution>
      <id>unpack-skills</id>
      <phase>generate-resources</phase>
      <goals><goal>unpack-dependencies</goal></goals>
      <configuration>
        <includesClassifiers>skill</includesClassifiers>
        <outputDirectory>${skills.output.dir}</outputDirectory>
      </configuration>
    </execution>
  </executions>
</plugin>
```

`<includesClassifiers>skill</includesClassifiers>` precisely matches Skill artifacts, won't mis-extract other zip-type dependencies in the project.

Extracted directory structure:

```
target/skills/
├── tan-report-creator/
│   ├── SKILL.md
│   ├── templates/
│   └── themes/
└── slide-creator/
    ├── SKILL.md
    └── ...
```

**Java Consumer (Gradle):**

```kotlin
// build.gradle.kts

// 1. Declare custom configuration
val skills by configurations.creating

// 2. Declare dependency (classifier specified via artifact syntax)
dependencies {
    skills("com.mycompany.myai:tan-report-creator:1.9.0:skill@zip")
    skills("com.mycompany.myai:slide-creator:2.8.0:skill@zip")
}

// 3. Define extraction directory (modify as needed)
val skillsOutputDir = layout.buildDirectory.dir("skills").get().asFile.path

// 4. Extraction task
tasks.register<Copy>("unpackSkills") {
    skills.resolvedConfiguration.resolvedArtifacts.forEach { artifact ->
        from(zipTree(artifact.file))
        into(skillsOutputDir)
    }
}

// 5. Auto-execute before compilation
tasks.named("processResources") {
    dependsOn("unpackSkills")
}
```

### 5.2 npm Publishing

**Package name mapping rules:**

| frontmatter field | npm field |
|-------------------|-----------|
| `group: com.mycompany.myai` | scope: `@mycompany-myai` |
| `name: tan-report-creator` | `@mycompany-myai/tan-report-creator` |
| `version: 1.9.0` | `"version": "1.9.0"` |
| `description` | `"description"` |

`skillPack` generates `package.json`, `files` field is auto-generated based on packaging rules (Section 4.1).

**Publish command:** `npm publish`

**TS Consumer:**

```json
{
  "dependencies": {
    "@mycompany-myai/tan-report-creator": "^1.9.0"
  }
}
```

After `npm install`, files are in `node_modules/@mycompany-myai/tan-report-creator/`. Reading example:

```typescript
import { readFileSync } from "fs";
import { resolve } from "path";

// Read directly from node_modules
const skillDir = resolve(
  require.resolve("@mycompany-myai/tan-report-creator/SKILL.md"),
  ".."
);
const skillContent = readFileSync(resolve(skillDir, "SKILL.md"), "utf-8");
```

npm doesn't have unpack mechanism like Maven. Files are fixed in `node_modules/`. If project needs to copy Skill files to custom directory, add postinstall script in `package.json`:

```json
{
  "scripts": {
    "postinstall": "cp -r node_modules/@mycompany-myai/*/  ./resources/skills/"
  }
}
```

### 5.3 PyPI Publishing

PyPI's support for pure content packages is less natural than npm and Maven, requiring additional handling.

**Package name mapping rules:**

| frontmatter field | PyPI field |
|-------------------|------------|
| `group: com.mycompany.myai` | prefix: `mycompany-myai-` |
| `name: tan-report-creator` | `mycompany-myai-tan-report-creator` |
| `version: 1.9.0` | `version = "1.9.0"` |

**`skillPack` PyPI build process:**

1. Create temporary build directory
2. Create Python package directory (`mycompany_myai_tan_report_creator/`, `-` in name becomes `_`)
3. Copy content files to package directory
4. Generate `__init__.py` (auto, Skill author doesn't perceive)
5. Generate `pyproject.toml` (auto, includes `package-data` declaration and `entry-points` registration)
6. Execute `python -m build` + `twine upload`

**Auto-generated `__init__.py`:**

```python
"""Skill: tan-report-creator"""
__version__ = "1.9.0"

from pathlib import Path
SKILL_DIR = Path(__file__).parent
"""Directory where Skill content files are located."""
```

**Auto-generated `pyproject.toml` (entry-points section):**

`skillPack` always registers `agent-skills` entry point group for each Skill package, regardless of whether consumers use auto-discovery:

```toml
[project.entry-points."agent-skills"]
tan-report-creator = "mycompany_myai_tan_report_creator:SKILL_DIR"
```

**Python Consumer (Basic Usage):**

```
# requirements.txt
mycompany-myai-tan-report-creator==1.9.0
```

Read directly from `site-packages`:

```python
from mycompany_myai_tan_report_creator import SKILL_DIR

skill_content = (SKILL_DIR / "SKILL.md").read_text(encoding="utf-8")
templates_dir = SKILL_DIR / "templates"
```

If project needs to copy Skill files to custom directory (like `resources/skills/`), add step in build script:

```python
# scripts/extract_skills.py
import shutil
from pathlib import Path

from mycompany_myai_tan_report_creator import SKILL_DIR as report_dir
from mycompany_myai_slide_creator import SKILL_DIR as slide_dir

output = Path("resources/skills")
for skill_dir in [report_dir, slide_dir]:
    dest = output / skill_dir.name
    if dest.exists():
        shutil.rmtree(dest)
    shutil.copytree(skill_dir, dest)
```

```bash
pip install -r requirements.txt
python scripts/extract_skills.py
```

**Python Consumer (Advanced: Auto-discover All Installed Skills):**

In basic usage, each new Skill dependency requires manually modifying the import list in the extract script. When projects have many Skill dependencies or frequent changes, use `agent-skills` entry point group to auto-discover all installed Skills without individual imports:

```python
# scripts/extract_skills.py (auto-discovery version)
import shutil
from importlib.metadata import entry_points
from pathlib import Path

output = Path("resources/skills")

for ep in entry_points(group="agent-skills"):
    skill_dir: Path = ep.load()
    dest = output / ep.name
    if dest.exists():
        shutil.rmtree(dest)
    shutil.copytree(skill_dir, dest)
    print(f"  {ep.name} → {dest}")
```

`entry_points(group="agent-skills")` scans all packages in current Python environment that registered `agent-skills` entry point, returning each Skill's name and `SKILL_DIR` path. Adding new Skills only requires `pip install`, extract script doesn't need modification.

Same mechanism can be used for runtime auto-loading:

```python
from importlib.metadata import entry_points

def load_all_skills() -> dict[str, Path]:
    """Auto-discover and return all installed Skill directories."""
    return {ep.name: ep.load() for ep in entry_points(group="agent-skills")}
```

`pip install` doesn't support custom installation directories. Files are fixed in `site-packages`. Above extract script is the recommended way to copy files to project's expected directory.

## 6. Version Management Strategy

### 6.1 Version Number Specification

Skills use semver (`MAJOR.MINOR.PATCH`):

| Change Type | Version Change | Example |
|-------------|----------------|---------|
| Fix logic errors, typos in Skill | PATCH +1 | 1.0.0 → 1.0.1 |
| Add templates, triggers, extend capabilities | MINOR +1 | 1.0.1 → 1.1.0 |
| Major Skill structure changes, frontmatter field incompatible changes | MAJOR +1 | 1.1.0 → 2.0.0 |

### 6.2 Branch Maintenance (Patch Scenario)

Typical scenario: v1.0 already released to customers (long-term support), mainline developing v2.0. Customer reports serious logic error in v1.0.

```
main ──●──●──●──●──●──●──●──  (v2.0 developing)
        \
         ●── release/1.0 ──●── v1.0.1 (patch)
```

Operation flow:

1. Create `release/1.0` branch from v1.0.0 tag
2. Fix bug on `release/1.0`, modify SKILL.md frontmatter `version: 1.0.1`
3. Create tag `v1.0.1`, CI triggers, publish 1.0.1 to three repositories
4. Consumer projects declaring `^1.0.0` will automatically get 1.0.1 on next build

### 6.3 Three-End Version Consistency Guarantee

`version` in SKILL.md frontmatter is the sole source. `skillPack` tool writes it to `pom.xml`, `package.json`, `pyproject.toml`.

CI build scripts can pass expected version number via `--expected-version` parameter or CI environment variables (`CI_COMMIT_TAG` / `GITHUB_REF_NAME` / `TAG_NAME`) when calling `skillPack`. `skillPack` verifies consistency with frontmatter `version` and rejects publishing if inconsistent.

**Handling partial publishing failures:**

Three-end publishing may partially succeed due to network or repository failures. Countermeasures:

1. Three publishing steps in CI build script execute independently. Any failure marks entire build as failed.
2. Failed publishing steps can be retried separately (`skillPack publish --target maven` / `--target npm` / `--target pypi`)
3. Each repository's version query API can be used to verify three-end consistency (can be scheduled inspection task)

### 6.4 Consumer End Version Locking

| Ecosystem | Locking Mechanism | Range Constraint Example |
|-----------|-------------------|--------------------------|
| Maven | `pom.xml` exact version or version range | `[1.0,2.0)` |
| npm | `package-lock.json` | `^1.0.0` |
| PyPI | `pip freeze` / `requirements.txt` | `>=1.0.0,<2.0.0` |

Each ecosystem's version locking mechanism is mature and doesn't need additional design.

## 7. CI Build Script Integration

### 7.1 Trigger Method

Company uses Jenkins centralized build scripts (`zyy_build_patch.sh`, etc.). Skill publishing is triggered by adding recognition logic in build scripts, without each business project needing separate CI pipeline configuration.

### 7.2 Build Script Integration Example

```bash
# Add Skill recognition logic in zyy_build_patch.sh
if [ -d "skills" ]; then
    echo "Detected skills/ directory, starting Skill publishing..."
    /mycompany/ssp/build/tools/skillPack --source skills/ publish
fi
```

`skillPack` binary is placed by operations in fixed CI server path, shared by all business projects.

### 7.3 Build Steps

```
┌──────────────────┐     ┌──────────────┐     ┌───────────────────┐
│  1. Validation   │────→│  2. Build     │────→│  3. Publish       │
│                  │     │              │     │                   │
│ - Parse SKILL.md │     │ - skillPack  │     │ - mvn deploy      │
│   frontmatter    │     │   generate   │     │ - npm publish     │
│ - name/version/  │     │   (generate  │     │ - twine upload    │
│   group/desc     │     │    three sets│     │                   │
│   required check │     │    of package│     │ Any failure → build│
│ - version vs     │     │    desc files)│     │   failed          │
│   expected match │     │ - mvn package│     │ Support separate  │
│                  │     │ - npm pack   │     │   retry           │
│                  │     │ - python     │     │                   │
│                  │     │   -m build   │     │                   │
└──────────────────┘     └──────────────┘     └───────────────────┘
```

### 7.4 CI Environment Requirements

CI server needs to install:

| Tool | Purpose | Description |
|------|---------|-------------|
| Python 3.9+ | PyPI packaging and publishing | `build`, `twine` |
| Node.js 18+ | npm packaging and publishing | `npm` CLI |
| JDK 11+ / Maven 3.8+ | Maven packaging and publishing | `mvn` CLI |
| `skillPack` | Unified build tool | GraalVM Native Image single binary, ~15-20MB |

`skillPack` itself doesn't depend on JVM, but calling external commands like `mvn`, `npm`, `python -m build` still requires corresponding toolchains. If CI environment不方便 simultaneously install three toolchains, can use Docker image containing all tools.

## 8. Extending to New Language Ecosystems

If future .NET or Rust teams also need to consume Skills, extension method:

1. Add a new generator in `skillPack`, define `group` → NuGet namespace mapping rules
2. Add a new publishing step in CI build script
3. Skill directories in business projects don't need any changes—SKILL.md frontmatter remains unchanged

Each new language ecosystem costs: add generation logic in `skill-pack` + add publishing step in CI pipeline. Skill authors are completely unaware.

## 9. Migration Guide

### 9.1 Skill Transformation

Existing Skills need to ensure the following fields exist in SKILL.md frontmatter:

| Field | Transformation Action |
|-------|----------------------|
| `name` | Usually exists, confirm format is kebab-case |
| `version` | If missing, supplement, initial version建议 `1.0.0` |
| `group` | New, fill according to team/product line agreement (e.g., `com.mycompany.myai`) |
| `description` | Usually exists, confirm it exists |

After transformation, confirm Skill directory is under business project's `skills/`, notify operations to enable `skillPack` call in CI build script, first publish to three repositories.

### 9.2 Consumer Project Transformation

Each consumer project adds Skill dependencies according to its own language ecosystem:

| Project Language | Transformation Action |
|------------------|----------------------|
| Java | Add Skill dependency in `pom.xml` or `build.gradle.kts` (`type=zip, classifier=skill`), configure extraction to specified directory during build |
| TypeScript | Add Skill's npm dependency in `package.json`, read from `node_modules` |
| Python | Add Skill's pip dependency in `requirements.txt`, read via `SKILL_DIR` constant or copy to project's expected directory in build script |

After adding dependencies, delete manually copied Skill directories in project. Runtime Skill loading logic doesn't need modification.

### 9.3 Suggested Migration Order

Start with simplest Skills (only SKILL.md, no附属 resources), verify complete publish→consume flow, then migrate complex Skills containing templates/, themes/, etc.

## 10. Solution Limitations

1. **CI environment needs three toolchains.** Publishing pipeline runner needs to simultaneously install JDK/Maven, Node.js/npm, Python/pip. Can be solved via Docker image, but image volume is large.

2. **PyPI end package structure is not natural enough.** Pure content packages are packaged as Python modules with `__init__.py` and package directory. This is PyPI ecosystem's structural limitation, no better workaround. Transparent to Skill authors (auto-handled by `skill-pack`), but Python consumers need to locate files via `SKILL_DIR` constant rather than direct `import`.

3. **Partial failure in three-end publishing needs handling.** Although not unique to this solution, it does increase operational concerns.

4. **`skillPack` tool itself needs maintenance.** As infrastructure for all Skill publishing, its stability directly affects all Skill publishing processes.建议 platform team unified maintenance with comprehensive test coverage.

---

*Document Version: v3.0 | Date: 2026-04*
| Version Info | Description |
|--------------|-------------|
| v2.3 → v3.0 | Tool language changed to Java + GraalVM Native Image; command name changed to `skillPack`; `--skill-dir` changed to `--source`, supports batch publishing; main scenario changed to existing business projects embedding `skills/` directory; CI integration changed to Jenkins build script recognition trigger; version verification added `TAG_NAME` (Jenkins) and `--expected-version` parameter |
| v2.2 → v2.3 | Maven publishing attaches `classifier=skill`, consumers filter by classifier precisely; Gradle example synchronized; Python added `agent-skills` entry point auto-discovery mechanism |
| v2.1 → v2.2 | Consumer end examples extended—Maven supports custom extraction directory, added Gradle example, npm and Python supplemented copying to custom directory solutions |
| v2.0 → v2.1 | Removed `files` field and `.skillignore`, packaging rules simplified to "Git-tracked files + hard-coded exclusion of CI files" |
| v1.0 → v2.0 | Removed `skill.yaml`, using SKILL.md frontmatter as sole metadata source; added `group` field