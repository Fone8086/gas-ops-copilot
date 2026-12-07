# Gas Ops Copilot

简体中文 | [English](./README_EN.md)

面向燃气公司营业厅一线坐席的 **AI 运营副驾驶（AI Operation Copilot）**。基于 **Spring Boot 3 + LangChain4j + DeepSeek + 本地 BGE 向量检索（Agentic RAG）** 独立构建，聚焦 **Prompt Engineering、多轮对话上下文设计、实时业务工具调用（Function Calling）与企业级交互体验**。

---

## 核心特性

- **实时业务工具调用（Function Calling）**：将客户账户查询、气费账单明细查询封装为结构化 AI Tool，确保欠费金额、表具状态、抄表读数等动态数据严格来自业务系统而非模型记忆。
- **自主式知识库检索（Agentic RAG）**：基于本地 ONNX 中文向量模型（`BGE-small-zh-v1.5-q`）与文档递归切片，由模型按需自主触发知识库检索，避免对纯实时账单查询或寒暄请求引入噪声。
- **多轮对话与会话隔离（Multi-turn Memory）**：按 `sessionId` 独立维护滑动窗口记忆（`MessageWindowChatMemory`），支持多轮指代消解、缺参追问（Slot Filling）与一键清空重置。
- **安全优先熔断（Safety-First Override）**：针对燃气行业高危场景（异味、漏气、报警器响），在 System Prompt 中设定最高优先级安全规则，跳过常规查询直接输出标准化应急处置指引。
- **高质感坐席 Web 工作台 + 链路透视**：内置开箱即用的 SSE 流式对话界面，支持多工位会话切换、工具调用徽章展示，以及右侧实时 **ChatMemory & Tool Trace 透视面板**。

---

## 界面预览

### 1. 营业厅坐席工作台首页
<img width="2552" height="1254" alt="Gas Ops Copilot Home" src="https://github.com/user-attachments/assets/04cfc45d-b59b-48ed-b89b-31e6177d3b7f" />

### 2. 实时业务工具调用（Function Calling）
<img width="2552" height="1254" alt="Function Calling" src="https://github.com/user-attachments/assets/15ea77d8-b5a5-4456-8ca3-79cbca45b3c9" />

### 3. 业务规范向量检索（Agentic RAG）
<img width="2552" height="1254" alt="Agentic RAG" src="https://github.com/user-attachments/assets/752b4e1f-9e11-40a6-b028-5ac6f9aee931" />

---

## 系统架构

```mermaid
flowchart LR
    UI["坐席 Web 工作台<br/>(SSE Streaming + Trace UI)"] --> API["OperationApiController<br/>(/api/assistant/*)"]
    Core["燃气核心营收系统<br/>(OpenFeign)"] --> API
    API --> Service["OperationAssistant<br/>(LangChain4j AI Service)"]

    subgraph Orchestration["AI 编排层"]
        Service --> Prompt["System Prompt<br/>(安全熔断 / 路由护栏 / 多轮策略)"]
        Service --> Memory["ChatMemoryProvider<br/>(Session 隔离 + TTL 滑动窗口)"]
        Service --> LLM["DeepSeek LLM<br/>(OpenAI 兼容协议)"]
    end

    LLM -->|实时查询| BizTools["GasOperationTools<br/>→ RevenueClient (OpenFeign / Mock)"]
    LLM -->|静态规范| RagTool["GasKnowledgeBaseTools<br/>(Agentic RAG)"]
    RagTool --> Vector["EmbeddingStore (ES / 内存)<br/>+ BGE-small-zh-v1.5 (ONNX)"]
```

---

## Prompt Engineering 与多轮对话设计

本项目将 Prompt 与对话流作为一等公民设计（详见 [`src/main/resources/system-prompt.txt`](src/main/resources/system-prompt.txt)）：

1. **安全优先熔断机制（Safety-First Override）**
   - 燃气行业容错率极低。当识别到「煤气味 / 漏气 / 报警器响」等高危意图时，模型立即跳过常规槽位追问与工具查询，第一时间输出「关总阀 → 开窗通风 → 禁电器明火 → 室外报修」四步标准指引。
2. **动静分离与跨工具串联（Tool Routing & Chaining）**
   - 严格区分**动态实时数据**（强制 Tool Call）与**静态业务规则**（强制 RAG），在复合问题（如“查出 1003 账单偏高并解释阶梯气价原因”）中自动串联实时查询与知识库检索。
3. **槽位填充与指代消解（Slot Filling & Coreference）**
   - 缺少客户 ID / 户号时礼貌追问，杜绝猜测参数；后续轮次出现“他”“那笔账单”“怎么帮他恢复”等省略指代时，直接复用历史上下文，不重复索要已知信息。
4. **工具调用感知的窗口容量计算（Sliding Window Budget）**
   - 一次带 Function Calling 的对话会向记忆写入 4 条消息（`User → Ai(tool_call) → ToolResult → Ai(answer)`），加 1 条常驻 `SystemMessage`。窗口容量按 `1 + 4 × N` 精确设定为 `21`（稳定保留 5 轮完整工具对话）。

---

## 数据脱敏与仿真说明

> **企业隐私保护声明**：为保护原企业商业机密与燃气用户个人隐私，本公开仓库默认通过 `ai.revenue.mode=mock` 装配脱敏网关 [`MockRevenueClient.java`](src/main/java/com/pmf/ai/client/MockRevenueClient.java) 与示例知识库 [`faq.md`](src/main/resources/knowledge/faq.md)。
>
> 在生产部署中，核心营收查询通过 [`RevenueClient`](src/main/java/com/pmf/ai/client/RevenueClient.java) 的 OpenFeign 实现对接主业务系统，`ChatMemoryStore` 与 `EmbeddingStore` 分别切换为 **Redis（带 TTL）** 与 **Elasticsearch（`dense_vector` 向量检索）**，上层 Tool 契约、Prompt 与多轮编排逻辑无需任何改动。

### 内置脱敏测试样本

| 客户 ID / 户号 | 账单编号 | 预设业务场景 | 推荐多轮演示路径 |
|---|---|---|---|
| `1001` / `HZ20250001` | `BILL202501001` | 正常居民户 · 无欠费有余额 | 查账户 → 查账单（已销账） |
| `1002` / `HZ20250002` | `BILL202501002` | **欠费停气 · 物联网表自动关阀** | 查 1002 停气原因 → 追问“他账单多少？” → 追问“怎么缴费、充完多久复气？” |
| `1003` / `HZ20250003` | `BILL202501003` | **三档阶梯气价 · 抄表读数偏高** | 查 1003 账单并解释为什么单价这么高 → 追问如何申请上门核表 |
| `9999`（不存在） | — | **防幻觉边界测试** | 验证工具未命中时如实兜底、不编造金额 |

---

## 快速启动

### 环境要求

- **JDK 17+**
- **Maven 3.8+**
- **DeepSeek API Key**（兼容 OpenAI 协议）

### 方式一：Windows 一键启动（推荐）

1. 双击项目根目录下的 [`start.bat`](start.bat)（首次运行会自动复制 `.env.example` 生成本地 `.env` 文件，已加入 `.gitignore`，不会提交至仓库）；
2. 编辑 `.env` 填入你的 `DEEPSEEK_API_KEY`；
3. 再次双击 `start.bat` 即可自动加载环境变量并启动服务。

### 方式二：命令行启动

```powershell
# Windows PowerShell
$env:DEEPSEEK_API_KEY="sk-your-api-key"
mvn spring-boot:run
```

```bash
# macOS / Linux
export DEEPSEEK_API_KEY="sk-your-api-key"
mvn spring-boot:run
```

启动完成后（首次启动会加载本地 BGE-small-zh ONNX 模型并自动构建知识库向量索引），浏览器访问：

- **坐席 Web 工作台**：`http://localhost:8088`

---

## 接口契约

| 方法与路径 | 说明 |
|---|---|
| `GET /` | 内置坐席 Web 工作台（支持流式输出、多会话切换、上下文链路透视） |
| `POST /api/assistant` | 同步对话接口（JSON），供核心营收系统通过 OpenFeign 远程调用集成 |
| `GET /api/assistant/stream` | SSE 流式对话端点（`?sessionId=...&message=...`） |
| `GET /api/assistant/sessions/{sessionId}/memory` | 获取指定会话当前滑动窗口内的消息与工具调用链路快照 |
| `DELETE /api/assistant/sessions/{sessionId}/memory` | 清空指定会话的服务端记忆 |
| `GET /actuator/health` | 微服务健康检查端点（供 K8s / 网关探活） |

---

## 技术栈

| 维度 | 选型 |
|---|---|
| 后端框架 | Java 17 · Spring Boot 3.3.5 |
| AI 编排 | LangChain4j 1.0.1 · Reactor SSE |
| 大语言模型 | DeepSeek（OpenAI 兼容协议） |
| 本地向量化 | BGE-small-zh-v1.5 Quantized（ONNX 进程内推理，零外部依赖） |
| 前端工作台 | 原生 HTML5 / CSS3 / ES6（零构建、开箱即用） |
| 质量与运维 | JUnit 5 单元测试 · Spring Boot Actuator · 全局异常拦截 |


