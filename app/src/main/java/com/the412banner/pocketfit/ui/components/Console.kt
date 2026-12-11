package com.the412banner.pocketfit.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.the412banner.pocketfit.ui.theme.LocalExtra
import com.the412banner.pocketfit.ui.theme.Mono
import kotlinx.coroutines.launch

/** Kind of a console line, used for colour. */
enum class Kind { NORMAL, CMD, HEADER, OK, WARN, ERROR }

/** Classifies an output line for colour. */
fun classify(text: String): Kind {
    val t = text.trimStart()
    return when {
        t.startsWith("=====") || t.startsWith("== ") -> Kind.HEADER
        t.startsWith("FAIL") || t.startsWith("ERROR") || t.startsWith("!") -> Kind.ERROR
        t.startsWith("pass") || t.startsWith("PASS") || t.startsWith("OK") || t.startsWith("Done") || t.startsWith("- Done") -> Kind.OK
        t.startsWith("WARN") -> Kind.WARN
        t.startsWith("$ ") -> Kind.CMD
        else -> Kind.NORMAL
    }
}

@Composable
fun LiveDot(live: Boolean) {
    val x = LocalExtra.current
    val t = rememberInfiniteTransition(label = "live")
    val a by t.animateFloat(1f, 0.25f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    Box(Modifier.size(8.dp).clip(CircleShape).background(if (live) x.ok else x.consoleDim).alpha(if (live) a else 1f))
}

/**
 * Terminal-style list of [lines]. Follows new lines while the view is at the bottom; scrolling up
 * stops following and shows a "Latest" button. [success] adds a result line at the bottom.
 */
@Composable
fun Console(
    lines: List<String>,
    title: String,
    modifier: Modifier = Modifier,
    height: Dp? = 260.dp,
    live: Boolean = false,
    success: Boolean? = null,
    emptyText: String = "Output shows here while a tool runs",
    onClear: (() -> Unit)? = null,
) {
    val x = LocalExtra.current
    val clipboard = LocalClipboardManager.current
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var follow by remember { mutableStateOf(true) }
    val atEnd by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount == 0 || last >= info.totalItemsCount - 1
        }
    }
    LaunchedEffect(atEnd, state.isScrollInProgress) { if (state.isScrollInProgress) follow = atEnd }
    LaunchedEffect(lines.size, follow) { if (follow && lines.isNotEmpty()) state.scrollToItem(lines.size - 1) }

    Surface(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = x.console,
        border = BorderStroke(1.dp, Color(0xFF1F262D)),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().background(x.consoleHead).padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveDot(live)
                Spacer(Modifier.width(8.dp))
                Text(title, color = x.cHead, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("${lines.size}", color = x.consoleDim, fontFamily = Mono, fontSize = 11.sp)
                HeadButton(Icons.Rounded.ContentCopy, "Copy") { clipboard.setText(AnnotatedString(lines.joinToString("\n"))) }
                if (onClear != null && lines.isNotEmpty() && !live) HeadButton(Icons.Rounded.Delete, "Clear", onClear)
                else Spacer(Modifier.size(36.dp))
            }
            Box(if (height != null) Modifier.fillMaxWidth().height(height) else Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    items(count = lines.size, key = { it }) { i -> ConsoleRow(lines[i]) }
                }
                if (lines.isEmpty()) Text(emptyText, color = x.consoleDim, fontSize = 12.5.sp, modifier = Modifier.align(Alignment.Center).padding(16.dp))
                JumpButton(!follow && lines.isNotEmpty(), Modifier.align(Alignment.BottomEnd).padding(12.dp)) {
                    scope.launch { state.animateScrollToItem(maxOf(0, lines.size - 1)); follow = true }
                }
            }
            if (success != null && !live) {
                Row(
                    Modifier.fillMaxWidth().background(x.consoleHead).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (success) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null, Modifier.size(16.dp), tint = if (success) x.cOk else x.cErr)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (success) "Completed" else "Finished with errors",
                        color = if (success) x.cOk else x.cErr, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeadButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val x = LocalExtra.current
    IconButton(onClick, Modifier.size(36.dp)) { Icon(icon, desc, Modifier.size(18.dp), tint = x.consoleDim) }
}

@Composable
private fun ConsoleRow(line: String) {
    val x = LocalExtra.current
    val kind = classify(line)
    val color = when (kind) {
        Kind.OK -> x.cOk; Kind.ERROR -> x.cErr; Kind.WARN -> x.cWarn; Kind.CMD -> x.cCmd; Kind.HEADER -> x.cHead
        Kind.NORMAL -> x.consoleOn
    }
    Text(
        line, color = color, fontFamily = Mono, fontSize = 11.5.sp, lineHeight = 17.sp,
        fontWeight = if (kind == Kind.HEADER) FontWeight.SemiBold else FontWeight.Normal,
    )
}

/** "Latest" button; its own function so AnimatedVisibility is not called inside a layout scope. */
@Composable
private fun JumpButton(visible: Boolean, modifier: Modifier, onClick: () -> Unit) {
    AnimatedVisibility(
        visible, modifier = modifier,
        enter = slideInVertically { it * 2 } + fadeIn(), exit = slideOutVertically { it * 2 } + fadeOut(),
    ) {
        Surface(onClick = onClick, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary, shadowElevation = 4.dp) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(6.dp))
                Text("Latest", color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
