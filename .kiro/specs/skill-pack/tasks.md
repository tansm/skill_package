# 实现计划：skillPack

## 概述

按照设计文档，依次实现项目骨架、数据模型、核心解析组件、三个生态的描述文件生成器、命令执行器、版本校验器，最后完成 CLI 编排与 GraalVM Native Image 构建配置。

## 任务

- [x] 1. 初始化项目结构与构建配置
  - 在工作区根目录创建 `skill-pack/` 目录
  - 创建 `build.gradle`，配置 Java 21、picocli、SnakeYAML 依赖，以及 GraalVM Native Image 插件
  - 创建 `settings.gradle`，设置项目名称为 `skill-pack`
  - 创建标准 Java 源码目录结构 `src/main/java/com/mycompany/skillpack/` 和 `src/test/java/com/mycompany/skillpack/`
  - _需求：9_

- [x] 2. 实现数据模型与异常体系
  - [x] 2.1 实现 `SkillMetadata` record 和 `DerivedNames` record
    - 按设计文档定义两个 record 类，字段与设计一致
    - _需求：1.7、10_
  - [x] 2.2 实现 `GroupConverter` 类
    - 实现 `toMavenGroupId`、`toNpmScope`、`toPypiPrefix` 三个方法
    - `toNpmScope`：取 group 最后两段，用 `-` 连接，加 `@` 前缀
    - `toPypiPrefix`：取 group 最后两段，用 `-` 连接
    - WHEN group 仅有一段时抛出 `ValidationException`
    - _需求：10.1、10.2、10.3、10.4、10.5_
  - [x] 2.3 定义异常类层次
    - 创建 `SkillPackException`（基类）、`ValidationException`、`CommandFailedException`、`VersionMismatchException`
    - _需求：1.2、1.3、1.4、1.5、6.4、7.4、8.2_
  - [x] 2.4 为 `GroupConverter` 编写单元测试
    - 覆盖 `com.mycompany.myai` → Maven/npm/PyPI 的转换结果
    - 覆盖 `com.example` 两段 group 的边界情况
    - 覆盖单段 group 抛出异常的情况
    - _需求：10.1、10.2、10.3、10.4_

- [x] 3. 实现 `FrontmatterParser`
  - [x] 3.1 实现 `FrontmatterParser` 接口及其默认实现
    - 读取 `skillDir/SKILL.md`，提取 `---` 包裹的 YAML 块，使用 SnakeYAML 解析
    - 校验 `name`（kebab-case 正则）、`version`（semver 正则）、`group`（反向域名，至少两段）、`description`（非空）
    - 文件不存在或字段缺失/格式错误时抛出包含字段名和实际值的 `ValidationException`
    - _需求：1.1、1.2、1.3、1.4、1.5、1.6、1.7_
  - [x] 3.2 为 `FrontmatterParser` 编写单元测试
    - 测试正常解析、各字段缺失、各字段格式错误、文件不存在等场景
    - _需求：1.1 ~ 1.6_

- [x] 4. 实现 `FileListResolver`
  - [x] 4.1 实现 `FileListResolver` 接口及其默认实现
    - 在 `skillDir` 下执行 `git ls-files`，获取相对路径列表
    - 若 `.gitignore` 存在但未在列表中，则追加
    - 硬编码过滤掉 `.github/` 前缀的路径和 `.gitlab-ci.yml`
    - `git ls-files` 失败时抛出 `SkillPackException`
    - _需求：2.1、2.2、2.3、2.4、2.5_
  - [x] 4.2 为 `FileListResolver` 编写单元测试
    - 使用临时 Git 仓库测试正常流程、`.gitignore` 追加、排除规则、幂等性
    - _需求：2.2、2.3、2.5_

- [x] 5. 实现 `MavenGenerator`
  - [x] 5.1 实现 `MavenGenerator`，生成 `pom.xml` 和 `assembly.xml`
    - 在 `workDir/maven/` 下生成 `pom.xml`：groupId/artifactId/version/packaging=pom/description，配置 `maven-assembly-plugin` 引用 `assembly.xml`，classifier=skill
    - 生成 `assembly.xml`：`fileSet` 包含 `fileList` 中所有文件路径，format=zip
    - _需求：3.1、3.2、3.3、3.4、3.5_
  - [x] 5.2 为 `MavenGenerator` 编写单元测试
    - 验证生成的 `pom.xml` 中各字段值正确，`assembly.xml` 中 fileSet 路径完整
    - _需求：3.1、3.2、3.3、3.4_

- [x] 6. 实现 `NpmGenerator`
  - [x] 6.1 实现 `NpmGenerator`，生成 `package.json`
    - 在 `workDir/npm/` 下生成 `package.json`：name=`@{scope}/{name}`，version，description，files 数组
    - scope 通过 `GroupConverter.toNpmScope` 派生
    - _需求：4.1、4.2、4.3、4.4_
  - [x] 6.2 为 `NpmGenerator` 编写单元测试
    - 验证 `name` 字段格式、`files` 数组内容与 fileList 一致
    - _需求：4.1、4.2、4.3、4.4_

- [x] 7. 实现 `PypiGenerator`
  - [x] 7.1 实现 `PypiGenerator`，生成 PyPI 构建目录
    - 在 `workDir/pypi/` 下创建 Python 包目录（`{group_prefix}_{skill_name_underscored}`）
    - 将 fileList 中的文件复制到包目录，保持相对路径结构
    - 生成 `__init__.py`（含 `__version__` 和 `SKILL_DIR`）
    - 生成 `pyproject.toml`（含 build-system、project、package-data、entry-points）
    - _需求：5.1、5.2、5.3、5.4、5.5、5.6、5.7_
  - [x] 7.2 为 `PypiGenerator` 编写单元测试
    - 验证包目录名、`__init__.py` 内容、`pyproject.toml` 各字段、entry-point 注册
    - _需求：5.1、5.3、5.4、5.5、5.6_

- [x] 8. 检查点 —— 确保所有测试通过
  - 运行 `./gradlew test`，确保所有单元测试通过，如有问题请向用户说明。

- [x] 9. 实现 `CommandExecutor`
  - [x] 9.1 实现 `CommandExecutor` 接口及其默认实现
    - 使用 `ProcessBuilder` 执行外部命令，将子进程 stderr 转发到 skillPack 的 stderr
    - 执行前检测工具可用性（`which`/`where`），不可用时抛出包含工具名的 `SkillPackException`
    - 非零退出码时抛出 `CommandFailedException`
    - _需求：6.4、6.5、7.4_
  - [x] 9.2 为 `CommandExecutor` 编写单元测试
    - 测试命令成功、非零退出码、工具不存在三种场景（使用系统内置命令模拟）
    - _需求：6.4、6.5_

- [x] 10. 实现 `VersionValidator`
  - [x] 10.1 实现 `VersionValidator` 接口及其默认实现
    - `detectCiTag`：按优先级读取 `CI_COMMIT_TAG`、`GITHUB_REF_NAME`、`TAG_NAME`，去除 `v` 前缀
    - `validate`：比较 expectedVersion 与 frontmatterVersion，不一致时抛出 `VersionMismatchException`（含两个值）
    - `--expected-version` 优先于环境变量；环境变量均不存在时跳过校验
    - _需求：8.1、8.2、8.3、8.4、8.5_
  - [x] 10.2 为 `VersionValidator` 编写单元测试
    - 测试各环境变量优先级、`v` 前缀去除、版本不一致抛出异常、均不存在时跳过
    - _需求：8.1、8.2、8.3、8.4、8.5_

- [x] 11. 实现 CLI 编排层（picocli）
  - [x] 11.1 实现 `SkillPackCli`、`BuildCommand`、`PublishCommand`
    - 使用 picocli 定义主命令和两个子命令，配置 `--source`（arity=1..*）、`--target`、`--expected-version`、`--help` 选项
    - `--source` 为父目录时遍历直接子目录，找到含 `SKILL.md` 的子目录依次处理
    - 多个 `--source` 路径依次处理
    - 每步骤向 stdout 打印进度信息（步骤名、生态名、Skill 名）
    - 未知子命令/选项时以非零退出码退出并输出使用说明
    - _需求：9.1、9.2、9.3、9.4、9.5、9.6、9.7、9.8、9.9、9.10_
  - [x] 11.2 在 `BuildCommand` 中串联完整构建流程
    - 按顺序调用：`VersionValidator` → `FrontmatterParser` → `FileListResolver` → 各 `EcosystemGenerator` → `CommandExecutor`（打包）
    - 根据 `--target` 过滤目标生态
    - _需求：9.1、7.5、7.6、7.7_
  - [x] 11.3 在 `PublishCommand` 中串联完整发布流程
    - 在构建流程基础上追加 `CommandExecutor`（发布）调用
    - 三个生态发布步骤相互独立，任一失败不影响其他目标
    - _需求：9.2、7.1、7.2、7.3、7.4、7.5、7.6、7.7_
  - [x] 11.4 为 CLI 编排层编写集成测试
    - 使用临时目录和 mock 组件测试 `build`/`publish` 子命令的完整流程
    - 测试 `--source` 父目录遍历、多次传入、`--target` 过滤
    - _需求：9.1 ~ 9.7_

- [x] 12. 配置 GraalVM Native Image 编译
  - 在 `build.gradle` 中配置 `org.graalvm.buildtools.native` 插件
  - 添加 picocli 的 Native Image 反射配置（`reflect-config.json`）
  - 配置 SnakeYAML 所需的反射和资源条目
  - 验证 `./gradlew nativeCompile` 可生成独立可执行二进制
  - _需求：9（CLI 工具整体可用性）_

- [x] 13. 最终检查点 —— 确保所有测试通过
  - 运行 `./gradlew test`，确保全部测试通过，如有问题请向用户说明。

## 备注

- 标有 `*` 的子任务为可选项，可在快速 MVP 阶段跳过
- 每个任务均引用了对应的需求条款，便于追溯
- 检查点任务确保增量验证，避免问题积累到最后
- 三个生态的发布步骤相互独立，任一失败不影响其他目标（需求 7.4）
