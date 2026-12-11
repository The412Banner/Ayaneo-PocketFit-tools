package com.the412banner.pocketfit.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** One scrolling column (narrow) or controls left + console right (wide). */
@Composable
fun TwoPane(
    wide: Boolean,
    scroll: ScrollState = rememberScrollState(),
    left: @Composable ColumnScope.() -> Unit,
    right: @Composable ColumnScope.(fill: Boolean) -> Unit,
) {
    if (wide) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1.05f).fillMaxHeight().verticalScroll(scroll).padding(start = 16.dp, end = 8.dp, bottom = 20.dp)) { left() }
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 8.dp, end = 16.dp, bottom = 16.dp)) { right(true) }
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            left()
            right(false)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun ScreenColumn(scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), content = content)
}

/** Small segmented choice with an animated selection. */
@Composable
fun Segmented(
    options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
) {
    Surface(
        modifier.alpha(if (enabled) 1f else 0.45f), shape = RoundedCornerShape(50), color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row {
            options.forEachIndexed { i, (value, label) ->
                val on = value == selected
                val bg by animateColorAsState(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, tween(250), label = "seg")
                val fg by animateColorAsState(if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, tween(250), label = "segfg")
                if (i > 0) Box(Modifier.width(1.dp).height(34.dp).background(MaterialTheme.colorScheme.outline))
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(enabled = enabled) { onSelect(value) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = fg, fontSize = 12.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1) }
            }
        }
    }
}

/** Width left for text: a narrow screen and a large font size both make it smaller. */
@Composable
fun textRoom(width: Dp): Dp = width / LocalDensity.current.fontScale.coerceAtLeast(1f)

/**
 * Text (with an optional leading icon) and a control on the right. When the text would be squeezed,
 * the control moves under the text instead.
 */
@Composable
fun FitRow(
    control: @Composable () -> Unit,
    controlWidth: Dp = 112.dp,
    lead: (@Composable () -> Unit)? = null,
    text: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val leadW = if (lead != null) 52.dp else 0.dp
        val stacked = textRoom(maxWidth) - leadW - controlWidth < 170.dp
        Row(verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically) {
            if (lead != null) { lead(); Spacer(Modifier.width(12.dp)) }
            if (stacked) {
                Column(Modifier.weight(1f)) { text(); Spacer(Modifier.height(8.dp)); control() }
            } else {
                Column(Modifier.weight(1f)) { text() }
                Spacer(Modifier.width(8.dp))
                control()
            }
        }
    }
}

/** Columns for a grid of cards at least [minCell] wide (counted in text room), between 1 and [max]. */
@Composable
fun gridColumns(width: Dp, minCell: Dp, max: Int): Int = (textRoom(width) / minCell).toInt().coerceIn(1, max)

/**
 * The app's fixed drawing size (set in MainActivity). Dialogs get their own window, which uses the
 * system display size again, so their content must provide this density itself.
 */
val LocalAppDensity = staticCompositionLocalOf<Density?> { null }

@Composable
fun ProvideAppDensity(content: @Composable () -> Unit) {
    val d = LocalAppDensity.current
    if (d == null) content() else CompositionLocalProvider(LocalDensity provides d, content = content)
}

/** AlertDialog look-alike drawn at the app's fixed size. */
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
        ProvideAppDensity {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Surface(
                    Modifier.widthIn(min = 280.dp, max = 560.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                ) {
                    Column(Modifier.padding(24.dp)) {
                        if (icon != null) Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp)) {
                            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.secondary) { icon() }
                        }
                        if (title != null) Box(Modifier.align(if (icon != null) Alignment.CenterHorizontally else Alignment.Start).padding(bottom = 16.dp)) {
                            ProvideTextStyle(MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface)) { title() }
                        }
                        if (text != null) Box(Modifier.weight(1f, fill = false).padding(bottom = 24.dp)) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)) { text() }
                        }
                        Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}
