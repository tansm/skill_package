# Skill 跨语言版本管理方案（v3.0）

## 一、解决什么 / 不解决什么

### 1.1 解决的痛点

**全公司 AI 团队的 Skill 版本管理问题。**

公司内部已有多个 AI 项目团队（Python、TypeScript、Java），都在使用 Skill（Markdown + frontmatter + 静态资源）驱动 AI Agent 的行为。当前 Skill 的分发方式是手动复制目录，导致：

1. **版本失控。** Skill 的源头在各产品组仓库，复制到消费方项目后脱离上游版本管理。上游发了 v2.8.0，消费方可能还在用 v2.3.0，没有机制感知更新。

2. **补丁无法精确投递。** 产品团队基于 v1.0 发布了长期支持版本，客户报告 Skill 存在严重逻辑错误。此时主线已在开发 v2.0（大幅改动），修复必须基于 v1.0 分支出 v1.0.1 补丁。手动复制无法支撑这种分支维护场景。

3. **跨语言消费摩擦。** Python 团队用 pip，TS 团队用 npm，Java 团队用 Maven。如果 Skill 只发布到其中一个生态的仓库，其他团队要么被迫安装不熟悉的工具链，要么写脚本从非原生仓库拉取——两种方式都有摩擦，摩擦是推广失败的头号杀手。

4. **职责不清。** Skill 的 bug 应由产品组修复，但代码在消费方仓库里，产品组改了自己的仓库后还要记得去各消费方同步，实际上经常遗漏。

### 1.2 不解决的问题

1. **运行时 Skill 加载机制。** 各项目运行时如何读取 Skill 文件、存入数据库、缓存到内存——这些逻辑不在本方案范围内，各项目保持现有实现不变。本方案只解决**开发/构建阶段**如何获取正确版本的 Skill 文件到本地目录。

2. **Skill 的内容规范。** Skill 的 Markdown 格式、模板结构等内容标准由各产品组自行约定，本方案不涉及。

3. **Skill 之间的依赖关系。** 当前 Skill 之间没有依赖关系（Skill A 不依赖 Skill B），本方案不设计依赖解析机制。如果未来出现 Skill 间依赖，需要另行设计。

4. **Skill 的运行时热更新。** 热更新（不重启服务即生效新版本 Skill）是各自产品或服务的职责，不在本方案范围内。


## 二、方案概述：同源多发布

### 2.1 核心思路

各业务项目（Gradle/TS/Python 等）在自己的仓库中维护 `skills/` 目录，目录下有一个或多个 Skill 子目录，每个子目录有自己的 `SKILL.md`。**SKILL.md 的 frontmatter 是唯一的元数据来源**——不引入额外的元数据文件（如 `skill.yaml`、`package.json` 等）。CI 构建脚本识别到项目中存在 Skill 目录时，调用 `skillPack` 工具，解析 SKILL.md 的 frontmatter，自动生成各语言生态的包描述文件，分别发布到 Maven 私服、npm registry、PyPI 私服。

各语言团队用自己熟悉的包管理器消费：Java 团队 `mvn`，TS 团队 `npm`，Python 团队 `pip`。

```
    my-ai-project/
    ├── src/
    ├── build.gradle.kts
    └── skills/
        ├── tan-report-creator/
        │   ├── SKILL.md        ← 唯一元数据来源（frontmatter）
        │   ├── templates/
        │   └── themes/
        └── slide-creator/
            ├── SKILL.md
            └── ...

                  │ CI 构建脚本识别 skills/ 目录，调用 skillPack
                  ▼
    ┌─────────────────────────────────┐
    │        skillPack publish        │
    │     --source skills/*           │
    │                                 │
    │  解析 SKILL.md frontmatter      │
    │  生成 pom.xml + assembly.xml    │
    │  生成 package.json              │
    │  生成 pyproject.toml + __init__.py│
    └───────┬─────────┬─────────┬─────┘
            │         │         │
            ▼         ▼         ▼
        Maven 私服  npm 私服  PyPI 私服
            │         │         │
            ▼         ▼         ▼
        Java 团队  TS 团队   Python 团队
        (pom.xml)  (npm i)   (pip install)
```

SKILL.md 的 frontmatter 本身就是 YAML 格式，表达能力完全够用。构建流水线需要的字段（`name`、`version`、`group`）放在 frontmatter 中也不突兀——它们本来就是 Skill 的身份信息。

### 2.3 设计原则

1. **元数据唯一来源。** SKILL.md frontmatter 是 Skill 的名称、版本号、分组等所有元数据的唯一定义位置。`pom.xml`、`package.json`、`pyproject.toml` 均为 CI 脚本从 frontmatter 派生的产物，不应手动编辑。

2. **Skill 作者零负担。** Skill 作者只需维护 SKILL.md 和内容文件（模板、主题等）。所有打包、发布逻辑由统一的 CI 脚本处理，Skill 作者不需要了解 Maven、npm、PyPI 的打包细节。

3. **消费端原生体验。** 每个语言团队用自己的包管理器安装 Skill，不需要安装其他语言的工具链。

4. **版本语义与代码项目一致。** Skill 使用 semver 版本号，支持分支维护（v1.0.x 补丁线 vs v2.0 开发线），支持版本范围约束（`^1.0.0` 能拿到 1.0.1 补丁但不会拿到 2.0.0）。


## 三、SKILL.md frontmatter 字段定义

### 3.1 构建相关字段

以下字段由 `skillPack` 构建工具读取，用于生成各生态的包描述文件：

| 字段 | 必需 | 说明 |
|------|------|------|
| `name` | 是 | Skill 唯一标识符，kebab-case。映射为各生态的包名（详见第四节） |
| `version` | 是 | semver 版本号（如 `1.9.0`）。构建脚本从此字段读取版本，写入所有包描述文件 |
| `group` | 是 | Skill 的组织归属标识，用于在大型团队中区分不同产品线或团队的 Skill。映射规则见下文 |
| `description` | 是 | Skill 的简短描述。同时服务于 Skill 运行时发现和包描述文件的 `description` 字段 |

### 3.2 `group` 字段的跨生态映射

`group` 解决的问题：大型团队中多个产品线都在开发 Skill，需要一个命名空间来避免名称冲突、标识归属。这个概念在各语言生态中都有对应物：

| 生态 | `group` 的映射 | 示例（`group: com.mycompany.myai`，`name: tan-report-creator`） |
|------|---------------|--------------------------------------------------------------|
| Maven | `groupId` | `com.mycompany.myai:tan-report-creator` |
| npm | scope（`@` 前缀） | `@mycompany-myai/tan-report-creator` |
| PyPI | 包名前缀 | `mycompany-myai-tan-report-creator` |

`group` 的值建议使用反向域名格式（如 `com.mycompany.myai`），与 Maven 的 `groupId` 约定一致。`skill-pack` 脚本负责将其转换为各生态的命名空间格式：

- Maven：直接作为 `groupId`
- npm：取最后两段，用 `-` 连接，加 `@` 前缀（`com.mycompany.myai` → `@mycompany-myai`）
- PyPI：取最后两段，用 `-` 连接作为包名前缀（`com.mycompany.myai` → `mycompany-myai-`）

映射规则在 `skillPack` 中统一实现，Skill 作者只需写一次 `group`。

### 3.3 运行时字段（不影响构建）

各产品组在SKILL.MD 中按需定义自己的其他字段，本方案不约束，也不影响打包。

### 3.4 frontmatter 示例

以 `tan-report-creator` 为例，改造后的 SKILL.md 开头：

```yaml
---
name: tan-report-creator
version: 1.9.0
group: com.mycompany.myai
description: 生成结构化 HTML 报告，支持文本、图表、KPI、时间线等混合内容
trigger: "写报告、生成报告、做报告、研究报告、数据报告"
not-for: "PPT/幻灯片（用 slide-creator）、数据分析（用 data-analysis）"
user-invocable: true
metadata:
  display_name: 报告生成
  icon:
    svg: '<svg ...>...</svg>'
---

# tan-report-creator

Generate beautiful, single-file HTML reports ...
```

相比常见 frontmatter，唯一的变化是新增了 `group`、`version` 字段。`name`、`description` 等字段已经存在，无需改动。

## 四、Skill 目录结构

业务项目中的 Skill 目录结构示例：

```
my-ai-project/
├── src/
├── build.gradle.kts
└── skills/
    ├── tan-report-creator/     ← 每个 Skill 一个子目录
    │   ├── SKILL.md            ← Skill 主文件（frontmatter = 唯一元数据来源）
    │   ├── references/         ← 参考文档（可选）
    │   ├── templates/          ← 模板文件（可选）
    │   ├── themes/             ← 主题文件（可选）
    │   └── examples/           ← 示例（可选）
    └── slide-creator/
        ├── SKILL.md
        └── templates/
```

`pom.xml`、`package.json`、`pyproject.toml` 等包描述文件**不在仓库中**。它们由 `skillPack` 在构建时动态生成到临时目录。

### 4.1 打包规则

`skillPack` 打包指定 Skill 目录中所有被 Git 跟踪的文件（即在该目录下执行 `git ls-files` 的输出），加上 `.gitignore` 自身。

`.gitignore` 已经排除了绝大多数不应分发的文件（`node_modules/`、`__pycache__/`、`.DS_Store` 等）。Skill 作者只需维护好 `.gitignore`，不需要额外的打包配置。

此外，`skillPack` 硬编码排除以下必须被 Git 跟踪但不应打进包的文件：

```
.github/
.gitlab-ci.yml
```

## 五、统一构建工具（skillPack）

`skillPack` 是一个用 **Java** 编写、通过 **GraalVM Native Image** 编译的独立可执行二进制工具（不依赖 JVM）。CI 构建脚本识别到项目中存在 Skill 目录时调用它，所有业务项目共用同一个二进制。

`skillPack` 解析 SKILL.md 的 frontmatter，生成各生态的包描述文件并执行发布。

**CLI 接口：**

```bash
# 发布单个 Skill
skillPack --source skills/report-creator publish

# 发布 skills/ 目录下所有 Skill（shell glob 展开）
skillPack --source skills/* publish

# 发布 skills/ 目录下所有 Skill（工具自动遍历子目录）
skillPack --source skills/ publish

# 仅发布到指定生态（单独重试）
skillPack --source skills/report-creator publish --target maven
skillPack --source skills/report-creator publish --target npm
skillPack --source skills/report-creator publish --target pypi

# 仅构建不发布
skillPack --source skills/report-creator build
```

### 5.1 Maven 发布

**包坐标映射规则：**

| frontmatter 字段 | Maven 坐标 |
|-----------------|-----------|
| `group: com.mycompany.myai` | `groupId: com.mycompany.myai` |
| `name: tan-report-creator` | `artifactId: tan-report-creator` |
| `version: 1.9.0` | `<version>1.9.0</version>` |

`skillPack` 生成 `pom.xml`（`packaging: pom` + `maven-assembly-plugin`）和 `assembly.xml`，将内容文件打为 zip，附加 `classifier=skill` 以便消费端精确过滤。

**发布命令：** `mvn package deploy`

发布后的 artifact 文件名为 `tan-report-creator-1.9.0-skill.zip`。

**Java 消费端（Maven）：**

```xml
<!-- 1. 声明依赖（type 和 classifier 缺一不可） -->
<dependency>
  <groupId>com.mycompany.myai</groupId>
  <artifactId>tan-report-creator</artifactId>
  <version>1.9.0</version>
  <type>zip</type>
  <classifier>skill</classifier>
</dependency>
```

```xml
<!-- 2. 定义解压目录（默认 target/skills，按需修改） -->
<properties>
  <skills.output.dir>${project.build.directory}/skills</skills.output.dir>
</properties>
```

```xml
<!-- 3. 构建时自动解压（仅解压 classifier=skill 的依赖） -->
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

`<includesClassifiers>skill</includesClassifiers>` 精确匹配 Skill 制品，不会误解压项目中其他 zip 类型的依赖。

解压后目录结构：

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

**Java 消费端（Gradle）：**

```kotlin
// build.gradle.kts

// 1. 声明自定义 configuration
val skills by configurations.creating

// 2. 声明依赖（classifier 通过 artifact 语法指定）
dependencies {
    skills("com.mycompany.myai:tan-report-creator:1.9.0:skill@zip")
    skills("com.mycompany.myai:slide-creator:2.8.0:skill@zip")
}

// 3. 定义解压目录（按需修改）
val skillsOutputDir = layout.buildDirectory.dir("skills").get().asFile.path

// 4. 解压 task
tasks.register<Copy>("unpackSkills") {
    skills.resolvedConfiguration.resolvedArtifacts.forEach { artifact ->
        from(zipTree(artifact.file))
        into(skillsOutputDir)
    }
}

// 5. 编译前自动执行
tasks.named("processResources") {
    dependsOn("unpackSkills")
}
```

### 5.2 npm 发布

**包名映射规则：**

| frontmatter 字段 | npm 字段 |
|-----------------|---------|
| `group: com.mycompany.myai` | scope: `@mycompany-myai` |
| `name: tan-report-creator` | `@mycompany-myai/tan-report-creator` |
| `version: 1.9.0` | `"version": "1.9.0"` |
| `description` | `"description"` |

`skillPack` 生成 `package.json`，`files` 字段根据打包规则（第 4.1 节）自动生成。

**发布命令：** `npm publish`

**TS 消费端：**

```json
{
  "dependencies": {
    "@mycompany-myai/tan-report-creator": "^1.9.0"
  }
}
```

`npm install` 后文件在 `node_modules/@mycompany-myai/tan-report-creator/` 下。读取示例：

```typescript
import { readFileSync } from "fs";
import { resolve } from "path";

// 直接从 node_modules 读取
const skillDir = resolve(
  require.resolve("@mycompany-myai/tan-report-creator/SKILL.md"),
  ".."
);
const skillContent = readFileSync(resolve(skillDir, "SKILL.md"), "utf-8");
```

npm 没有类似 Maven 的 unpack 机制，文件固定在 `node_modules/` 中。如果项目需要将 Skill 文件复制到自定义目录，可以在 `package.json` 中添加 postinstall 脚本：

```json
{
  "scripts": {
    "postinstall": "cp -r node_modules/@mycompany-myai/*/  ./resources/skills/"
  }
}
```

### 5.3 PyPI 发布

PyPI 对纯内容包的支持不如 npm 和 Maven 自然，需要额外处理。

**包名映射规则：**

| frontmatter 字段 | PyPI 字段 |
|-----------------|----------|
| `group: com.mycompany.myai` | 前缀: `mycompany-myai-` |
| `name: tan-report-creator` | `mycompany-myai-tan-report-creator` |
| `version: 1.9.0` | `version = "1.9.0"` |

**`skillPack` 的 PyPI 构建流程：**

1. 创建临时构建目录
2. 创建 Python 包目录（`mycompany_myai_tan_report_creator/`，name 中的 `-` 转 `_`）
3. 将内容文件复制到包目录中
4. 生成 `__init__.py`（自动，Skill 作者不感知）
5. 生成 `pyproject.toml`（自动，含 `package-data` 声明和 `entry-points` 注册）
6. 执行 `python -m build` + `twine upload`

**自动生成的 `__init__.py`：**

```python
"""Skill: tan-report-creator"""
__version__ = "1.9.0"

from pathlib import Path
SKILL_DIR = Path(__file__).parent
"""Skill 内容文件所在目录。"""
```

**自动生成的 `pyproject.toml`（entry-points 部分）：**

`skillPack` 始终为每个 Skill 包注册 `agent-skills` entry point group，无论消费端是否使用自动发现功能：

```toml
[project.entry-points."agent-skills"]
tan-report-creator = "mycompany_myai_tan_report_creator:SKILL_DIR"
```

**Python 消费端（基本用法）：**

```
# requirements.txt
mycompany-myai-tan-report-creator==1.9.0
```

直接从 `site-packages` 读取：

```python
from mycompany_myai_tan_report_creator import SKILL_DIR

skill_content = (SKILL_DIR / "SKILL.md").read_text(encoding="utf-8")
templates_dir = SKILL_DIR / "templates"
```

如果项目需要将 Skill 文件复制到自定义目录（如 `resources/skills/`），可以在构建脚本中加一步：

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

**Python 消费端（进阶：自动发现所有已安装的 Skill）：**

基本用法中，每新增一个 Skill 依赖都需要手动修改 extract 脚本的 import 列表。当项目依赖的 Skill 数量较多或频繁变化时，可以利用 `agent-skills` entry point group 自动发现所有已安装的 Skill，无需逐个 import：

```python
# scripts/extract_skills.py（自动发现版本）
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

`entry_points(group="agent-skills")` 会扫描当前 Python 环境中所有注册了 `agent-skills` entry point 的包，返回每个 Skill 的名称和 `SKILL_DIR` 路径。新增 Skill 只需 `pip install`，extract 脚本不需要任何修改。

同样的机制也可以用于运行时自动加载：

```python
from importlib.metadata import entry_points

def load_all_skills() -> dict[str, Path]:
    """自动发现并返回所有已安装的 Skill 目录。"""
    return {ep.name: ep.load() for ep in entry_points(group="agent-skills")}
```

`pip install` 不支持自定义安装目录，文件固定在 `site-packages` 中。上述 extract 脚本是将文件复制到项目期望目录的推荐方式。


## 六、版本管理策略

### 6.1 版本号规范

Skill 使用 semver（`MAJOR.MINOR.PATCH`）：

| 变更类型 | 版本号变化 | 示例 |
|----------|-----------|------|
| 修复 Skill 中的逻辑错误、typo | PATCH +1 | 1.0.0 → 1.0.1 |
| 新增模板、新增触发词、扩展能力 | MINOR +1 | 1.0.1 → 1.1.0 |
| Skill 结构大改、frontmatter 字段不兼容变更 | MAJOR +1 | 1.1.0 → 2.0.0 |

### 6.2 分支维护（补丁场景）

典型场景：v1.0 已发布给客户（长期支持），主线在开发 v2.0。客户报告 v1.0 有严重逻辑错误。

```
main ──●──●──●──●──●──●──●──  (v2.0 开发中)
        \
         ●── release/1.0 ──●── v1.0.1 (补丁)
```

操作流程：

1. 从 v1.0.0 tag 创建 `release/1.0` 分支
2. 在 `release/1.0` 上修复 bug，修改 SKILL.md frontmatter 中 `version: 1.0.1`
3. 打 tag `v1.0.1`，CI 触发，发布 1.0.1 到三个仓库
4. 消费方声明 `^1.0.0` 的项目，下次构建自动拿到 1.0.1

### 6.3 三端版本一致性保障

SKILL.md frontmatter 中的 `version` 是唯一来源，`skillPack` 工具将其写入 `pom.xml`、`package.json`、`pyproject.toml`。

CI 构建脚本在调用 `skillPack` 时，可通过 `--expected-version` 参数或 CI 环境变量（`CI_COMMIT_TAG` / `GITHUB_REF_NAME` / `TAG_NAME`）传入期望版本号，`skillPack` 校验与 frontmatter 中的 `version` 是否一致，不一致则拒绝发布。

**部分发布失败的处理：**

三端发布可能因网络或仓库故障导致部分成功。应对策略：

1. CI 构建脚本中三个发布步骤独立执行，任一失败则整个构建标记为失败
2. 失败后可单独重试失败的发布步骤（`skillPack publish --target maven` / `--target npm` / `--target pypi`）
3. 各仓库的版本查询 API 可用于校验三端是否一致（可作为定时巡检任务）

### 6.4 消费端版本锁定

| 生态 | 锁定机制 | 范围约束示例 |
|------|---------|------------|
| Maven | `pom.xml` 中精确版本或 version range | `[1.0,2.0)` |
| npm | `package-lock.json` | `^1.0.0` |
| PyPI | `pip freeze` / `requirements.txt` | `>=1.0.0,<2.0.0` |

三个生态各自的版本锁定机制已经成熟，不需要额外设计。


## 七、CI 构建脚本集成

### 7.1 触发方式

公司使用 Jenkins 集中式构建脚本（`zyy_build_patch.sh` 等）。Skill 发布通过在构建脚本中新增识别逻辑触发，无需各业务项目单独配置 CI 流水线。

### 7.2 构建脚本集成示例

```bash
# 在 zyy_build_patch.sh 中新增 Skill 识别逻辑
if [ -d "skills" ]; then
    echo "检测到 skills/ 目录，开始发布 Skill..."
    /mycompany/ssp/build/tools/skillPack --source skills/ publish
fi
```

`skillPack` 二进制由运维放置在 CI 服务器固定路径，所有业务项目共用。

### 7.3 构建步骤

```
┌──────────────────┐     ┌──────────────┐     ┌───────────────────┐
│  1. 校验          │────→│  2. 构建      │────→│  3. 发布           │
│                  │     │              │     │                   │
│ - 解析 SKILL.md   │     │ - skillPack  │     │ - mvn deploy      │
│   frontmatter    │     │   generate   │     │ - npm publish     │
│ - name/version/  │     │   (生成三套   │     │ - twine upload    │
│   group/desc     │     │    包描述文件) │     │                   │
│   必填校验        │     │ - mvn package│     │ 任一失败 → 构建失败  │
│ - version 与     │     │ - npm pack   │     │ 支持单独重试        │
│   期望版本一致    │     │ - python     │     │                   │
│                  │     │   -m build   │     │                   │
└──────────────────┘     └──────────────┘     └───────────────────┘
```

### 7.4 CI 环境要求

CI 服务器需要安装：

| 工具 | 用途 | 说明 |
|------|------|------|
| Python 3.9+ | PyPI 打包和发布 | `build`、`twine` |
| Node.js 18+ | npm 打包和发布 | `npm` CLI |
| JDK 11+ / Maven 3.8+ | Maven 打包和发布 | `mvn` CLI |
| `skillPack` | 统一构建工具 | GraalVM Native Image 单二进制，约 15-20MB |

`skillPack` 本身不依赖 JVM，但调用 `mvn`、`npm`、`python -m build` 等外部命令仍需对应工具链。如果 CI 环境不方便同时安装三套工具链，可以使用包含所有工具的 Docker 镜像。

## 八、新增语言生态的扩展

如果未来有 .NET 或 Rust 团队也需要消费 Skill，扩展方式：

1. 在 `skillPack` 中新增一个生成器，定义 `group` → NuGet 命名空间的映射规则
2. CI 构建脚本中新增一个发布步骤
3. 业务项目中的 Skill 目录本身不需要任何改动——SKILL.md frontmatter 不变

每新增一个语言生态，成本是：`skill-pack` 中增加生成逻辑 + CI 流水线增加一个发布步骤。Skill 作者完全无感。


## 九、迁移指南

### 9.1 Skill 改造

现有 Skill 需要在 SKILL.md frontmatter 中确保以下字段存在：

| 字段 | 改造动作 |
|------|---------|
| `name` | 通常已有，确认格式为 kebab-case |
| `version` | 如缺失则补充，初始版本建议 `1.0.0` |
| `group` | 新增，按团队/产品线约定填写（如 `com.mycompany.myai`） |
| `description` | 通常已有，确认存在即可 |

改造后，确认 Skill 目录在业务项目的 `skills/` 下，通知运维在 CI 构建脚本中启用 `skillPack` 调用，首次发布到三个仓库。

### 9.2 消费方项目改造

各消费方项目按自身语言生态添加 Skill 依赖：

| 项目语言 | 改造动作 |
|---------|---------|
| Java | `pom.xml` 或 `build.gradle.kts` 中添加 Skill 依赖（`type=zip, classifier=skill`），配置构建时解压到指定目录 |
| TypeScript | `package.json` 中添加 Skill 的 npm 依赖，从 `node_modules` 中读取 |
| Python | `requirements.txt` 中添加 Skill 的 pip 依赖，通过 `SKILL_DIR` 常量读取或在构建脚本中复制到项目期望的目录 |

添加依赖后，删除项目中手动复制的 Skill 目录。运行时 Skill 加载逻辑不需要改动。

### 9.3 建议的迁移顺序

从最简单的 Skill（仅一个 SKILL.md，无附属资源）开始，验证完整的发布→消费流程后，再迁移包含 templates/、themes/ 等附属资源的复杂 Skill。

## 十、方案局限性

1. **CI 环境需要三套工具链。** 发布流水线的 runner 需要同时安装 JDK/Maven、Node.js/npm、Python/pip。可通过 Docker 镜像解决，但镜像体积较大。

2. **PyPI 端的包结构不够自然。** 纯内容包被包装成 Python 模块，有 `__init__.py` 和包目录。这是 PyPI 生态的结构性限制，没有更好的绕过方式。对 Skill 作者透明（由 `skill-pack` 自动处理），但 Python 消费端需要通过 `SKILL_DIR` 常量定位文件，而非直接 `import`。

3. **三端发布的部分失败需要处理。** 虽然不是本方案特有的问题，但确实增加了运维关注点。

4. **`skillPack` 工具本身需要维护。** 作为所有 Skill 发布的基础设施，它的稳定性直接影响所有 Skill 的发布流程。建议由平台团队统一维护，有完善的测试覆盖。

---

*文档版本：v3.0 | 日期：2026-04*
| 版本信息 | 描述 |
|---------|---------|
| v2.3 → v3.0 | 工具语言改为 Java + GraalVM Native Image；命令名改为 `skillPack`；`--skill-dir` 改为 `--source`，支持批量发布；主要场景改为现有业务项目内嵌 `skills/` 目录；CI 集成改为 Jenkins 构建脚本识别触发；版本校验新增 `TAG_NAME`（Jenkins）和 `--expected-version` 参数 |
| v2.2 → v2.3 | Maven 发布附加 `classifier=skill`，消费端按 classifier 精确过滤；Gradle 示例同步更新；Python 新增 `agent-skills` entry point 自动发现机制 |
| v2.1 → v2.2 | 消费端示例扩展——Maven 支持自定义解压目录、新增 Gradle 示例、npm 和 Python 补充复制到自定义目录的方案 |
| v2.0 → v2.1 | 移除 `files` 字段和 `.skillignore`，打包规则简化为"Git 跟踪的文件 + 硬编码排除 CI 文件" |
| v1.0 → v2.0 | 移除 `skill.yaml`，改用 SKILL.md frontmatter 作为唯一元数据来源；新增 `group` 字段 |
