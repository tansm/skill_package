# 需求文档：skillPack

## 简介

`skillPack` 是一个 Java CLI 工具，通过 GraalVM Native Image 编译为独立可执行二进制（不依赖 JVM），用于将 Skill（Markdown + frontmatter + 静态资源）打包并同步发布到 Maven 私服、npm registry、PyPI 私服三个语言生态。

该工具作为公司内部基础设施，由 CI 服务器上的构建脚本调用，CI 脚本识别到项目中存在 Skill 目录时自动触发。其核心职责是：解析 SKILL.md frontmatter 作为唯一元数据来源，自动生成各生态的包描述文件，执行打包与发布，消除 Skill 跨语言分发的手动操作。

主要使用场景：现有业务项目（Gradle/TS/Python 等）内部有 `skills/` 目录，目录下有一个或多个 Skill 子目录，每个子目录有自己的 `SKILL.md`。

## 词汇表

- **Skill**：由 Markdown 文件（SKILL.md）、frontmatter 元数据和静态资源（templates/、themes/ 等目录）组成的 AI Agent 行为驱动单元。
- **SKILL.md**：Skill 的主文件，其 YAML frontmatter 是 Skill 所有构建元数据的唯一来源。
- **frontmatter**：SKILL.md 文件开头由 `---` 包裹的 YAML 块，包含 `name`、`version`、`group`、`description` 等字段。
- **skillPack**：本工具的名称，即被描述的 CLI 程序。Java 编写，通过 GraalVM Native Image 编译为独立可执行二进制。
- **group**：frontmatter 中的组织归属标识，反向域名格式（如 `com.codelife.myai`），用于在各生态中生成命名空间。
- **Artifact**：各生态发布后的制品，Maven 为 zip（classifier=skill），npm 为 tarball，PyPI 为 wheel/sdist。
- **打包文件列表**：由 `git ls-files` 输出确定的、需要被打入包中的文件集合。
- **CI 流水线**：触发 skillPack 执行的自动化构建环境，公司使用 Jenkins，构建脚本识别 Skill 目录后调用 skillPack。
- **消费端**：依赖已发布 Skill 包的 Java/TypeScript/Python 项目。

## 需求

### 需求 1：解析 SKILL.md frontmatter

**用户故事：** 作为 CI 流水线，我希望 skillPack 能解析 SKILL.md 的 frontmatter，以便获取构建所需的所有元数据。

#### 验收标准

1. WHEN skillPack 在某目录下执行，THE skillPack SHALL 在当前目录查找 `SKILL.md` 文件并解析其 YAML frontmatter。
2. WHEN frontmatter 中缺少 `name`、`version`、`group`、`description` 任意一个必填字段，THE skillPack SHALL 以非零退出码退出，并输出明确指出缺失字段名称的错误信息。
3. WHEN `name` 字段的值不符合 kebab-case 格式（仅含小写字母、数字、连字符），THE skillPack SHALL 以非零退出码退出，并输出包含字段名和实际值的错误信息。
4. WHEN `version` 字段的值不符合 semver 格式（`MAJOR.MINOR.PATCH`），THE skillPack SHALL 以非零退出码退出，并输出包含字段名和实际值的错误信息。
5. WHEN `group` 字段的值不符合反向域名格式（至少两段，仅含小写字母、数字、点号），THE skillPack SHALL 以非零退出码退出，并输出包含字段名和实际值的错误信息。
6. WHEN SKILL.md 文件不存在，THE skillPack SHALL 以非零退出码退出，并输出文件未找到的错误信息。
7. WHEN frontmatter 解析成功且所有必填字段校验通过，THE skillPack SHALL 将解析结果提供给后续的生成和发布步骤使用。

---

### 需求 2：确定打包文件列表

**用户故事：** 作为 CI 流水线，我希望 skillPack 能自动确定需要打包的文件，以便只将应分发的内容打入包中。

#### 验收标准

1. THE skillPack SHALL 通过在 `--source` 指定的 Skill 目录下执行 `git ls-files` 获取该目录内所有被 Git 跟踪的文件路径（相对路径），作为打包文件列表的基础。
2. THE skillPack SHALL 将 `.gitignore` 文件本身加入打包文件列表（即使 `git ls-files` 未输出该文件）。
3. THE skillPack SHALL 从打包文件列表中硬编码排除 `.github/` 目录下的所有文件及 `.gitlab-ci.yml` 文件。
4. WHEN `git ls-files` 命令执行失败（如当前目录不是 Git 仓库），THE skillPack SHALL 以非零退出码退出，并输出说明原因的错误信息。
5. THE skillPack SHALL 对同一文件列表的多次计算返回相同结果（幂等性）。

---

### 需求 3：生成 Maven 包描述文件

**用户故事：** 作为 CI 流水线，我希望 skillPack 能生成 Maven 所需的 pom.xml 和 assembly.xml，以便将 Skill 打包为 Maven 制品发布到私服。

#### 验收标准

1. WHEN skillPack 执行 Maven 生成步骤，THE skillPack SHALL 在构建目录中生成 `pom.xml` 文件，其中 `groupId` 等于 frontmatter 的 `group` 字段，`artifactId` 等于 `name` 字段，`version` 等于 `version` 字段，`packaging` 为 `pom`。
2. THE skillPack SHALL 在生成的 `pom.xml` 中配置 `maven-assembly-plugin`，使用 `assembly.xml` 将打包文件列表中的所有文件打为 zip，并附加 `classifier=skill`。
3. THE skillPack SHALL 生成对应的 `assembly.xml`，其 `fileSet` 包含打包文件列表中的所有文件路径。
4. THE skillPack SHALL 在生成的 `pom.xml` 中将 `description` 字段写入 `<description>` 元素。
5. WHEN 生成的 `pom.xml` 被 `mvn package` 执行，THE 生成的制品文件名 SHALL 符合 `{artifactId}-{version}-skill.zip` 格式。

---

### 需求 4：生成 npm 包描述文件

**用户故事：** 作为 CI 流水线，我希望 skillPack 能生成 package.json，以便将 Skill 发布到 npm registry。

#### 验收标准

1. WHEN skillPack 执行 npm 生成步骤，THE skillPack SHALL 生成 `package.json`，其中 `name` 字段值为 `@{scope}/{skill-name}`，`scope` 由 `group` 字段最后两段用 `-` 连接并加 `@` 前缀生成。
2. THE skillPack SHALL 在生成的 `package.json` 中将 `version` 字段设置为 frontmatter 的 `version` 值，`description` 字段设置为 frontmatter 的 `description` 值。
3. THE skillPack SHALL 在生成的 `package.json` 中将 `files` 字段设置为打包文件列表中的所有文件路径。
4. WHEN `group` 为 `com.codelife.myai`，`name` 为 `tan-report-creator`，THE skillPack SHALL 生成的 `package.json` 中 `name` 字段值为 `@codelife-myai/tan-report-creator`。

---

### 需求 5：生成 PyPI 包构建目录

**用户故事：** 作为 CI 流水线，我希望 skillPack 能生成完整的 PyPI 构建目录，以便将 Skill 发布到 PyPI 私服。

#### 验收标准

1. WHEN skillPack 执行 PyPI 生成步骤，THE skillPack SHALL 创建临时构建目录，并在其中创建 Python 包目录，包目录名为 `{group_prefix}_{skill_name_underscored}`，其中 `group_prefix` 由 `group` 最后两段用 `-` 连接后将 `-` 转为 `_`，`skill_name_underscored` 为 `name` 字段中 `-` 转为 `_` 的结果。
2. THE skillPack SHALL 将打包文件列表中的所有文件复制到 Python 包目录中，保持原有相对路径结构。
3. THE skillPack SHALL 在 Python 包目录中生成 `__init__.py`，内容包含 `__version__` 变量（值为 frontmatter 的 `version`）和 `SKILL_DIR` 变量（值为 `Path(__file__).parent`）。
4. THE skillPack SHALL 在构建目录根目录生成 `pyproject.toml`，其中 PyPI 包名为 `{group_prefix}-{skill_name}`（`group_prefix` 由 `group` 最后两段用 `-` 连接，`skill_name` 为 `name` 字段原值），`version` 等于 frontmatter 的 `version`，`description` 等于 frontmatter 的 `description`。
5. THE skillPack SHALL 在生成的 `pyproject.toml` 中注册 `[project.entry-points."agent-skills"]`，键为 frontmatter 的 `name` 值，值为 `{python_package_name}:SKILL_DIR`。
6. WHEN `group` 为 `com.codelife.myai`，`name` 为 `tan-report-creator`，THE skillPack SHALL 生成的 PyPI 包名为 `codelife-myai-tan-report-creator`，Python 包目录名为 `codelife_myai_tan_report_creator`。
7. THE skillPack SHALL 在 `pyproject.toml` 中声明 `package-data`，确保包目录内的所有非 `.py` 文件（Markdown、模板、主题等）被包含在发布的 wheel 中。

---

### 需求 6：执行打包命令

**用户故事：** 作为 CI 流水线，我希望 skillPack 能调用各生态的打包命令，以便生成可发布的制品文件。

#### 验收标准

1. WHEN skillPack 执行打包步骤，THE skillPack SHALL 在生成的 Maven 构建目录中执行 `mvn package`，生成 `{artifactId}-{version}-skill.zip`。
2. WHEN skillPack 执行打包步骤，THE skillPack SHALL 在生成的 npm 构建目录中执行 `npm pack`，生成对应的 tarball 文件。
3. WHEN skillPack 执行打包步骤，THE skillPack SHALL 在生成的 PyPI 构建目录中执行 `python -m build`，生成 wheel 和 sdist 文件。
4. WHEN 任意打包命令以非零退出码退出，THE skillPack SHALL 以非零退出码退出，并将该命令的标准错误输出转发到 skillPack 的标准错误输出。
5. WHEN 打包命令所需的外部工具（`mvn`、`npm`、`python`）在当前环境中不可用，THE skillPack SHALL 以非零退出码退出，并输出说明缺少哪个工具的错误信息。

---

### 需求 7：执行发布命令

**用户故事：** 作为 CI 流水线，我希望 skillPack 能将打包好的制品发布到各生态的私服，以便消费端可以通过包管理器安装 Skill。

#### 验收标准

1. WHEN skillPack 执行发布步骤，THE skillPack SHALL 执行 `mvn deploy` 将 Maven 制品发布到配置的 Maven 私服。
2. WHEN skillPack 执行发布步骤，THE skillPack SHALL 执行 `npm publish` 将 npm 包发布到配置的 npm registry。
3. WHEN skillPack 执行发布步骤，THE skillPack SHALL 执行 `twine upload` 将 PyPI 包发布到配置的 PyPI 私服。
4. WHEN 任意发布命令以非零退出码退出，THE skillPack SHALL 以非零退出码退出，并将该命令的标准错误输出转发到 skillPack 的标准错误输出，其余目标的发布步骤不受影响（各目标独立执行）。
5. WHEN skillPack 以 `--target maven` 参数执行，THE skillPack SHALL 仅执行 Maven 的打包和发布步骤，跳过 npm 和 PyPI。
6. WHEN skillPack 以 `--target npm` 参数执行，THE skillPack SHALL 仅执行 npm 的打包和发布步骤，跳过 Maven 和 PyPI。
7. WHEN skillPack 以 `--target pypi` 参数执行，THE skillPack SHALL 仅执行 PyPI 的打包和发布步骤，跳过 Maven 和 npm。

---

### 需求 8：校验 Git tag 与版本一致性

**用户故事：** 作为 CI 流水线，我希望 skillPack 能校验 Git tag 与 frontmatter 中的版本号是否一致，以防止版本号不匹配的制品被发布。

#### 验收标准

1. WHEN skillPack 在 CI 环境中执行且环境变量 `CI_COMMIT_TAG`（GitLab CI）、`GITHUB_REF_NAME`（GitHub Actions）或 `TAG_NAME`（Jenkins）之一存在，THE skillPack SHALL 将该环境变量的值（去除前缀 `v`）与 frontmatter 的 `version` 字段进行比较。
2. WHEN Git tag 版本（去除 `v` 前缀后）与 frontmatter 的 `version` 字段值不相等，THE skillPack SHALL 以非零退出码退出，并输出同时包含 tag 值和 frontmatter version 值的错误信息。
3. WHEN 上述环境变量均不存在，THE skillPack SHALL 跳过 tag 一致性校验，继续执行后续步骤。
4. WHEN skillPack 以 `--expected-version <version>` 参数执行，THE skillPack SHALL 将该参数值与 frontmatter 的 `version` 字段进行比较，不一致则以非零退出码退出。
5. WHEN 环境变量和 `--expected-version` 参数同时存在，THE skillPack SHALL 以 `--expected-version` 参数值为准，忽略环境变量。

---

### 需求 9：CLI 接口设计

**用户故事：** 作为 CI 流水线工程师，我希望 skillPack 提供清晰的命令行接口，以便在 CI 脚本中灵活调用。

#### 验收标准

1. THE skillPack SHALL 提供 `build` 子命令，执行“解析 → 确定文件列表 → 生成包描述文件 → 执行打包命令”的完整构建流程，不执行发布。
2. THE skillPack SHALL 提供 `publish` 子命令，执行“解析 → 确定文件列表 → 生成包描述文件 → 执行打包命令 → 执行发布命令”的完整流程。
3. THE skillPack SHALL 支持 `--source <path>` 选项，指定 SKILL.md 所在目录；默认值为当前工作目录（`.`）。
4. WHEN `--source` 的值是一个包含多个子目录的父目录（如 `skills/`），THE skillPack SHALL 遍历该目录的直接子目录，对每个包含 `SKILL.md` 的子目录依次执行指定的子命令。
5. THE skillPack SHALL 支持 `--source` 选项多次传入（如 `--source skills/report-creator --source skills/data-analysis`），对每个路径依次执行。
6. WHEN shell 将 glob（如 `skills/*`）展开为多个路径后传入，THE skillPack SHALL 对每个路径依次执行，效果等同于多次传入 `--source`。
7. THE skillPack SHALL 支持 `publish` 子命令的 `--target {maven|npm|pypi}` 选项，将发布范围限定为指定的单一目标生态。
8. WHEN 传入未知的子命令或选项，THE skillPack SHALL 以非零退出码退出，并输出使用说明。
9. WHEN 以 `--help` 或 `-h` 选项执行，THE skillPack SHALL 输出包含所有子命令和选项说明的帮助文本，并以零退出码退出。
10. THE skillPack SHALL 在执行各步骤时向标准输出打印进度信息，包含当前步骤名称、目标生态名称和当前处理的 Skill 名称。

---

### 需求 10：group 字段跨生态命名空间转换

**用户故事：** 作为工具的实现者，我希望 group 字段到各生态命名空间的转换规则被明确定义，以便各生成步骤能正确派生包名。

#### 验收标准

1. THE skillPack SHALL 将 `group` 字段直接用作 Maven 的 `groupId`，不做任何转换。
2. THE skillPack SHALL 通过取 `group` 字段最后两段、用 `-` 连接、加 `@` 前缀的方式生成 npm scope（例：`com.codelife.myai` -> `@codelife-myai`）。
3. THE skillPack SHALL 通过取 `group` 字段最后两段、用 `-` 连接的方式生成 PyPI 包名前缀（例：`com.codelife.myai` -> `codelife-myai`），再与 `name` 字段用 `-` 连接形成完整 PyPI 包名。
4. WHEN `group` 字段仅有一段（不含点号），THE skillPack SHALL 以非零退出码退出，并输出说明 `group` 至少需要两段的错误信息。
5. FOR ALL 合法的 `group` 值，THE skillPack 对同一 `group` 值的 Maven/npm/PyPI 转换结果 SHALL 保持幂等（多次调用返回相同结果）。
