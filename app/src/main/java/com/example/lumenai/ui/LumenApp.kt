package com.example.lumenai.ui

import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lumenai.data.AppUiState
import com.example.lumenai.data.ChatMessage
import com.example.lumenai.data.ChatSession
import com.example.lumenai.data.ProviderConfig
import com.example.lumenai.data.ProviderProtocol
import com.example.lumenai.network.McpClient
import com.example.lumenai.network.ProviderAgentAdapter
import com.example.lumenai.agent.AgentRuntime
import com.example.lumenai.agent.AgentContext
import com.example.lumenai.agent.AgentToolCall
import com.example.lumenai.agent.AgentToolDescriptor
import com.example.lumenai.agent.AgentToolHandler
import com.example.lumenai.agent.AgentApproval
import com.example.lumenai.agent.RegisteredAgentTool
import com.example.lumenai.agent.ToolRisk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val Brand = Color(0xFF6257D9)
private val Muted = Color(0xFF77798C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LumenApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val darkMode = androidx.compose.foundation.isSystemInDarkTheme()
    val scheme = if (darkMode) {
        darkColorScheme(primary = Color(0xFFB9B2FF), secondary = Color(0xFFB8C6FF))
    } else {
        lightColorScheme(
            primary = Brand,
            secondary = Color(0xFF5478C8),
            background = Color(0xFFF7F8FC),
            surface = Color.White,
            surfaceVariant = Color(0xFFEDEDFC)
        )
    }

    MaterialTheme(colorScheme = scheme) {
        var draft by remember { mutableStateOf("") }
        var showSettings by remember { mutableStateOf(false) }
        var showHistory by remember { mutableStateOf(false) }
        var showMcp by remember { mutableStateOf(false) }
        var showAgent by remember { mutableStateOf(false) }
        var skillMenuExpanded by remember { mutableStateOf(false) }
        var providerMenuExpanded by remember { mutableStateOf(false) }
        val snackbarHostState = remember { SnackbarHostState() }
        val focusManager = LocalFocusManager.current
        val context = androidx.compose.ui.platform.LocalContext.current
        val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) draft = listOf(draft, spoken).filter { it.isNotBlank() }.joinToString(" ")
        }
        val tts = remember(context) { TextToSpeech(context) { } }
        DisposableEffect(tts) { onDispose { tts.stop(); tts.shutdown() } }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
        var selectedFileName by remember { mutableStateOf<String?>(null) }
        var selectedFileText by remember { mutableStateOf<String?>(null) }
        var useWebSearch by remember { mutableStateOf(false) }

        val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                selectedImageUri = uri
            }
        }
        val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                runCatching {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: "文本附件"
                    val textContent = com.example.lumenai.data.DocumentExtractor(context.contentResolver).extract(uri, name)
                    selectedFileName = name
                    selectedFileText = textContent
                }.onFailure { error ->
                    scope.launch { snackbarHostState.showSnackbar("附件读取失败：${error.message ?: "格式不支持"}") }
                }
            }
        }
        val exportBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output -> output.write(viewModel.exportBackup().toByteArray(Charsets.UTF_8)) }
                    ?: error("无法创建备份文件。")
            }.onFailure { error -> scope.launch { snackbarHostState.showSnackbar("备份导出失败：${error.message}") } }
        }
        val importBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 4 * 1024 * 1024) { "备份文件不能超过 4 MB。" }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                } ?: error("无法读取备份文件。")
                val imported = viewModel.importBackup(bytes.toString(Charsets.UTF_8))
                if (imported) scope.launch { snackbarHostState.showSnackbar("备份导入成功。") }
            }.onFailure { error -> scope.launch { snackbarHostState.showSnackbar("备份导入失败：${error.message}") } }
        }

        LaunchedEffect(state.error) {
            state.error?.let { message ->
                snackbarHostState.showSnackbar(message)
                viewModel.clearError()
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(38.dp),
                                shape = RoundedCornerShape(13.dp),
                                color = Brand
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Lumen AI", fontWeight = FontWeight.Bold)
                                Text("一个入口，连接你的模型", style = MaterialTheme.typography.labelSmall, color = Muted)
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::newChat) {
                            Icon(Icons.Default.Add, contentDescription = "新建对话")
                        }
                        IconButton(onClick = { showHistory = true }) {
                            Icon(Icons.Default.History, contentDescription = "对话记录")
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "模型服务设置")
                        }
                    }
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        AssistChip(
                            onClick = { providerMenuExpanded = true },
                            label = {
                                Text(
                                    state.selectedProvider?.let { "${it.name} · ${it.model}" } ?: "尚未配置模型",
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                        DropdownMenu(
                            expanded = providerMenuExpanded,
                            onDismissRequest = { providerMenuExpanded = false }
                        ) {
                            state.providers.forEach { provider ->
                                DropdownMenuItem(
                                    text = { Text("${provider.name} · ${provider.model}") },
                                    onClick = {
                                        viewModel.selectProvider(provider.id)
                                        providerMenuExpanded = false
                                    },
                                    leadingIcon = {
                                        if (provider.id == state.selectedProviderId) {
                                            Icon(Icons.Default.Check, contentDescription = null)
                                        }
                                    }
                                )
                            }
                            if (state.providers.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("添加模型服务") },
                                    onClick = {
                                        providerMenuExpanded = false
                                        showSettings = true
                                    }
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            TextButton(onClick = { skillMenuExpanded = true }) { Text("技能") }
                            DropdownMenu(expanded = skillMenuExpanded, onDismissRequest = { skillMenuExpanded = false }) {
                                listOf(
                                    "编程助手" to "你是一名资深软件工程师。请先分析需求和约束，再给出可运行、可维护且安全的实现；指出测试方法和边界条件。\\n\\n",
                                    "翻译助手" to "请准确翻译以下内容，保留原文语气、格式和专有名词；如有歧义，简要说明。\\n\\n",
                                    "写作助手" to "请作为专业编辑，优化下面内容的结构、逻辑、表达和可读性，不改变核心事实。\\n\\n",
                                    "学习导师" to "请作为耐心的学习导师，分步骤解释概念，给出例子，并指出常见误区。\\n\\n",
                                    "总结助手" to "请提炼下面内容的核心结论、关键依据、待办事项和不确定信息。\\n\\n"
                                ).forEach { (label, instruction) ->
                                    DropdownMenuItem(text = { Text(label) }, onClick = { draft = instruction + draft; skillMenuExpanded = false })
                                }
                            }
                        }
                        TextButton(onClick = { showAgent = true }) { Text("Agent") }
                        TextButton(onClick = { showMcp = true }) { Text("MCP") }
                        TextButton(onClick = { showSettings = true }) { Text("服务") }
                    }
                }

                val messages = state.activeChat?.messages.orEmpty()
                if (messages.isEmpty()) {
                    EmptyWelcome(
                        hasProvider = state.providers.isNotEmpty(),
                        onSuggestion = { draft = it },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    MessageList(messages = messages, modifier = Modifier.weight(1f))
                    if (!state.isSending && messages.lastOrNull()?.role == "assistant") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = viewModel::regenerateLast) { Icon(Icons.Default.Refresh, null); Text("重新生成") }
                            TextButton(onClick = viewModel::continueLast) { Icon(Icons.Default.PlayArrow, null); Text("继续回答") }
                            TextButton(onClick = { tts.speak(messages.last().content, TextToSpeech.QUEUE_FLUSH, null, "lumen-last-answer") }) { Icon(Icons.Default.VolumeUp, null); Text("朗读") }
                        }
                    }
                }

                ChatComposer(
                    value = draft,
                    onValueChange = { draft = it },
                    enabled = !state.isSending && state.selectedProvider != null,
                    isSending = state.isSending,
                    imageAttached = selectedImageUri != null,
                    fileAttached = selectedFileName,
                    webSearchEnabled = useWebSearch,
                    canUseWebSearch = state.webSearchApiKey.isNotBlank(),
                    onPickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onPickFile = { filePicker.launch(arrayOf("text/*", "application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) },
                    onVoiceInput = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "请开始说话")
                        }
                        runCatching { speechLauncher.launch(intent) }.onFailure { scope.launch { snackbarHostState.showSnackbar("当前设备没有可用的语音识别服务。") } }
                    },
                    onStop = viewModel::stopGeneration,
                    onRemoveImage = { selectedImageUri = null },
                    onRemoveFile = { selectedFileName = null; selectedFileText = null },
                    onWebSearchChange = { useWebSearch = it },
                    onSend = {
                        val outgoing = draft
                        draft = ""
                        focusManager.clearFocus()
                        viewModel.sendMessage(
                            rawText = outgoing,
                            imageUri = selectedImageUri?.toString(),
                            attachmentName = selectedFileName,
                            attachmentText = selectedFileText,
                            useWebSearch = useWebSearch
                        )
                        selectedImageUri = null
                        selectedFileName = null
                        selectedFileText = null
                        useWebSearch = false
                    }
                )
            }
        }

        if (showSettings) {
            ProviderSettingsSheet(
                state = state,
                onDismiss = { showSettings = false },
                onSelect = viewModel::selectProvider,
                onSave = viewModel::saveProvider,
                onDiscoverModels = viewModel::discoverModels,
                onDelete = viewModel::deleteProvider,
                onSaveSearchKey = viewModel::saveWebSearchApiKey,
                onExportBackup = { exportBackupPicker.launch("lumen-ai-backup.json") },
                onImportBackup = { importBackupPicker.launch(arrayOf("application/json", "text/json", "text/plain")) }
            )
        }
        if (showHistory) {
            HistorySheet(
                chats = state.chats,
                activeId = state.selectedChatId,
                onDismiss = { showHistory = false },
                onNewChat = {
                    viewModel.newChat()
                    showHistory = false
                },
                onSelect = {
                    viewModel.selectChat(it)
                    showHistory = false
                },
                onDelete = viewModel::deleteChat
            )
        }
        if (showAgent) {
            AgentWorkspaceDialog(
                provider = state.selectedProvider,
                onDismiss = { showAgent = false },
                onInsertResult = { result -> draft = (draft + "\n\n[Agent 执行结果]\n" + result).trim() }
            )
        }
        if (showMcp) {
            McpToolsDialog(
                onDismiss = { showMcp = false },
                onInsertResult = { result -> draft = (draft + "\n\n[MCP 工具结果]\n" + result).trim() }
            )
        }
    }
}

@Composable
private fun EmptyWelcome(
    hasProvider: Boolean,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("让想法开始发光。", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(8.dp))
        Text(
            if (hasProvider) "选择一个模型，开始你的下一段对话。" else "先添加一个模型服务，再开始对话。你可以使用自己的 API 地址和模型名称。",
            style = MaterialTheme.typography.bodyLarge,
            color = Muted
        )
        Spacer(Modifier.height(26.dp))
        Text("试试这样提问", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        val suggestions = listOf(
            "解释一个概念" to "请用简单的语言和一个生活例子，解释什么是机器学习。",
            "帮我梳理思路" to "帮我把一个新软件项目拆解成清晰的开发步骤。",
            "检查一段代码" to "请给我一份检查代码质量和常见错误的清单。",
            "练习英语表达" to "请和我进行一段日常英语对话，并温和地纠正语法。"
        )
        suggestions.forEach { (title, prompt) ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clickable { onSuggestion(prompt) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(title, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(prompt, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun MessageList(messages: List<ChatMessage>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(messages, key = { it.id }) { message ->
            MessageBubble(message)
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 340.dp),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shadowElevation = if (isUser) 0.dp else 1.dp
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    if (isUser) "你" else "Lumen",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color.White.copy(alpha = 0.75f) else Muted,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                if (!isUser && message.content.isBlank()) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    if (message.imageUri != null || !message.attachmentName.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (message.imageUri != null) Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            if (!message.attachmentName.isNullOrBlank()) Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                listOfNotNull(if (message.imageUri != null) "图片" else null, message.attachmentName).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) Color.White.copy(alpha = 0.85f) else Muted
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (message.content.isNotBlank()) {
                        SelectionContainer {
                            if (isUser) {
                                Text(message.content, color = Color.White, style = MaterialTheme.typography.bodyLarge)
                            } else {
                                MarkdownMessage(message.content)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownMessage(content: String) {
    val lines = remember(content) { content.lines() }
    val bodyColor = MaterialTheme.colorScheme.onSurface
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            if (line.trimStart().startsWith("```")) {
                val language = line.trim().removePrefix("```").trim()
                index++
                val code = StringBuilder()
                while (index < lines.size && !lines[index].trimStart().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[index])
                    index++
                }
                if (index < lines.size) index++
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp)) {
                        if (language.isNotBlank()) {
                            Text(language, style = MaterialTheme.typography.labelSmall, color = Muted)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            highlightCode(code.toString(), language),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        )
                    }
                }
            } else {
                when {
                    line.isBlank() -> Spacer(Modifier.height(3.dp))
                    line.startsWith("### ") -> Text(inlineMarkdown(line.removePrefix("### ")), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = bodyColor)
                    line.startsWith("## ") -> Text(inlineMarkdown(line.removePrefix("## ")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = bodyColor)
                    line.startsWith("# ") -> Text(inlineMarkdown(line.removePrefix("# ")), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = bodyColor)
                    line.startsWith("> ") -> Text(inlineMarkdown(line.removePrefix("> ")), style = MaterialTheme.typography.bodyMedium, color = Muted)
                    line.startsWith("- ") || line.startsWith("* ") -> Text(inlineMarkdown("•  " + line.drop(2)), style = MaterialTheme.typography.bodyLarge, color = bodyColor)
                    Regex("^\\d+\\. ").containsMatchIn(line) -> Text(inlineMarkdown(line), style = MaterialTheme.typography.bodyLarge, color = bodyColor)
                    else -> Text(inlineMarkdown(line), style = MaterialTheme.typography.bodyLarge, color = bodyColor)
                }
                index++
            }
        }
    }
}

private fun inlineMarkdown(value: String) = buildAnnotatedString {
    val pattern = Regex("\\*\\*.+?\\*\\*|`[^`]+`|\\*[^*]+\\*")
    var cursor = 0
    pattern.findAll(value).forEach { match ->
        append(value.substring(cursor, match.range.first))
        val token = match.value
        when {
            token.startsWith("**") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(token.removePrefix("**").removeSuffix("**")) }
            token.startsWith("`") -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(token.removePrefix("`").removeSuffix("`")) }
            else -> withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(token.removePrefix("*").removeSuffix("*")) }
        }
        cursor = match.range.last + 1
    }
    if (cursor < value.length) append(value.substring(cursor))
}

@Composable
private fun ChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    isSending: Boolean,
    imageAttached: Boolean,
    fileAttached: String?,
    webSearchEnabled: Boolean,
    canUseWebSearch: Boolean,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onVoiceInput: () -> Unit,
    onStop: () -> Unit,
    onRemoveImage: () -> Unit,
    onRemoveFile: () -> Unit,
    onWebSearchChange: (Boolean) -> Unit,
    onSend: () -> Unit
) {
    val canSend = enabled && (value.isNotBlank() || imageAttached || fileAttached != null)
    Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            if (imageAttached || fileAttached != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 7.dp)) {
                    if (imageAttached) AssistChip(onClick = onRemoveImage, label = { Text("已添加图片 · 移除") }, leadingIcon = { Icon(Icons.Default.Image, null) })
                    if (fileAttached != null) AssistChip(onClick = onRemoveFile, label = { Text("${fileAttached.take(18)} · 移除") }, leadingIcon = { Icon(Icons.Default.AttachFile, null) })
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onPickImage, enabled = !isSending) {
                    Icon(Icons.Default.Image, contentDescription = "选择图片", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onPickFile, enabled = !isSending) {
                    Icon(Icons.Default.AttachFile, contentDescription = "添加文件", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onVoiceInput, enabled = !isSending) {
                    Icon(Icons.Default.Mic, contentDescription = "语音输入", tint = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp, max = 150.dp),
                    placeholder = { Text("给 Lumen 发消息…") },
                    shape = RoundedCornerShape(22.dp),
                    maxLines = 5,
                    enabled = !isSending
                )
                Surface(
                    color = if (isSending) MaterialTheme.colorScheme.error else if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape
                ) {
                    IconButton(onClick = if (isSending) onStop else onSend, enabled = isSending || canSend) {
                        Icon(if (isSending) Icons.Default.Stop else Icons.Default.Send, contentDescription = if (isSending) "停止生成" else "发送消息", tint = if (isSending || canSend) Color.White else Muted)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = webSearchEnabled,
                    onClick = { if (canUseWebSearch) onWebSearchChange(!webSearchEnabled) },
                    enabled = canUseWebSearch && !isSending,
                    label = { Text(if (webSearchEnabled) "联网搜索已开启" else "联网搜索") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (isSending) "正在生成 · 点击停止可中断" else if (!canUseWebSearch) "可语音输入 · 搜索需配置 API Key" else "请勿发送密码或验证码等敏感信息。",
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted
                )
            }
        }
    }
}

@Composable
private fun highlightCode(code: String, language: String) = buildAnnotatedString {
    val keywords = when (language.lowercase()) {
        "kotlin", "java" -> setOf("fun", "val", "var", "class", "object", "return", "if", "else", "when", "for", "while", "suspend", "import", "package", "public", "private", "new", "static", "void")
        "python", "py" -> setOf("def", "class", "return", "if", "elif", "else", "for", "while", "import", "from", "as", "True", "False", "None", "async", "await")
        "javascript", "js", "typescript", "ts" -> setOf("const", "let", "var", "function", "return", "if", "else", "class", "new", "async", "await", "import", "export", "default")
        else -> setOf("true", "false", "null", "SELECT", "FROM", "WHERE", "CREATE", "TABLE", "INSERT", "UPDATE", "DELETE")
    }
    val regex = Regex("//.*|#.*|\\b[A-Za-z_][A-Za-z0-9_]*\\b|\"[^\"]*\"|'[^']*'|\\b\\d+(?:\\.\\d+)?\\b")
    var cursor = 0
    regex.findAll(code).forEach { match ->
        append(code.substring(cursor, match.range.first))
        val token = match.value
        val color = when {
            token.startsWith("//") || token.startsWith("#") -> Color(0xFF7B8794)
            token.startsWith("\"") || token.startsWith("'") -> Color(0xFF2E8B57)
            token.firstOrNull()?.isDigit() == true -> Color(0xFFB36B00)
            token in keywords -> Color(0xFF7656C9)
            else -> MaterialTheme.colorScheme.onSurface
        }
        pushStyle(SpanStyle(color = color, fontWeight = if (token in keywords) FontWeight.SemiBold else FontWeight.Normal))
        append(token)
        pop()
        cursor = match.range.last + 1
    }
    append(code.substring(cursor))
}

private data class AgentApprovalRequest(
    val descriptor: AgentToolDescriptor,
    val call: AgentToolCall,
    val completion: CompletableDeferred<Boolean>
)

@Composable
private fun AgentWorkspaceDialog(provider: ProviderConfig?, onDismiss: () -> Unit, onInsertResult: (String) -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val mcp = remember { McpClient() }
    val adapter = remember { ProviderAgentAdapter() }
    var endpoint by remember { mutableStateOf("https://") }
    var token by remember { mutableStateOf("") }
    var task by remember { mutableStateOf("") }
    var tools by remember { mutableStateOf<List<McpClient.McpTool>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("连接 MCP 服务后，Agent 才能使用远程工具。") }
    var output by remember { mutableStateOf("") }
    var approval by remember { mutableStateOf<AgentApprovalRequest?>(null) }
    var agentJob by remember { mutableStateOf<Job?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy && approval == null) onDismiss() },
        title = { Text("Lumen AI Agent 工作台") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(provider?.let { "当前模型：${it.name} · ${it.model}" } ?: "请先配置并选择模型服务。", style = MaterialTheme.typography.bodySmall, color = Muted)
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("MCP HTTPS Endpoint") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Bearer Token（仅本次使用）") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && endpoint.startsWith("https://"), onClick = {
                    busy = true; status = "正在连接 MCP 并读取工具…"
                    scope.launch {
                        runCatching { mcp.listTools(endpoint.trim(), token) }
                            .onSuccess { tools = it; status = "已发现 ${it.size} 个工具。请检查工具名称和描述。" }
                            .onFailure { status = "连接失败：${it.message}" }
                        busy = false
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("连接 / 刷新 MCP 工具") }
                if (tools.isNotEmpty()) {
                    Text("可用工具（${tools.size}）", fontWeight = FontWeight.SemiBold)
                    tools.forEach { tool ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(9.dp)) {
                                Text(tool.name, fontWeight = FontWeight.SemiBold)
                                Text(tool.description.ifBlank { "无描述" }, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                OutlinedTextField(value = task, onValueChange = { task = it }, modifier = Modifier.fillMaxWidth(), minLines = 3, label = { Text("告诉 Agent 需要完成什么任务") })
                Button(enabled = !busy && provider != null && task.isNotBlank() && tools.isNotEmpty(), onClick = {
                    val selected = provider ?: return@Button
                    busy = true; output = ""; status = "Agent 正在规划任务…"
                    agentJob = scope.launch {
                        try {
                        val registered = tools.distinctBy { it.name }.map { tool ->
                            val key = (tool.name + " " + tool.description).lowercase()
                            val risk = when {
                                listOf("delete", "remove", "drop", "destroy", "清空", "删除", "销毁").any { it in key } -> ToolRisk.DESTRUCTIVE
                                listOf("write", "create", "update", "send", "post", "put", "修改", "写入", "发送", "创建").any { it in key } -> ToolRisk.EXTERNAL_WRITE
                                listOf("read", "list", "get", "search", "fetch", "query", "读取", "查询", "搜索", "获取", "列表").any { it in key } -> ToolRisk.READ_ONLY
                                else -> ToolRisk.EXTERNAL_WRITE
                            }
                            val descriptor = AgentToolDescriptor(tool.name, tool.description, tool.inputSchema.toString(), risk)
                            RegisteredAgentTool(descriptor, AgentToolHandler { args -> mcp.callTool(endpoint.trim(), token, tool.name, args) })
                        }
                        val runtime = AgentRuntime(registered, maxRounds = 6, maxToolCallsPerRound = 3, maxToolOutputChars = 8000)
                        runCatching {
                            runtime.run(task.trim(),
                                model = com.example.lumenai.agent.AgentModel { context, descriptors -> adapter.nextTurn(selected, context, descriptors) },
                                approval = AgentApproval { descriptor, call ->
                                    val deferred = CompletableDeferred<Boolean>()
                                    approval = AgentApprovalRequest(descriptor, call, deferred)
                                    deferred.await().also { approval = null }
                                },
                                onProgress = { progress -> status = progress.message }
                            )
                        }.onSuccess { result ->
                            output = result.finalText.ifBlank { "Agent 未生成最终文本。" }
                            if (result.stoppedReason != null) output += "\n\n执行状态：${result.stoppedReason}"
                            status = "任务执行结束（${result.rounds} 轮）。"
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            status = "执行失败：${error.message ?: "未知错误"}"
                        }
                        } finally {
                            approval?.completion?.cancel()
                            approval = null
                            busy = false
                            agentJob = null
                        }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Agent 执行中…" else "开始 Agent 任务") }
                if (busy) TextButton(onClick = { agentJob?.cancel() }) { Text("停止 Agent") }
                Text(status, style = MaterialTheme.typography.bodySmall, color = Muted)
                if (output.isNotBlank()) SelectionContainer { Text(output, style = MaterialTheme.typography.bodySmall) }
                Text("权限策略：只读工具可自动执行；写入和删除类工具逐次请求确认。无法明确分类的工具按写入操作处理。", style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        },
        confirmButton = { TextButton(enabled = !busy && output.isNotBlank(), onClick = { onInsertResult(output); onDismiss() }) { Text("插入结果并关闭") } },
        dismissButton = { TextButton(enabled = !busy && approval == null, onClick = onDismiss) { Text("关闭") } }
    )

    approval?.let { pending ->
        AlertDialog(
            onDismissRequest = { pending.completion.complete(false); approval = null },
            title = { Text(if (pending.descriptor.risk == ToolRisk.DESTRUCTIVE) "确认高风险操作" else "确认外部写入操作") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("工具：${pending.descriptor.name}", fontWeight = FontWeight.SemiBold)
                    Text("参数：", fontWeight = FontWeight.SemiBold)
                    SelectionContainer { Text(pending.call.argumentsJson.take(3000), style = MaterialTheme.typography.bodySmall) }
                    Text("只有在确认工具来源和参数后才批准。拒绝后 Agent 不会执行该调用。", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { pending.completion.complete(true); approval = null }) { Text("批准本次调用") } },
            dismissButton = { TextButton(onClick = { pending.completion.complete(false); approval = null }) { Text("拒绝") } }
        )
    }
}

@Composable
private fun McpToolsDialog(onDismiss: () -> Unit, onInsertResult: (String) -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val client = remember { McpClient() }
    var endpoint by remember { mutableStateOf("https://") }
    var token by remember { mutableStateOf("") }
    var tools by remember { mutableStateOf<List<McpClient.McpTool>>(emptyList()) }
    var selectedTool by remember { mutableStateOf<McpClient.McpTool?>(null) }
    var args by remember { mutableStateOf("{}") }
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MCP 工具连接") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("连接支持 MCP Streamable HTTP 的远程服务。仅填写可信 HTTPS 地址；访问令牌只用于本次连接，不会保存。", style = MaterialTheme.typography.bodySmall, color = Muted)
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("MCP HTTPS Endpoint") }, singleLine = true)
                OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Bearer Token（可选）") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                Button(enabled = !busy && endpoint.startsWith("https://"), onClick = {
                    busy = true; result = "正在连接并读取工具…"
                    scope.launch { runCatching { client.listTools(endpoint.trim(), token) }
                        .onSuccess { tools = it; result = "发现 ${it.size} 个工具。" }
                        .onFailure { result = "连接失败：${it.message}" }
                        .also { busy = false } }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "处理中…" else "连接并获取工具") }
                tools.forEach { tool ->
                    Card(modifier = Modifier.fillMaxWidth().clickable { selectedTool = tool }, colors = CardDefaults.cardColors(containerColor = if (selectedTool?.name == tool.name) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(tool.name, fontWeight = FontWeight.SemiBold)
                            if (tool.description.isNotBlank()) Text(tool.description, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                selectedTool?.let { tool ->
                    Text("调用参数（JSON）· ${tool.name}", fontWeight = FontWeight.SemiBold)
                    Text(tool.inputSchema.toString(2).take(1600), style = MaterialTheme.typography.labelSmall, color = Muted)
                    OutlinedTextField(value = args, onValueChange = { args = it }, modifier = Modifier.fillMaxWidth(), minLines = 3, label = { Text("arguments") })
                    TextButton(enabled = !busy, onClick = {
                        busy = true; result = "正在调用工具…"
                        scope.launch { runCatching { client.callTool(endpoint.trim(), token, tool.name, args) }
                            .onSuccess { result = it }
                            .onFailure { result = "调用失败：${it.message}" }
                            .also { busy = false } }
                    }) { Text("执行工具") }
                }
                if (result.isNotBlank()) SelectionContainer { Text(result, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = { if (result.isNotBlank()) onInsertResult(result); onDismiss() }) { Text("插入结果并关闭") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderSettingsSheet(
    state: AppUiState,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onSave: (ProviderConfig) -> Boolean,
    onDiscoverModels: suspend (ProviderConfig) -> List<String>,
    onDelete: (String) -> Unit,
    onSaveSearchKey: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    var editing by remember { mutableStateOf<ProviderConfig?>(null) }
    var searchKey by remember(state.webSearchApiKey) { mutableStateOf(state.webSearchApiKey) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("模型服务", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("支持 OpenAI 兼容、Gemini 原生和 Claude 原生流式接口。", color = Muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))

            if (state.providers.isEmpty()) {
                Text("还没有配置服务。", color = Muted, modifier = Modifier.padding(vertical = 10.dp))
            }
            state.providers.forEach { provider ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(provider.name, fontWeight = FontWeight.SemiBold)
                            Text("${ProviderProtocol.fromId(provider.protocol).displayName} · ${provider.model}", style = MaterialTheme.typography.bodySmall, color = Muted)
                            if (provider.id == state.selectedProviderId) {
                                Text("当前使用", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        TextButton(onClick = { onSelect(provider.id) }) { Text("选择") }
                        TextButton(onClick = { editing = provider }) { Text("编辑") }
                        IconButton(onClick = { onDelete(provider.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "删除服务", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { editing = ProviderConfig() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("添加模型服务")
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text("联网搜索", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("使用 Brave Search API 为模型检索网页资料；搜索结果会作为参考上下文发送给当前模型。", color = Muted, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                value = searchKey,
                onValueChange = { searchKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Brave Search API Key") },
                placeholder = { Text(if (state.webSearchApiKey.isNotBlank()) "已保存；输入新 Key 可替换" else "输入搜索 API Key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true
            )
            Button(onClick = { onSaveSearchKey(searchKey) }, modifier = Modifier.fillMaxWidth()) { Text("保存搜索配置") }

            Spacer(Modifier.height(22.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text("数据备份", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("备份包含服务配置和聊天记录，不包含任何 API Key；导入时会保留本机已有密钥。图片文件不会打包进备份。", color = Muted, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onExportBackup, modifier = Modifier.weight(1f)) { Text("导出备份") }
                TextButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) { Text("导入备份") }
            }
        }
    }

    editing?.let { provider ->
        ProviderEditorDialog(
            provider = provider,
            onDismiss = { editing = null },
            onSave = { changed ->
                val saved = onSave(changed)
                if (saved) editing = null
                saved
            },
            onDiscoverModels = onDiscoverModels
        )
    }
}

@Composable
private fun ProviderEditorDialog(
    provider: ProviderConfig,
    onDismiss: () -> Unit,
    onSave: (ProviderConfig) -> Boolean,
    onDiscoverModels: suspend (ProviderConfig) -> List<String>
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var discoveryStatus by remember(provider.id) { mutableStateOf("") }
    var discoveredModels by remember(provider.id) { mutableStateOf<List<String>>(emptyList()) }
    var name by remember(provider.id) { mutableStateOf(provider.name) }
    var baseUrl by remember(provider.id) { mutableStateOf(provider.baseUrl) }
    var model by remember(provider.id) { mutableStateOf(provider.model) }
    var protocol by remember(provider.id) { mutableStateOf(ProviderProtocol.fromId(provider.protocol)) }
    var protocolMenuExpanded by remember(provider.id) { mutableStateOf(false) }
    var keyInput by remember(provider.id) { mutableStateOf("") }
    var localError by remember(provider.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (provider.model.isBlank() && provider.name == "自定义服务") "添加服务" else "编辑服务") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("服务名称") }, singleLine = true)
                Box {
                    TextButton(onClick = { protocolMenuExpanded = true }) { Text("接口协议：${protocol.displayName}  ▾") }
                    DropdownMenu(expanded = protocolMenuExpanded, onDismissRequest = { protocolMenuExpanded = false }) {
                        ProviderProtocol.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(option.displayName) }, onClick = {
                                protocol = option
                                baseUrl = when (option) {
                                    ProviderProtocol.OPENAI -> if (baseUrl == "https://generativelanguage.googleapis.com/v1beta" || baseUrl == "https://api.anthropic.com/v1") "https://api.openai.com/v1" else baseUrl
                                    ProviderProtocol.GEMINI -> if (baseUrl == "https://api.openai.com/v1" || baseUrl == "https://api.anthropic.com/v1") "https://generativelanguage.googleapis.com/v1beta" else baseUrl
                                    ProviderProtocol.ANTHROPIC -> if (baseUrl == "https://api.openai.com/v1" || baseUrl == "https://generativelanguage.googleapis.com/v1beta") "https://api.anthropic.com/v1" else baseUrl
                                }
                                protocolMenuExpanded = false
                            })
                        }
                    }
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("API Base URL") },
                    placeholder = { Text("https://api.example.com/v1") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("模型名称") }, singleLine = true)
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text(if (protocol == ProviderProtocol.OPENAI) "API Key（可选）" else "API Key（必填）") },
                    placeholder = { Text(if (provider.apiKey.isNotBlank()) "已保存；留空则保留原 Key" else "输入 API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true
                )
                OutlinedButton(onClick = {
                    discoveryStatus = "正在测试连接并获取模型列表…"
                    scope.launch {
                        val candidate = provider.copy(name = name, protocol = protocol.id, baseUrl = baseUrl, model = model, apiKey = keyInput.ifBlank { provider.apiKey })
                        runCatching { onDiscoverModels(candidate) }
                            .onSuccess { models ->
                                discoveredModels = models
                                discoveryStatus = if (models.isEmpty()) "连接成功，但服务未返回模型列表。" else "连接成功，找到 ${models.size} 个模型。"
                            }
                            .onFailure { discoveryStatus = "连接失败：${it.message ?: "未知错误"}" }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("测试连接 / 获取模型列表") }
                if (discoveredModels.isNotEmpty()) {
                    Text("点击模型名称可填入模型 ID：", style = MaterialTheme.typography.labelMedium)
                    Column(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
                        discoveredModels.take(40).forEach { modelId ->
                            TextButton(onClick = { model = modelId }, modifier = Modifier.fillMaxWidth()) { Text(modelId) }
                        }
                    }
                }
                if (discoveryStatus.isNotBlank()) Text(discoveryStatus, color = if (discoveryStatus.startsWith("连接失败")) MaterialTheme.colorScheme.error else Muted, style = MaterialTheme.typography.bodySmall)
                Text(
                    when (protocol) {
                        ProviderProtocol.OPENAI -> "请求地址会自动追加 /chat/completions；支持常见 OpenAI 兼容服务。"
                        ProviderProtocol.GEMINI -> "默认地址：https://generativelanguage.googleapis.com/v1beta；使用 streamGenerateContent。"
                        ProviderProtocol.ANTHROPIC -> "默认地址：https://api.anthropic.com/v1；使用 Messages API 流式接口。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                localError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val changed = provider.copy(
                    name = name,
                    protocol = protocol.id,
                    baseUrl = baseUrl,
                    model = model,
                    apiKey = if (keyInput.isBlank()) provider.apiKey else keyInput.trim()
                )
                if (!onSave(changed)) localError = "请检查服务名称、模型名称和 HTTPS 地址。"
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(
    chats: List<ChatSession>,
    activeId: String?,
    onDismiss: () -> Unit,
    onNewChat: () -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("对话记录", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onNewChat, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("新建对话")
            }
            Spacer(Modifier.height(12.dp))
            if (chats.isEmpty()) {
                Text("还没有对话记录。", color = Muted, modifier = Modifier.padding(vertical = 20.dp))
            } else {
                chats.sortedByDescending { it.updatedAt }.forEach { chat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(chat.id) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = if (chat.id == activeId) Brand else Muted)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(chat.title, maxLines = 1, fontWeight = if (chat.id == activeId) FontWeight.Bold else FontWeight.Normal)
                            Text("${chat.messages.size} 条消息", style = MaterialTheme.typography.labelSmall, color = Muted)
                        }
                        IconButton(onClick = { onDelete(chat.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "删除对话", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }
}
