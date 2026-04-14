# Skill 包管理工具

[English Version](README.md)

## 概述

本项目为公司 AI 团队提供统一的跨语言 Skill 版本管理解决方案。它支持从单一源将 Skill（Markdown + frontmatter + 静态资源）发布到多个语言生态系统（Maven、npm、PyPI）。

## 主要特性

- **单一元数据来源**：SKILL.md frontmatter 是唯一的元数据来源
- **多生态系统发布**：自动生成 Maven、npm 和 PyPI 的包描述文件
- **版本管理**：支持语义化版本控制，支持分支维护补丁
- **Skill 作者零负担**：作者只需维护 SKILL.md 和内容文件
- **消费端原生体验**：每个语言团队使用熟悉的包管理器

## 项目结构

```
skill-pack/                    # 主工具目录
├── build.gradle              # Gradle 构建配置
├── settings.gradle           # Gradle 设置
└── src/
    └── main/java/com/mycompany/skillpack/  # Java 源代码
```

## 快速开始

### 对于 Skill 作者

1. 在项目中创建 `skills/` 目录
2. 添加包含 `SKILL.md` 文件的 Skill 子目录
3. 确保 frontmatter 包含：`name`、`version`、`group`、`description`
4. CI 构建脚本将自动检测并发布 Skills

### 对于 Skill 消费者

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

## 文档

- **[SKILL_PACKAGE_DESIGN.md](SKILL_PACKAGE_DESIGN.md)** - 完整设计文档（英文）
- **[SKILL_PACKAGE_DESIGN_zh_CHS.md](SKILL_PACKAGE_DESIGN_zh_CHS.md)** - 完整设计文档（中文）

## 构建工具

该工具使用 Gradle 构建，并通过 GraalVM Native Image 编译为原生二进制文件：

```bash
./gradlew build
```

## CI 集成

该工具设计用于集成到 Jenkins 构建脚本中。当检测到 `skills/` 目录时，构建脚本会自动调用 `skillPack` 将 Skills 发布到所有三个生态系统。

## 版本管理

- 使用语义化版本控制（semver）：MAJOR.MINOR.PATCH
- 支持分支维护补丁（例如，v1.0.x 线与 v2.0 开发线）
- 确保所有三个生态系统的版本一致性

## 贡献

这是公司内部工具。如有贡献或问题，请联系平台团队。

## 许可证

公司内部项目。