# Gas Ops Copilot

[简体中文](./README.md) | English

An enterprise **AI Operation Copilot** designed for gas utility service-hall agents. Built independently with **Spring Boot 3 + LangChain4j + DeepSeek + Local BGE Vector Search (Agentic RAG)**, focusing on **Prompt Engineering, Multi-turn Dialogue Design, Function Calling, and Clean Product Aesthetics**.

---

## Key Capabilities

- **Real-time Tool Calling (Function Calling)**: Exposes core customer account and gas bill lookup APIs as structured LLM tools, ensuring dynamic operational data (balances, arrears, meter readings, valve status) is strictly grounded in authoritative sources.
- **Agentic RAG Knowledge Base**: Powered by an in-process quantized Chinese embedding model (`BGE-small-zh-v1.5-q` via ONNX) and recursive chunking. The model autonomously decides when to query policy documents, avoiding retrieval latency and context noise on purely transactional turns.
- **Multi-turn Memory & Session Isolation**: Maintains per-session sliding windows (`MessageWindowChatMemory` keyed by `sessionId`), supporting coreference resolution, slot filling, and instant memory reset.
- **Safety-First Override**: Implements a domain-critical guardrail in the System Prompt—whenever gas leaks, odors, or alarm triggers are detected, the copilot bypasses standard lookup flows and immediately outputs standardized emergency instructions.
- **Built-in Copilot Workbench & Live Trace Inspector**: Zero-build modern Web UI with SSE token streaming, multi-session switching, inline tool-call badges, and a real-time **ChatMemory & Tool Trace Inspector** drawer.

---

## Product Preview

### 1. Service-Hall Copilot Workbench
<img width="2552" height="1254" alt="Gas Ops Copilot Home" src="https://github.com/user-attachments/assets/04cfc45d-b59b-48ed-b89b-31e6177d3b7f" />

### 2. Real-time Tool Calling (Function Calling)
<img width="2552" height="1254" alt="Function Calling" src="https://github.com/user-attachments/assets/15ea77d8-b5a5-4456-8ca3-79cbca45b3c9" />

### 3. Knowledge Base Semantic Search (Agentic RAG)
<img width="2552" height="1254" alt="Agentic RAG" src="https://github.com/user-attachments/assets/752b4e1f-9e11-40a6-b028-5ac6f9aee931" />

---

## Architecture

```mermaid
flowchart LR
    UI["Agent Web Workbench<br/>(SSE Streaming + Trace UI)"] --> API["OperationApiController<br/>(/api/assistant/*)"]
    Core["Core Revenue System<br/>(OpenFeign)"] --> API
    API --> Service["OperationAssistant<br/>(LangChain4j AI Service)"]

    subgraph Orchestration["AI Orchestration Layer"]
        Service --> Prompt["System Prompt<br/>(Safety Override / Routing / Multi-turn)"]
        Service --> Memory["ChatMemoryProvider<br/>(Session Isolation + TTL Sliding Window)"]
        Service --> LLM["DeepSeek LLM<br/>(OpenAI-Compatible API)"]
    end

    LLM -->|Real-time Data| BizTools["GasOperationTools<br/>→ RevenueClient (OpenFeign / Mock)"]
    LLM -->|Static Policy| RagTool["GasKnowledgeBaseTools<br/>(Agentic RAG)"]
    RagTool --> Vector["EmbeddingStore (ES / In-Memory)<br/>+ BGE-small-zh-v1.5 (ONNX)"]
```

---

## Prompt Engineering & Multi-turn Design

The conversational experience is engineered around four core principles (see [`src/main/resources/system-prompt.txt`](src/main/resources/system-prompt.txt)):

1. **Safety-First Override (Highest Priority)**
   - Gas utility operations are safety-critical. Upon detecting leak/odor/alarm intent, the assistant immediately emits a 4-step emergency protocol (shut off main valve → ventilate → no electrical switches or open flames → evacuate & call emergency dispatch) without delaying for account verification.
2. **Dynamic vs. Static Routing & Multi-Tool Chaining**
   - Enforces strict separation between live transactional data (Tool Calling) and static business SOPs (Agentic RAG), while chaining both tools automatically for compound inquiries (e.g., querying an overdue shutoff account and explaining recharge restoration timelines).
3. **Slot Filling & Coreference Resolution**
   - Prompts concisely when required identifiers (`customerId` / `billNo`) are missing instead of guessing; resolves pronouns and elliptical follow-ups ("What about his bill?", "Why is the unit price so high?") seamlessly across turns.
4. **Tool-Aware Sliding Window Sizing**
   - Each tool-augmented turn writes 4 messages to memory (`User → Ai(tool_call) → ToolResult → Ai(answer)`), plus 1 pinned `SystemMessage`. Window size is calibrated via `1 + 4 × N = 21` to preserve 5 full tool-calling turns cleanly.

---

## Data Privacy & Mock Disclaimer

> **Enterprise Privacy Notice**: To protect former employer trade secrets and customer PII, this public repository defaults to `ai.revenue.mode=mock` via [`MockRevenueClient.java`](src/main/java/com/pmf/ai/client/MockRevenueClient.java) and a desensitized sample SOP ([`faq.md`](src/main/resources/knowledge/faq.md)).
>
> In production deployments, [`RevenueClient`](src/main/java/com/pmf/ai/client/RevenueClient.java) binds to OpenFeign clients against core revenue microservices, while `ChatMemoryStore` and `EmbeddingStore` swap to **Redis (with TTL)** and **Elasticsearch (`dense_vector`)** without modifying the tool contract, prompt, or orchestration layer.

### Sample Test Profiles

| Customer ID / Account No | Bill No | Scenario | Suggested Multi-turn Flow |
|---|---|---|---|
| `1001` / `HZ20250001` | `BILL202501001` | Active resident · Positive balance | Account lookup → Paid bill lookup |
| `1002` / `HZ20250002` | `BILL202501002` | **Overdue shutoff · IoT valve closed** | Diagnose shutoff → "Check his bill" → "How to pay & restore gas?" |
| `1003` / `HZ20250003` | `BILL202501003` | **Tier-3 pricing · High meter reading** | Inspect high bill & explain tiered tariff → Ask about meter inspection |
| `9999` (Non-existent) | — | **Hallucination Guardrail Test** | Verify grounded fallback when no record exists |

---

## Quick Start

### Prerequisites

- **JDK 17+**
- **Maven 3.8+**
- **DeepSeek API Key**

### Option 1: Windows One-Click Launcher

1. Double-click [`start.bat`](start.bat) in the project root (on first run it generates a local `.env` from `.env.example`; `.env` is gitignored);
2. Set your `DEEPSEEK_API_KEY` inside `.env`;
3. Double-click `start.bat` again to load environment variables and launch the application.

### Option 2: Command Line

```bash
# macOS / Linux
export DEEPSEEK_API_KEY="sk-your-api-key"
mvn spring-boot:run
```

```powershell
# Windows PowerShell
$env:DEEPSEEK_API_KEY="sk-your-api-key"
mvn spring-boot:run
```

Open the built-in Copilot Workbench at `http://localhost:8088`.

---

## API Reference

| Endpoint | Description |
|---|---|
| `GET /` | Built-in Agent Copilot Web UI (SSE streaming + live Context Inspector) |
| `POST /api/assistant` | Synchronous JSON chat endpoint for OpenFeign microservice integration |
| `GET /api/assistant/stream` | SSE streaming endpoint (`?sessionId=...&message=...`) |
| `GET /api/assistant/sessions/{sessionId}/memory` | Inspect live sliding-window messages and tool execution trace |
| `DELETE /api/assistant/sessions/{sessionId}/memory` | Clear server-side memory for a session |
| `GET /actuator/health` | Service health check endpoint for K8s / gateway probes |

