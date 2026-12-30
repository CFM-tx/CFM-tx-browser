package com.cfm.tx.browser.ui

import android.content.Intent
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.api.AiError
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import com.cfm.tx.browser.web.pageText
import com.cfm.tx.browser.web.selectedText
import kotlinx.coroutines.launch

private const val SYSTEM_SUMMARY =
    "你是网页阅读助手。根据用户给的网页正文，用中文输出要点式摘要：最多 6 条，每条一行、以「- 」开头、一句话说清，" +
        "不要客套话、不要复述标题、不要编造正文里没有的信息。如果正文明显是代码仓库页面，就按「项目用途/技术栈/怎么用」组织。"

private const val SYSTEM_TRANSLATE =
    "你是翻译。把用户给的网页正文翻译成中文；如果原文已经是中文，就翻译成英文。" +
        "保留段落分隔，不要加解释、不要加前缀。代码块和命令保持原样不翻译。"

private const val SYSTEM_CODE =
    "你是资深工程师。解释用户给的代码：它做什么、关键实现点、可能的问题或坑。用中文，条目清晰，不要长篇大论。"

@Composable
fun AiScreen(
    web: WebView?,
    title: String,
    url: String,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val settings = app.ai
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var pageText by remember { mutableStateOf("") }
    var extracting by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var question by remember { mutableStateOf("") }

    LaunchedEffect(web) {
        extracting = true
        pageText = web?.pageText(12000).orEmpty()
        extracting = false
    }

    fun run(system: String, user: String) {
        if (loading) return
        if (user.isBlank()) {
            error = "这一页没取到正文，换个页面再试"
            return
        }
        loading = true
        error = null
        keyboard?.hide()
        scope.launch {
            try {
                result = app.aiClient.ask(system, user)
            } catch (e: AiError) {
                error = e.message
            } catch (e: Exception) {
                error = e.message ?: "调用失败"
            } finally {
                loading = false
            }
        }
    }

    fun contextBlock() = buildString {
        appendLine("标题：${title.ifBlank { "(无)" }}")
        appendLine("网址：$url")
        appendLine("正文：")
        append(pageText)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        TopBar(
            title = "AI 助手",
            subtitle = if (settings.configured) settings.model.value else "未配置模型",
            onBack = onBack,
            trailing = {
                if (result.isNotBlank()) {
                    CircleIconButton(Icons.Outlined.ContentCopy, {
                        clipboard.setText(AnnotatedString(result))
                    }, "复制结果")
                    Spacer(Modifier.width(8.dp))
                    CircleIconButton(Icons.Outlined.Share, {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, result)
                        ctx.startActivity(Intent.createChooser(send, "分享"))
                    }, "分享结果")
                }
            },
        )

        if (!settings.configured) {
            Box(Modifier.padding(20.dp)) {
                GlassCard {
                    Column(Modifier.padding(16.dp)) {
                        Text("接入一个大模型才能用", style = T.h3)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "支持任意 OpenAI 兼容接口：SCNet、官方接口、自建中转、局域网 Ollama 都行。" +
                                "密钥用 Android Keystore 加密后存本机，不写日志、不上传。",
                            style = T.sub.copy(color = C.text2),
                        )
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton("去设置里填", onClick = onOpenSettings)
                    }
                }
            }
            return@Column
        }

        // 快捷动作
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AiAction("总结本页", Icons.Outlined.Summarize) {
                run(SYSTEM_SUMMARY, contextBlock())
            }
            AiAction("翻译", Icons.Outlined.Language) {
                scope.launch {
                    val sel = web?.selectedText().orEmpty()
                    run(SYSTEM_TRANSLATE, "以下是要翻译的内容：\n" + sel.ifBlank { pageText })
                }
            }
            AiAction("解释代码", Icons.Outlined.Terminal) {
                scope.launch {
                    val sel = web?.selectedText().orEmpty()
                    run(SYSTEM_CODE, "以下是要解释的代码/正文：\n" + sel.ifBlank { pageText })
                }
            }
        }

        // 结果区
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .glass(radius = 18.dp, fill = C.glassSoft)
                .padding(14.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            when {
                extracting -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LoadingDots()
                        Spacer(Modifier.width(8.dp))
                        Text("正在读取页面正文…", style = T.sub.copy(color = C.text3))
                    }
                }

                loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LoadingDots()
                        Spacer(Modifier.width(8.dp))
                        Text("模型思考中…", style = T.sub.copy(color = C.text3))
                    }
                }

                error != null -> {
                    ErrorCard(
                        message = error!!,
                        onRetry = { error = null },
                    )
                }

                result.isNotBlank() -> Markdown(result)

                else -> {
                    Text(
                        "点上面的按钮，或者直接在下面问这一页的内容。\n" +
                            "正文抓到了 ${pageText.length} 个字${if (pageText.isBlank()) "（没抓到，可能页面还没渲染完）" else ""}。",
                        style = T.sub.copy(color = C.text3, lineHeight = 20.sp),
                    )
                }
            }
        }

        // 提问
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .glass(radius = 22.dp, fill = C.glassSoft)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = question,
                    onValueChange = { question = it },
                    singleLine = true,
                    textStyle = T.sub.copy(color = C.text),
                    cursorBrush = SolidColor(C.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        val q = question.trim()
                        if (q.isNotEmpty()) {
                            run("你是网页阅读助手。只根据用户给的网页内容回答，回答不出来就说不知道，用中文。",
                                contextBlock() + "\n\n问题：$q")
                            question = ""
                        }
                    }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (question.isEmpty()) {
                                Text("问这一页……", style = T.sub.copy(color = C.text3))
                            }
                            inner()
                        }
                    },
                )
                if (question.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Close,
                        "清空",
                        tint = C.text3,
                        modifier = Modifier.size(15.dp).press { question = "" },
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Outlined.Send, {
                val q = question.trim()
                if (q.isNotEmpty()) {
                    run(
                        "你是网页阅读助手。只根据用户给的网页内容回答，回答不出来就说不知道，用中文。",
                        contextBlock() + "\n\n问题：$q",
                    )
                    question = ""
                }
            }, "发送")
            Spacer(Modifier.width(6.dp))
            CircleIconButton(Icons.Outlined.Refresh, {
                scope.launch {
                    extracting = true
                    pageText = web?.pageText(12000).orEmpty()
                    extracting = false
                }
            }, "重新读取页面")
        }
    }
}

@Composable
private fun AiAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .height(36.dp)
            .glass(radius = 18.dp, fill = C.glassSoft)
            .press(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = C.accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = T.sub.copy(color = C.text))
    }
}
