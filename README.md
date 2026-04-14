# Skill Package Management Tool

[中文版本](README_zh_CN.md)

## Overview

This project provides a unified cross-language Skill version management solution for the company's AI teams. It enables Skills (Markdown + frontmatter + static resources) to be published to multiple language ecosystems (Maven, npm, PyPI) from a single source.

## Key Features

- **Single Source of Truth**: SKILL.md frontmatter is the only metadata source
- **Multi-Ecosystem Publishing**: Automatically generates package descriptions for Maven, npm, and PyPI
- **Version Management**: Supports semver versioning with branch maintenance for patches
- **Zero Burden for Skill Authors**: Authors only need to maintain SKILL.md and content files
- **Native Consumer Experience**: Each language team uses their familiar package manager

## Project Structure

```
skill-pack/                    # Main tool directory
├── build.gradle              # Gradle build configuration
├── settings.gradle           # Gradle settings
└── src/
    └── main/java/com/mycompany/skillpack/  # Java source code
```

## Quick Start

### For Skill Authors

1. Create a `skills/` directory in your project
2. Add Skill subdirectories with `SKILL.md` files
3. Ensure frontmatter includes: `name`, `version`, `group`, `description`
4. CI build script will automatically detect and publish Skills

### For Skill Consumers

**Java (Maven):**
```xml
<dependency>
  <groupId>com.mycompany.myai</groupId>
  <artifactId>tan-report-creator</artifactId>
  <version>1.9.0</version>
  <type>zip</type>
  <classifier>skill</classifier>
</dependency>
```

**TypeScript (npm):**
```json
{
  "dependencies": {
    "@mycompany-myai/tan-report-creator": "^1.9.0"
  }
}
```

**Python (pip):**
```txt
mycompany-myai-tan-report-creator==1.9.0
```

## Documentation

- **[SKILL_PACKAGE_DESIGN.md](SKILL_PACKAGE_DESIGN.md)** - Complete design documentation (English)
- **[SKILL_PACKAGE_DESIGN_zh_CHS.md](SKILL_PACKAGE_DESIGN_zh_CHS.md)** - Complete design documentation (Chinese)

## Building the Tool

The tool is built using Gradle and compiled to a native binary using GraalVM Native Image:

```bash
./gradlew build
```

## CI Integration

The tool is designed to be integrated into Jenkins build scripts. When a `skills/` directory is detected, the build script automatically calls `skillPack` to publish Skills to all three ecosystems.

## Version Management

- Uses semantic versioning (semver): MAJOR.MINOR.PATCH
- Supports branch maintenance for patches (e.g., v1.0.x line vs v2.0 development)
- Version consistency guaranteed across all three ecosystems

## Contributing

This is an internal company tool. Please contact the platform team for contributions or issues.

## License

Internal company project.