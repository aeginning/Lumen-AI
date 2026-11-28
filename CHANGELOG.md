# 更新日志

## 1.4.0 - 第五阶段

- 新增 OpenAI 兼容、Gemini、Anthropic 三种原生工具调用协议适配。
- 新增 Agent 工作台：连接 MCP 服务、自动读取工具清单、由模型选择并调用工具。
- 新增 Agent 多轮执行，最多 6 轮，每轮最多 3 次工具调用。
- 新增写入/破坏性工具逐次审批，展示具体工具名和参数；拒绝后本次任务禁止重试该工具。
- 新增 Agent 结果插入聊天草稿。
- MCP 与模型网络请求支持协程取消；工具输出/描述按不可信数据处理。
- 增加 Agent transcript 工具调用保留和拒绝后不重试测试。
- Android versionCode 升至 5，versionName 升至 1.4.0。

### 已知限制

- Agent 通过非流式请求调用模型；普通聊天保持流式。
- 单个 MCP endpoint，仅支持 Streamable HTTP；无 OAuth、stdio 和多服务器持久化。
- 不同服务商 Tool Calling 和 JSON Schema 兼容程度不同，复杂 Schema 可能需要简化。
- 风险识别采用名称/描述关键词的保守分类，不能代替用户检查工具来源与参数。
- 未在本环境完成 Android Gradle 构建或真机验证。

## 1.3.0 - 第四阶段

- 新增有界 Agent Runtime，多轮规划/工具执行协议。
- 新增工具注册表与风险级别：只读、外部写入、破坏性操作。
- 外部写入和破坏性操作必须通过显式审批回调。
- 新增每轮工具数量、最大轮数、参数长度、输出长度限制。
- 新增协程取消支持和不可信工具输出标记。
- 新增研究、编程、写作、数据分析四个内置 Skills。
- 新增 Agent Runtime 单元测试。
- Android versionCode 升至 4，versionName 升至 1.3.0。

### 已知限制

- 第四阶段仅提供独立 Agent 执行内核；原生模型工具调用与 MCP 桥接在 1.4.0 集成。
- Skills 当前为内置提示模板，尚无 ZIP 导入、脚本执行或权限授予功能。
- SharedPreferences 存储尚未迁移 Room。
- 未在本环境完成 Android Gradle 构建或真机验证。
