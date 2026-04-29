# dependency-agent

LLM 驱动的 Maven 依赖管理智能 agent。一次性 CLI 工具，自动扫描 Maven 项目、解析依赖树，
检测三类常见问题，并调用 LLM 给出修复建议。

> **首选模型：[小米 MiMo 开放平台](https://platform.xiaomimimo.com)** — 本工具默认 provider 为 `mimo`，
> 通过 OpenAI 兼容协议直接接入，专为 Java/Maven 工程的依赖治理任务调优 prompt。
> 同时也支持 Anthropic Claude、OpenAI、DeepSeek、Ollama 本地模型作为备选。

## 解决什么问题

Java 工程师每天都在被三类依赖问题坑：

1. **统一管理被破坏（OVERRIDE）**：parent POM 或 BOM 已经统一了某个 jar 的版本，但子模块用 `<version>` 显式指定了别的版本，破坏了整体管理能力。上线后某个模块加载错版本，线上炸。
2. **依赖版本冲突（CONFLICT）**：同一 `groupId:artifactId` 在依赖树里出现多个版本，被 Maven 的 nearest-wins 策略仲裁掉的版本可能并非你预期的那个。
3. **隐式（传递）依赖（IMPLICIT）**：源码里 `import` 了某个包，但 pom 中没有直接声明，依赖来源完全靠传递。一旦上游升级 / 替换，编译可能突然挂掉。

`mvn dependency:tree` 能给原始数据，但人肉看几千行树根本不可行。`maven-enforcer-plugin` 能做规则检测，但**给不出修复建议**——这就是 LLM 的价值切入点。

## 工作原理

```
PomScanner          ┐
SourceImportScanner ├──> ScanResult ──> 3 个检测器 ──> Markdown 报告 ──> MiMo LLM 智能分析
DependencyTreeBuilder ┘                  Override / Conflict / Implicit
```

1. **PomScanner**：递归发现所有 `pom.xml`，解析 `<dependencies>` 与 `<dependencyManagement>`，自动展开 `${...}` 属性。
2. **SourceImportScanner**：用 JavaParser 提取每个模块源码里的 `import` 包路径。
3. **DependencyTreeBuilder**：调用 `mvn dependency:tree -Dverbose=true` 拿到 Maven 真实仲裁后的依赖树（含 `omitted for conflict with X` 标记）。
4. **3 个检测器**输出确定性的 issue 列表（这一步不调 LLM，可机器消费）。
5. **DependencyAgent** 把 issue 喂给 LLM，让它生成带优先级的修复建议（具体改哪个 pom 的哪一行、为什么）。

## 环境要求

- 本机：JDK 8+ 与 Maven（`mvn` 在 `PATH` 上）
- 被扫描项目：能在本机 `mvn dependency:tree` 跑通（settings.xml、私服认证等已配置好）

## 安装与构建

```bash
git clone <this-repo>
cd dependency-agent
mvn clean package
# 产物：target/dependency-agent.jar （shaded fat jar）
```

## LLM 配置

```bash
cp config/agent.yml.example config/agent.yml
# 编辑 config/agent.yml，选 provider、填模型与 api_key
```

支持 5 种 provider，统一接口：

| provider | 默认 endpoint | 典型 model | 备注 |
|---|---|---|---|
| **`mimo`**（默认） | `https://api.xiaomimimo.com/v1` | `mimo-pro`、`mimo-air` | **小米 MiMo 开放平台**，OpenAI 兼容协议 |
| `anthropic` | `https://api.anthropic.com` | `claude-sonnet-4-6` | |
| `openai` | `https://api.openai.com/v1` | `gpt-4o`、`gpt-4o-mini` | 也支持任何 OpenAI 兼容协议，配 `base_url` |
| `deepseek` | `https://api.deepseek.com` | `deepseek-chat` | |
| `ollama` | `http://localhost:11434` | 本地任意模型 | 离线场景 |

`api_key` 字段支持 `${ENV_VAR}` 形式从环境变量读取，避免明文。

### 使用 MiMo（默认）

```bash
# 1. 在 https://platform.xiaomimimo.com 申请 API key
export MIMO_API_KEY=sk-...

# 2. 直接用默认配置
java -jar target/dependency-agent.jar scan /path/to/your-maven-project
```

`agent.yml` 不存在时会要求你先 copy 模板；模板默认就是 `provider: mimo`。

## 用法

```bash
# 基本用法：扫描某个 Maven 项目
java -jar target/dependency-agent.jar scan /path/to/your-maven-project

# 自定义配置与报告路径
java -jar target/dependency-agent.jar scan /path/to/your-maven-project \
    --config config/agent.yml \
    --report dep-report.md

# 仅跑规则检测，不调 LLM（无需 api_key）
java -jar target/dependency-agent.jar scan /path/to/your-maven-project --skip-llm

# 指定 mvn 路径
java -jar target/dependency-agent.jar scan /path/to/proj --mvn /opt/maven/bin/mvn
```

## 试用：内置 sample 项目

`examples/sample-multi-module` 是一个故意埋了三类问题的 Maven 项目：

```bash
java -jar target/dependency-agent.jar scan examples/sample-multi-module --skip-llm \
    --report sample-report.md
open sample-report.md
```

预期能看到：
- module-a 的 fastjson:1.2.70 覆盖了 parent 管理的 1.2.83（**OVERRIDE / HIGH**）
- module-b 中 jackson-core 2.13.0 vs 2.14.0 的版本冲突（**CONFLICT / MEDIUM**）
- module-b 源码 import `org.slf4j` 但只通过 logback-classic 传递引入（**IMPLICIT / LOW**）

## 为什么用 MiMo

MiMo 适合本工具的关键原因：

- **任务匹配**：依赖修复建议属于"基于结构化输入的代码工程类推理"，MiMo 系列在中文工程语境下有较好的稳定性，能直接产出可执行的中文修复指引（哪个 pom 的哪一行、为什么）。
- **协议兼容**：OpenAI Chat Completions 协议，零迁移成本，已有的 `OpenAIProvider` 直接复用。
- **实际可用**：本工具的 prompt 与默认 `temperature=0.2`、`max_tokens=4096` 已针对 MiMo 调校。

## 项目结构

```
.
├── pom.xml
├── config/agent.yml.example
├── src/main/java/com/getxiaomi/depagent/
│   ├── Main.java
│   ├── cli/ScanCommand.java
│   ├── config/                    # YAML 配置
│   ├── scanner/                   # pom + 源码扫描
│   ├── analyzer/                  # mvn dependency:tree + 3 个检测器
│   ├── model/                     # 数据结构
│   ├── llm/                       # 5 种 provider（MiMo / Anthropic / OpenAI / DeepSeek / Ollama）
│   ├── agent/DependencyAgent.java # 编排
│   └── report/MarkdownReporter.java
└── examples/sample-multi-module/  # 内置测试样例
```

## 当前限制 / 后续路线

- `ImplicitDepDetector` 用 artifactId 作为包名启发，未真正打开本地 jar 索引内部包名。命中率取决于命名规范度；后续可加 `jar -tf` 索引模式提升精度。
- 不解析 `<exclusions>`、`<optional>`，可能在边界场景产生噪声。
- 一次性扫描，不监听文件变化。
- **路线图**：多轮 agent 闭环（扫描→LLM 建议→自动 patch pom→重扫验证→收敛），目前是单轮。

## License

MIT
