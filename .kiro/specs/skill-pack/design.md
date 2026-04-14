# 设计文档：skillPack

## 概述

`skillPack` 是一个用 Java 编写、通过 GraalVM Native Image 编译为独立可执行二进制的 CLI 工具。它以 SKILL.md frontmatter 作为唯一元数据来源，自动生成 Maven、npm、PyPI 三个语言生态的包描述文件，并执行打包与发布命令，消除 Skill 跨语言分发的手动操作。

工具由 CI 构建脚本调用，识别到项目中存在 `skills/` 目录时自动触发。支持 `build`（仅构建）和 `publish`（构建+发布）两个子命令，通过 `--source` 指定 Skill 目录，通过 `--target` 限定发布目标生态。

### 关键设计决策

- **单一元数据来源**：所有包描述文件均从 SKILL.md frontmatter 派生，不引入额外元数据文件。
- **GraalVM Native Image**：编译为独立二进制，CI 服务器无需安装 JVM，启动速度快。
- **外部工具委托**：打包和发布命令（`mvn`、`npm`、`python -m build`、`twine`）委托给各生态原生工具，skillPack 只负责生成描述文件和编排调用。
- **各目标独立执行**：三个生态的发布步骤相互独立，任一失败不影响其他目标，支持单独重试。

---

## 架构

```
┌─────────────────────────────────────────────────────────────────┐
│                         skillPack CLI                           │
│                                                                 │
│  ┌──────────┐    ┌──────────────┐    ┌────────────────────────┐ │
│  │  CLI     │───▶│  Orchestrator│───▶│  Ecosystem Generators  │ │
│  │  Parser  │    │  (build /    │    │                        │ │
│  │(picocli) │    │   publish)   │    │  ┌──────────────────┐  │ │
│  └──────────┘    └──────┬───────┘    │  │  MavenGenerator  │  │ │
│                         │            │  └──────────────────┘  │ │
│  ┌──────────────────┐   │            │  ┌──────────────────┐  │ │
│  │  FrontmatterParser│◀──┤            │  │  NpmGenerator    │  │ │
│  │  (SnakeYAML)     │   │            │  └──────────────────┘  │ │
│  └──────────────────┘   │            │  ┌──────────────────┐  │ │
│                         │            │  │  PypiGenerator   │  │ │
│  ┌──────────────────┐   │            │  └──────────────────┘  │ │
│  │  FileListResolver│◀──┤            └────────────────────────┘ │
│  │  (git ls-files)  │   │                                       │
│  └──────────────────┘   │            ┌────────────────────────┐ │
│                         └───────────▶│  CommandExecutor       │ │
│  ┌──────────────────┐                │  (mvn/npm/python/twine)│ │
│  │  VersionValidator│                └────────────────────────┘ │
│  │  (CI tag check)  │                                           │
│  └──────────────────┘                                           │
└─────────────────────────────────────────────────────────────────┘
```

### 执行流程

```
skillPack [build|publish] --source <path> [--target <ecosystem>]
         │
         ▼
1. CLI 解析（picocli）
         │
         ▼
2. 版本一致性校验（CI tag / --expected-version）
         │
         ▼
3. 解析 SKILL.md frontmatter（SnakeYAML）
         │
         ▼
4. 确定打包文件列表（git ls-files + 硬编码排除）
         │
         ▼
5. 生成包描述文件（pom.xml + assembly.xml / package.json / pyproject.toml）
         │
         ▼
6. 执行打包命令（mvn package / npm pack / python -m build）
         │
         ▼
7. [仅 publish] 执行发布命令（mvn deploy / npm publish / twine upload）
```

---

## 组件与接口

### CLI 层（picocli）

使用 [picocli](https://picocli.info/) 框架解析命令行参数，支持 GraalVM Native Image 的反射配置。

```java
@Command(name = "skillPack", subcommands = {BuildCommand.class, PublishCommand.class})
public class SkillPackCli implements Runnable { ... }

@Command(name = "build")
public class BuildCommand implements Runnable {
    @Option(names = {"--source"}, arity = "1..*") List<Path> sources;
    @Option(names = {"--expected-version"}) String expectedVersion;
    // ...
}

@Command(name = "publish")
public class PublishCommand implements Runnable {
    @Option(names = {"--source"}, arity = "1..*") List<Path> sources;
    @Option(names = {"--target"}) EcosystemTarget target; // maven | npm | pypi | null(all)
    @Option(names = {"--expected-version"}) String expectedVersion;
    // ...
}
```

### FrontmatterParser

负责读取 SKILL.md 并解析 YAML frontmatter。

```java
public interface FrontmatterParser {
    SkillMetadata parse(Path skillDir) throws SkillPackException;
}
```

- 使用 SnakeYAML 解析 `---` 包裹的 YAML 块
- 校验 `name`（kebab-case）、`version`（semver）、`group`（反向域名，至少两段）、`description`（非空）
- 校验失败时抛出包含字段名和实际值的 `ValidationException`

### FileListResolver

通过 `git ls-files` 确定打包文件列表。

```java
public interface FileListResolver {
    List<Path> resolve(Path skillDir) throws SkillPackException;
}
```

- 在 `skillDir` 下执行 `git ls-files`，获取相对路径列表
- 追加 `.gitignore`（若存在且未被 git 跟踪）
- 硬编码排除 `.github/` 前缀和 `.gitlab-ci.yml`

### EcosystemGenerator（接口）

三个生态的生成器共享接口：

```java
public interface EcosystemGenerator {
    Path generate(SkillMetadata metadata, List<Path> fileList, Path workDir)
        throws SkillPackException;
}

public class MavenGenerator implements EcosystemGenerator { ... }
public class NpmGenerator implements EcosystemGenerator { ... }
public class PypiGenerator implements EcosystemGenerator { ... }
```

### CommandExecutor

封装外部命令执行，处理退出码和错误输出转发。

```java
public interface CommandExecutor {
    void execute(List<String> command, Path workDir) throws CommandFailedException;
}
```

- 检测工具可用性（`which mvn` / `where mvn`）
- 将子进程 stderr 转发到 skillPack 的 stderr
- 非零退出码时抛出 `CommandFailedException`

### VersionValidator

校验 Git tag 与 frontmatter version 的一致性。

```java
public interface VersionValidator {
    void validate(String frontmatterVersion, String expectedVersion)
        throws VersionMismatchException;
    
    Optional<String> detectCiTag(); // 读取 CI_COMMIT_TAG / GITHUB_REF_NAME / TAG_NAME
}
```

### GroupConverter

封装 `group` 字段到各生态命名空间的转换逻辑。

```java
public class GroupConverter {
    public String toMavenGroupId(String group) { ... }   // 直接返回
    public String toNpmScope(String group) { ... }        // 最后两段 + @ 前缀
    public String toPypiPrefix(String group) { ... }      // 最后两段，- 连接
}
```

---

## 数据模型

### SkillMetadata

从 SKILL.md frontmatter 解析得到的元数据：

```java
public record SkillMetadata(
    String name,        // kebab-case，如 "tan-report-creator"
    String version,     // semver，如 "1.9.0"
    String group,       // 反向域名，如 "com.codelife.myai"
    String description  // 非空字符串
) {}
```

### DerivedNames

从 SkillMetadata 派生的各生态包名：

```java
public record DerivedNames(
    // Maven
    String mavenGroupId,    // = group，如 "com.codelife.myai"
    String mavenArtifactId, // = name，如 "tan-report-creator"
    
    // npm
    String npmScope,        // 如 "@codelife-myai"
    String npmPackageName,  // 如 "@codelife-myai/tan-report-creator"
    
    // PyPI
    String pypiPackageName,    // 如 "codelife-myai-tan-report-creator"
    String pythonPackageName   // 如 "codelife_myai_tan_report_creator"（- 转 _）
) {}
```

### group 转换规则

| 输入 | Maven groupId | npm scope | PyPI 包名前缀 | Python 包目录名前缀 |
|------|--------------|-----------|--------------|-------------------|
| `com.codelife.myai` | `com.codelife.myai` | `@codelife-myai` | `codelife-myai` | `codelife_myai` |
| `com.example` | `com.example` | `@com-example` | `com-example` | `com_example` |

转换步骤（npm/PyPI）：
1. 按 `.` 分割 group
2. 取最后两段
3. 用 `-` 连接
4. npm：加 `@` 前缀
5. PyPI Python 包目录：将 `-` 替换为 `_`

### 生成文件结构

```
<workDir>/
├── maven/
│   ├── pom.xml
│   └── assembly.xml
├── npm/
│   └── package.json
│   └── <skill files copied>
└── pypi/
    ├── pyproject.toml
    └── codelife_myai_tan_report_creator/
        ├── __init__.py
        └── <skill files copied>
```

### 生成的 pom.xml 结构

```xml
<project>
  <groupId>{group}</groupId>
  <artifactId>{name}</artifactId>
  <version>{version}</version>
  <packaging>pom</packaging>
  <description>{description}</description>
  <build>
    <plugins>
      <plugin>
        <artifactId>maven-assembly-plugin</artifactId>
        <configuration>
          <descriptors><descriptor>assembly.xml</descriptor></descriptors>
          <appendAssemblyId>true</appendAssemblyId>
        </configuration>
        <executions>
          <execution>
            <phase>package</phase>
            <goals><goal>single</goal></goals>
          </execution>
        </executions>
      </plugin>
    </plugins>
  </build>
</project>
```

### 生成的 package.json 结构

```json
{
  "name": "@{scope}/{name}",
  "version": "{version}",
  "description": "{description}",
  "files": ["<file1>", "<file2>", ...]
}
```

### 生成的 pyproject.toml 结构

```toml
[build-system]
requires = ["setuptools>=61"]
build-backend = "setuptools.backends.legacy:build"

[project]
name = "{pypi-package-name}"
version = "{version}"
description = "{description}"

[tool.setuptools.packages.find]
where = ["."]

[tool.setuptools.package-data]
"*" = ["**/*"]

[project.entry-points."agent-skills"]
{name} = "{python_package_name}:SKILL_DIR"
```

### 生成的 `__init__.py` 结构

```python
"""Skill: {name}"""
__version__ = "{version}"

from pathlib import Path
SKILL_DIR = Path(__file__).parent
"""Skill 内容文件所在目录。"""
```

---

