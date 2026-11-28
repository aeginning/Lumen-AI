# Lumen AI — Android

**Version 1.4.0** · 独立实现的 Android 多模型 AI 聊天客户端。使用 Kotlin、Jetpack Compose 和 Material 3；不是 RikkaHub 的 fork，不复用其代码、品牌或界面资源。

## 第五阶段新增

- **三协议原生 Tool Calling**：新增 OpenAI Chat Completions `tools/function`、Gemini `functionDeclarations/functionCall/functionResponse`、Anthropic `tools/tool_use/tool_result` 非流式适配。
- **Agent 工作台**：聊天顶部新增 Agent 入口，可连接 MCP Streamable HTTP 服务、读取工具清单、提交任务并由模型自主选择工具。
- **多轮执行**：将模型工具调用、工具结果写回各协议的正确消息结构，最多 6 轮、每轮最多 3 个工具调用。
- **逐次权限审批**：只读工具可自动执行；写入/删除及无法明确识别风险的工具逐次弹窗审批，展示工具名和参数；用户拒绝后本次任务不再重试该工具。
- **取消与边界**：模型请求和 MCP HTTP 请求支持协程取消；限制工具数量、参数大小和工具输出长度；工具描述及工具返回均按不可信数据处理。
- **版本升级**：Android versionCode 5，versionName 1.4.0。

## 第四阶段新增

- **Agent Runtime 核心**：新增有界多轮执行引擎、工具注册表、每轮调用数量限制、参数/输出大小限制、协程取消支持。
- **审批策略**：只读工具可按策略执行；外部写入和破坏性工具必须通过 `AgentApproval` 明确批准后才会执行。
- **不可信工具输出隔离标记**：工具返回内容在 transcript 中标记为不可信数据，提醒模型适配层不得将其解释为指令。
- **内置 Skills 目录**：研究、编程、写作、数据分析四种可复用提示模板；技能仅提供提示，不授予设备权限。
- **Agent 单元测试**：覆盖只读工具执行、写入审批拒绝、不可信输出标记、重复工具名称拒绝。

## 第三阶段新增

- **语音输入**：调用 Android 系统语音识别 Activity，将识别结果填入输入框；不在后台录音。
- **语音朗读**：使用 Android TextToSpeech 朗读最近一条助手回复。
- **文档解析**：支持 TXT、Markdown、CSV、JSON、XML、PDF、DOCX、XLSX；纯文本提取后作为附件上下文发送。单文件最大 12 MB，抽取文本最多 200,000 字符。
- **MCP Streamable HTTP**：连接 HTTPS MCP 服务、初始化会话、读取 `tools/list`、编辑 JSON 参数并调用 `tools/call`。工具返回内容可插入聊天草稿。令牌仅保存在当前界面内存，不写入持久化存储。
- **技能快捷模板**：编程、翻译、写作、学习、总结五种提示模板，可一键插入输入框。
- **模型连接测试与发现**：通过 OpenAI 兼容 `/models`、Gemini `/models`、Anthropic `/v1/models` 查询模型 ID；可点击模型填入配置。
- **生成控制**：停止生成会取消底层 OkHttp 请求；支持重新生成上一轮回复和继续回答。
- **代码块语法着色**：对常见语言关键字、字符串、注释和数字做轻量着色，不依赖在线高亮服务。
- **GitHub Actions**：新增 Android CI workflow，自动运行单元测试并构建 Debug APK、上传构建产物。

## 已有能力

- OpenAI Chat Completions 兼容、Google Gemini 原生 REST/SSE、Anthropic Claude Messages 原生 REST/SSE。
- 图片输入（JPEG、PNG、GIF、WebP，最大 8 MB）。
- 可选 Brave Search API 联网搜索，最多使用 6 条搜索摘要作为当前请求的参考上下文。
- 对话历史、服务配置、JSON 备份与恢复。
- Provider API Key 与 Brave Search API Key 使用 Android Keystore AES-GCM 加密后保存在应用私有存储。

## 技术栈与环境

- Kotlin 2.4.21
- Android Gradle Plugin 9.5.3
- Gradle 9.6.0
- JDK 17
- Android SDK 37.1（项目 compileSdk 使用 Android 37 minor API level 1）
- Jetpack Compose BOM 2026.11.01 / Material 3
- OkHttp 4.12.0
- PDFBox-Android 2.0.27.0
- Android Keystore（AES/GCM/NoPadding）

## 构建

1. 解压 ZIP，使用 Android Studio 打开 `LumenAI` 项目根目录。
2. 安装 JDK 17、Android SDK Platform 37.1，并接受 SDK License。
3. 使用 Gradle 9.6.0。源码包保留 Wrapper 配置，但不包含官方 `gradle-wrapper.jar`。
4. 等待 Gradle Sync，连接 Android 设备或启动模拟器。
5. 运行 `app` 配置，或在项目目录执行 `gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug`。

Debug APK 输出位置：`app/build/outputs/apk/debug/app-debug.apk`。

### GitHub Actions

将项目推送到 GitHub 的 `main` 或 `master` 分支后，`.github/workflows/android.yml` 会执行单元测试和 Debug APK 构建，并将 APK 保存为 `lumen-ai-debug-apk` workflow artifact。CI 的 SDK/AGP/Gradle 版本需要随 Android 官方发布节奏维护。

## 配置模型

在应用设置中添加模型服务并选择协议。点击“测试连接 / 获取模型列表”可以尝试读取服务商模型列表；部分兼容服务不开放模型列表接口，此时可手动填写模型 ID。

| 协议 | 默认 Base URL | 认证方式 |
|---|---|---|
| OpenAI 兼容 | `https://api.openai.com/v1` | Bearer API Key（部分服务可选） |
| Gemini 原生 | `https://generativelanguage.googleapis.com/v1beta` | `x-goog-api-key` |
| Claude 原生 | `https://api.anthropic.com/v1` | `x-api-key` + `anthropic-version` |

## Agent 工作台使用

1. 先在“服务”中配置并选择支持工具调用的 OpenAI 兼容、Gemini 或 Claude 模型。
2. 点击聊天顶部“Agent”，输入可信的 MCP HTTPS endpoint 和本次使用的可选 Bearer Token。
3. 点击“连接 / 刷新 MCP 工具”，确认工具名称、描述和服务来源可信。
4. 输入任务并启动 Agent。模型会根据可用工具描述自行决定是否调用工具，并在最多 6 轮内迭代。
5. 只读工具可自动执行；外部写入、删除和无法识别风险的工具会显示审批弹窗。检查参数后再批准或拒绝。
6. 任务结束后可将最终结果插入聊天草稿。

MCP Token 仅保存在 Agent 对话框的内存状态，不写入持久化存储。关闭对话框或应用后不保留。Agent 工具清单仅在当前工作台会话内有效，不会持久化。

## Agent 当前边界

- 通过非流式接口执行 Agent 工具调用；普通聊天仍使用既有流式接口。
- 仅连接一个 MCP Streamable HTTP endpoint；尚不支持 OAuth、stdio、本地服务、多服务器持久化管理。
- 不同服务商的 OpenAI 兼容实现对 Tool Calling 的支持程度不同；部分模型/代理可能不支持或使用不同 JSON Schema 子集。
- Gemini 与 Anthropic 对工具 Schema 的约束不同；复杂 JSON Schema 可能需要简化。工具调用不兼容时会显示接口错误，不会自动降级为未经确认的手动执行。
- 风险分类依据工具名称和描述中的关键词进行保守判断；无法明确分类时按外部写入处理。但分类无法替代用户检查工具来源和实际参数。
- 目前不支持模型并行工具调用的并发执行；同一轮按顺序执行，减少副作用竞态。

## MCP 使用

1. 点击聊天顶部的“MCP”。
2. 输入可信 MCP Streamable HTTP HTTPS endpoint 和可选 Bearer Token。
3. 点击“连接并获取工具”，选择工具并填写符合服务端 JSON Schema 的 `arguments`。
4. 点击“执行工具”，确认结果后可插入聊天草稿，再由当前模型分析。

**当前 MCP 是用户显式选择和执行的手动工具流程**，尚未实现模型自动发起 tool call、工具调用循环、OAuth 授权流程、stdio 本地服务或多服务器持久化管理。不要连接不可信 MCP 服务；工具可能访问外部数据或执行有副作用的操作。令牌不持久化，但会在本次会话内用于连接。

## 语音和文件

- 语音输入依赖设备上可用的系统语音识别服务及其网络/语言支持；应用不在后台录音。
- 语音朗读依赖 Android TextToSpeech 引擎和设备语言包。
- PDF 通过 PDFBox-Android 提取可选中的文本；扫描件/纯图片 PDF 不做 OCR。
- DOCX 提取正文段落文本；XLSX 提取工作表单元格值。复杂格式、图表、公式、批注、嵌入对象和宏不会执行或完整保留。
- 文档最大 12 MB，解压后单个 XML 条目也限制 12 MB，最终附件文本最多 200,000 字符。

## 备份与安全

- 备份包含服务元数据和聊天记录，不包含 API Key、Brave Key、MCP Token 或图片二进制/设备 URI。
- 导入时按 Provider ID 保留本机现有 API Key；新设备需要重新填写密钥。
- API Key 使用 AES-256-GCM 加密，密钥由 Android Keystore 保管。
- 聊天正文和附件文本目前保存在应用私有 SharedPreferences JSON 中，**未单独加密**。不要把高度敏感内容保存在聊天记录中。
- Android 自动备份关闭；卸载应用会清除本地数据，请自行导出备份。
- 所有服务 endpoint 均要求 HTTPS，禁止 URL 中包含用户名、密码、query 或 fragment。
- MCP Token 只保留在 MCP 对话框的内存状态；应用退出或关闭对话框后不保留。

## 目录结构

```text
LumenAI/
├── .github/workflows/android.yml
├── app/src/main/java/com/example/lumenai/
│   ├── MainActivity.kt
│   ├── agent/AgentRuntime.kt
│   ├── agent/BuiltinSkills.kt
│   ├── data/DocumentExtractor.kt
│   ├── data/Models.kt
│   ├── data/LocalStore.kt
│   ├── network/ProviderClient.kt
│   ├── network/ProviderAgentAdapter.kt
│   ├── network/ProviderEndpoints.kt
│   ├── network/BraveSearchClient.kt
│   ├── network/McpClient.kt
│   ├── security/ApiKeyVault.kt
│   └── ui/LumenApp.kt + MainViewModel.kt
└── app/src/test/java/com/example/lumenai/network/ProviderEndpointsTest.kt
```

## 已知限制

- 本交付环境没有 Android SDK、Gradle 可执行文件或 Android 设备，尚未运行完整 Android Gradle 构建、APK 安装和真机回归；CI workflow 已提供，但尚未在 GitHub 上执行。
- 模型发现依赖服务商开放 models list endpoint；兼容 API 若不支持需手动输入模型名。
- Agent 自动工具调用目前仅支持单 MCP Streamable HTTP 服务；不支持 stdio/SSE 旧传输和 OAuth。
- Markdown 和代码高亮为轻量实现，不是完整 CommonMark/GFM 或 IDE 级语法解析器；暂不支持 LaTeX 数学排版。
- PDF 扫描件不 OCR；Office 文档只提取部分文本内容。
- 语音能力依赖 Android 系统服务；不同厂商设备行为可能不同。
- 不同模型的图片输入、上下文长度、速率限制和模型 ID 由服务商账户权限决定。
