package ru.wear.dns

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.LocalReduceMotion
import androidx.wear.compose.foundation.lazy.*
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight

internal val watchColors = ColorScheme(
    background = Color.Black, onBackground = Color.White,
    primary = Color(0xff77e6ce), onPrimary = Color(0xff00261f),
    primaryContainer = Color(0xff133832), onPrimaryContainer = Color(0xffa0f4e3),
    surfaceContainerLow = Color(0xff101518), surfaceContainer = Color(0xff171e22),
    surfaceContainerHigh = Color(0xff212a30), onSurface = Color.White,
    onSurfaceVariant = Color(0xffb1bfc4), error = Color(0xffffb181)
)
internal val mint @Composable get() = MaterialTheme.colorScheme.primary
internal val muted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val panel @Composable get() = MaterialTheme.colorScheme.surfaceContainer
internal val warning @Composable get() = MaterialTheme.colorScheme.error
internal val colors = listOf(watchColors.primary, Color(0xffa4c6ff), Color(0xffd0acff),
    watchColors.error, Color(0xffffacc7))
internal val marks = listOf("◆","●","▲","■")
internal val LocalTransform = staticCompositionLocalOf<TransformationSpec> { error("Missing Wear list") }

@Composable
internal fun rememberWatchListState(): TransformingLazyColumnState {
    val display = LocalConfiguration.current
    return key(display.fontScale, display.screenWidthDp, display.screenHeightDp, display.locales[0]) {
        rememberTransformingLazyColumnState()
    }
}

@Composable
internal fun WatchList(
    tag: String,
    back: (() -> Unit)? = null,
    state: TransformingLazyColumnState = rememberWatchListState(),
    content: TransformingLazyColumnScope.() -> Unit
) {
    val strings = LocalResources.current
    val display = LocalConfiguration.current
    val padding = if (display.isScreenRound) ScreenScaffoldDefaults.contentPadding
        else PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ScreenScaffold(
        scrollState = state,
        modifier = Modifier.imePadding(),
        contentPadding = padding,
        scrollIndicator = { if (!LocalScrollCaptureInProgress.current) ScrollIndicator(state) }
    ) { insets ->
        CompositionLocalProvider(LocalReduceMotion provides (!display.isScreenRound || LocalReduceMotion.current)) {
            CompositionLocalProvider(LocalTransform provides rememberTransformationSpec()) {
                TransformingLazyColumn(
                    state = state, contentPadding = insets,
                    modifier = Modifier.fillMaxSize().testTag(tag)
                ) {
                    content()
                    if (back != null) item(contentType = "return") {
                        DnsButton(strings.getString(R.string.back), flat = true, press = back)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TransformingLazyColumnItemScope.PageTitle(title: String) {
    val spec = LocalTransform.current
    val round = LocalConfiguration.current.isScreenRound
    ListHeader(
        modifier = Modifier.fillMaxWidth().transformedHeight(this,spec)
            .minimumVerticalContentPadding(
                if (round) ListHeaderDefaults.minimumTopListContentPadding else 0.dp,
                if (round) ListHeaderDefaults.minimumBottomListContentPadding else 0.dp),
        transformation = SurfaceTransformation(spec), contentColor = mint
    ) {
        Text(title, textAlign=TextAlign.Center, maxLines=2, overflow=TextOverflow.Ellipsis)
    }
}

@Composable
internal fun Label(value: String, style: TextStyle = MaterialTheme.typography.bodySmall, tint: Color = muted) {
    Text(value, modifier=Modifier.fillMaxWidth(), style=style, color=tint, textAlign=TextAlign.Center)
}

@Composable
internal fun TransformingLazyColumnItemScope.DnsButton(
    title: String, detail: String = "", selected: Boolean = false,
    symbol: String = "", tint: Color = mint, hold: (() -> Unit)? = null,
    flat: Boolean = false, press: () -> Unit
) {
    val spec = LocalTransform.current
    val display = LocalConfiguration.current
    val action = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .transformedHeight(this, spec)
        .minimumVerticalContentPadding(if (display.isScreenRound) ButtonDefaults.minimumVerticalListContentPadding else 0.dp)
    val transformation = SurfaceTransformation(spec)
    if (flat) {
        ChildButton(onClick=press, modifier=action, transformation=transformation) {
            Text(title, modifier=Modifier.fillMaxWidth(), color=mint, textAlign=TextAlign.Center)
        }
        return
    }
    val edit = if (hold != null) LocalResources.current.getString(R.string.edit) else null
    if (symbol.isEmpty() && !selected && detail.isEmpty()) {
        FilledTonalButton(onClick=press, onLongClick=hold, onLongClickLabel=edit,
            modifier=action, transformation=transformation) {
            Text(title, modifier=Modifier.fillMaxWidth(), textAlign=TextAlign.Center, maxLines=3, overflow=TextOverflow.Ellipsis)
        }
        return
    }
    val compact = display.screenWidthDp / display.fontScale < 180
    val showIcon = selected || (symbol.isNotEmpty() && !compact)
    FilledTonalButton(
        modifier=action.semantics { this.selected = selected }, onClick=press,
        onLongClick=hold, onLongClickLabel=edit, transformation=transformation,
        colors=if (selected) ButtonDefaults.filledTonalButtonColors(
            containerColor=tint.copy(alpha=.20f),contentColor=tint) else ButtonDefaults.filledTonalButtonColors(),
        icon=if (showIcon) ({ Text(if (selected) "✓" else symbol,
            modifier=Modifier.clearAndSetSemantics {},color=tint) }) else null,
        label={ Text(title, maxLines=3, overflow=TextOverflow.Ellipsis) },
        secondaryLabel=if (detail.isEmpty()) null else ({
            Text(detail, maxLines=3, overflow=TextOverflow.Ellipsis)
        })
    )
}
