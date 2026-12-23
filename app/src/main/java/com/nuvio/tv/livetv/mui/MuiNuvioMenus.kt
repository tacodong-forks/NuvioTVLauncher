package com.nuvio.tv.livetv.mui

import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import com.nuvio.tv.livetv.modern.ModernPrefs
import com.nuvio.tv.mobile.MobileMode
import com.nuvio.tv.mobile.mobileTap
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.NuvioMenuDialog
import com.nuvio.tv.ui.components.NuvioMenuHeading
import com.nuvio.tv.ui.components.NuvioMenuRow
import com.nuvio.tv.ui.screens.settings.SettingsActionRow
import com.nuvio.tv.ui.screens.settings.SettingsToggleRow
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay

/*
 * The menus, pop-ups and panels of the redesigned screens (docs/THEME.md): Nuvio's own dialog, menu rows and
 * buttons, the same as everywhere else in the app. Only the screens behind them have their own look.
 */

/** True inside a Nuvio dialog: the redesign's pills draw as Nuvio buttons there. */
internal val LocalInNuvioDialog = compositionLocalOf { false }

/** The width the redesign's panels were drawn for, in dp. */
private const val DESIGN_WIDTH = 1200f

/** How much smaller the redesign's sizes are on screen (a dialog is a window of its own, so it starts unscaled). */
@Composable
private fun designScale(): Float =
    (LocalConfiguration.current.screenWidthDp / DESIGN_WIDTH * ModernPrefs.sizeFactor).coerceIn(0.5f, 1.6f)

/** The body of a pop-up made of the redesign's parts, at the redesign's size. */
@Composable
private fun DesignBody(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density * designScale(), density.fontScale),
        LocalMuiScaled provides true,
        LocalInNuvioDialog provides true,
        LocalDialogDensity provides density,
        content = content,
    )
}

/** The dialog's own density, for the Nuvio parts inside a [DesignBody]: they keep Nuvio's size. */
private val LocalDialogDensity = compositionLocalOf<Density?> { null }

@Composable
private fun NuvioSize(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides (LocalDialogDensity.current ?: LocalDensity.current), content = content)
}

/** A line of a [MuiMenu]. */
internal class MuiItem(
    val label: String,
    /** A line under the label. */
    val hint: String? = null,
    /** A channel's logo in front of the label. */
    val logo: String? = null,
    /** Hides or removes something. Nuvio's menus say so in words, not in colour. */
    val danger: Boolean = false,
    /** The choice in use: a tick at the row's end. */
    val selected: Boolean = false,
    /** A heading over the rows that follow; never highlighted. */
    val header: Boolean = false,
    /** Not drawn: Nuvio's menus are text only. */
    val icon: ImageVector? = null,
    /** A round country flag (assets/flags file name) in front of the label; "" = a globe. */
    val flag: String? = null,
    val onClick: () -> Unit = {},
)

/** More rows than this are only built as they scroll into view. */
private const val LONG_LIST = 30

/** A menu of the redesigned screens, drawn as Nuvio's long-press menu ([NuvioMenuDialog]). */
@Composable
internal fun MuiMenu(
    title: String,
    subtitle: String? = null,
    items: List<MuiItem>,
    onClose: () -> Unit,
    /** A long list with a line under each name (the guide's channels). */
    wide: Boolean = false,
    focusIndex: Int = 0,
    /** Between the name and the rows (filters, a search field). */
    header: (@Composable () -> Unit)? = null,
    top: (@Composable () -> Unit)? = null,
    /** Changing it puts the highlight on [focusIndex] again (a list that has just been worked out). */
    focusKey: Any? = null,
    /** Left / Right anywhere in the menu (tick lists: none / all). Null: Left and Right do nothing. */
    onLeft: (() -> Unit)? = null,
    onRight: (() -> Unit)? = null,
) {
    MuiReturnFocusOnClose()
    val first = remember { FocusRequester() }
    // The first row that can take the highlight, from [focusIndex] on (a heading never can).
    val startAt = (focusIndex.coerceAtLeast(0) until items.size).firstOrNull { !items[it].header }
        ?: items.indexOfFirst { !it.header }.coerceAtLeast(0)
    // Decided once: a menu whose list grows while it is open must not change its window.
    val listed = remember {
        wide || top != null || header != null || items.size > LONG_LIST || items.any { it.logo != null || it.flag != null }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (startAt - 3).coerceAtLeast(0))
    LaunchedEffect(items.any { !it.header }, focusKey) {
        if (items.none { !it.header }) return@LaunchedEffect
        delay(40)
        if (listed && listState.layoutInfo.visibleItemsInfo.none { it.index == startAt }) {
            runCatching { listState.scrollToItem((startAt - 3).coerceAtLeast(0)) }
        }
        // A slow TV may take a while to put the menu on screen: keep trying until the highlight is in it.
        repeat(40) {
            if (runCatching { first.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            delay(50)
        }
    }
    val sideKeys = if (onLeft == null && onRight == null) Modifier else Modifier.onPreviewKeyEvent { e ->
        val left = e.key == Key.DirectionLeft
        val right = e.key == Key.DirectionRight
        if (!left && !right) return@onPreviewKeyEvent false
        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
            if (left) onLeft?.invoke() else onRight?.invoke()
        }
        true
    }
    val row: @Composable (Int, MuiItem) -> Unit = { i, item ->
        if (item.header) NuvioMenuHeading(item.label) else NuvioMenuRow(
            label = item.label,
            onClick = item.onClick,
            modifier = if (i == startAt) Modifier.focusRequester(first) else Modifier,
            value = if (item.selected) "✓" else null,
            description = item.hint,
            leading = when {
                item.flag != null -> { { if (item.flag.isEmpty()) MuiGlobe(24.dp) else MuiFlag(item.flag, 24.dp) } }
                item.logo != null -> { { MuiLogo(item.logo, 32.dp, name = item.label) } }
                else -> null
            },
        )
    }
    if (!listed) {
        NuvioMenuDialog(title = title, subtitle = subtitle, onDismiss = onClose) {
            Column(sideKeys, verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)) {
                items.forEachIndexed { i, item -> row(i, item) }
            }
        }
        return
    }
    NuvioDialog(onDismiss = onClose, title = title, subtitle = subtitle, width = if (wide) 560.dp else 460.dp) {
        if (top != null) DesignBody(top)
        if (header != null) DesignBody(header)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f, fill = false).then(sideKeys),
            // Room for the focused button, which grows a little.
            contentPadding = PaddingValues(vertical = NuvioTheme.spacing.sm, horizontal = NuvioTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md),
        ) { itemsIndexed(items) { i, item -> row(i, item) } }
    }
}

/** A pop-up of the redesigned screens in Nuvio's dialog: its title, a line under it, and [body]. */
@Composable
internal fun MuiDialogFrame(
    title: String,
    onClose: () -> Unit,
    subtitle: String? = null,
    width: Dp = 520.dp,
    body: @Composable ColumnScope.() -> Unit,
) {
    MuiReturnFocusOnClose()
    NuvioDialog(onDismiss = onClose, title = title, subtitle = subtitle, width = width * designScale() + NuvioTheme.spacing.xl * 2) {
        Box(Modifier.weight(1f, fill = false)) { DesignBody { Column(Modifier.fillMaxWidth(), content = body) } }
    }
}

/** A panel of settings or tools over a redesigned screen, in Nuvio's dialog. */
@Composable
internal fun MuiSidePanel(
    title: String,
    onClose: () -> Unit,
    subtitle: String? = null,
    width: Dp = 560.dp,
    /** False: the body is not scrolled by the panel (it brings its own lazy list, given the room left). */
    scroll: Boolean = true,
    body: @Composable ColumnScope.() -> Unit,
) {
    MuiDialogFrame(title = title, onClose = onClose, subtitle = subtitle, width = width) {
        Column(
            // Room for the focused button, which grows a little: the scroll clips at its edges.
            if (scroll) Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(NuvioTheme.spacing.sm)
            else Modifier.fillMaxWidth(),
            content = body,
        )
    }
}

/** How wide a [MuiSettingsSheet] is. */
private val SHEET_WIDTH = 440.dp

/**
 * Settings for the page behind them, in Nuvio's dialog at the screen's right edge. The page isn't dimmed, so what a
 * setting changes shows while the panel is open.
 */
@Composable
internal fun MuiSettingsSheet(
    title: String,
    onClose: () -> Unit,
    subtitle: String? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    MuiReturnFocusOnClose()
    val phone = MobileMode.scaffoldShown
    // Android's own dialog width is narrower than this on some TVs, and squeezed the rows.
    NuvioDialog(onDismiss = onClose, title = title, subtitle = subtitle, width = SHEET_WIDTH, usePlatformDefaultWidth = phone) {
        if (!phone) DialogAtRightEdge(SHEET_WIDTH)
        Box(Modifier.weight(1f, fill = false)) {
            DesignBody {
                Column(
                    // Room for the focused button, which grows a little: the scroll clips at its edges.
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(NuvioTheme.spacing.sm),
                    content = body,
                )
            }
        }
    }
}

/** Call from inside a dialog: puts its window at the right edge, with the page behind it at full brightness. */
@Composable
private fun DialogAtRightEdge(width: Dp) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val margin = with(LocalDensity.current) { NuvioTheme.spacing.xl.roundToPx() }
    val widthPx = with(LocalDensity.current) { width.roundToPx() }
    // As it is put together, not after: it would show in the middle for a moment.
    SideEffect {
        // No wider than the panel: Compose gives it the whole screen's width and puts the panel in its middle.
        window.setLayout(widthPx, WindowManager.LayoutParams.WRAP_CONTENT)
        window.setGravity(Gravity.END or Gravity.CENTER_VERTICAL)
        window.setDimAmount(0f)
        window.attributes = window.attributes.apply { x = margin }
    }
}

/** One of a pop-up's buttons, as Nuvio draws them: the theme's colour when [selected]. */
@Composable
internal fun NuvioDialogButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    requester: FocusRequester? = null,
    onFocusChange: (Boolean) -> Unit = {},
    onLong: (() -> Unit)? = null,
) = NuvioSize {
    Button(
        onClick = onClick,
        onLongClick = onLong,
        modifier = modifier
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .mobileTap(onClick = onClick, onLongPress = onLong),
        colors = ButtonDefaults.colors(
            containerColor = if (selected) NuvioTheme.colors.Secondary else NuvioTheme.colors.BackgroundCard,
            contentColor = if (selected) NuvioTheme.colors.OnSecondary else NuvioTheme.colors.TextPrimary,
        ),
    ) { Text(text, maxLines = 1) }
}

/** A one-line text box in a pop-up: the keyboard's Done or [confirmLabel] saves, Cancel or Back closes. */
@Composable
internal fun MuiNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDone: (String) -> Unit,
    onClose: () -> Unit,
    hint: String? = null,
    placeholder: String = "",
    numeric: Boolean = false,
    secret: Boolean = false,
) {
    var text by remember { mutableStateOf(initial) }
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { muiTakeFocus(field) }
    MuiDialogFrame(title = title, onClose = onClose, subtitle = hint) {
        NuvioSize {
            com.nuvio.tv.livetv.ui.LiveTextField(
                value = text, onValueChange = { text = it }, hint = placeholder, focusRequester = field,
                password = secret, numeric = numeric, onDone = { onDone(text) },
            )
        }
        Box(Modifier.padding(top = NuvioTheme.spacing.lg)) {
            MuiDialogButtons {
                MuiPill(confirmLabel, selected = false, onClick = { onDone(text) })
                MuiPill(androidx.compose.ui.res.stringResource(com.nuvio.tv.R.string.action_cancel), selected = false, onClick = onClose)
            }
        }
    }
}

/** [MuiNameDialog] with Save as its button. */
@Composable
internal fun MuiTextPrompt(
    title: String,
    initial: String,
    onDone: (String) -> Unit,
    onClose: () -> Unit,
    hint: String? = null,
    numeric: Boolean = false,
    secret: Boolean = false,
) = MuiNameDialog(
    title = title, initial = initial, confirmLabel = androidx.compose.ui.res.stringResource(com.nuvio.tv.R.string.iptv_gx_save),
    onDone = onDone, onClose = onClose, hint = hint, numeric = numeric, secret = secret,
)

/** Asks before something that can't be undone; the highlight starts on Cancel, so a stray OK never deletes. */
@Composable
internal fun MuiConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
) {
    val cancel = remember { FocusRequester() }
    LaunchedEffect(Unit) { muiTakeFocus(cancel) }
    MuiDialogFrame(title = title, onClose = onClose, subtitle = message) {
        MuiDialogButtons {
            MuiPill(androidx.compose.ui.res.stringResource(com.nuvio.tv.R.string.action_cancel), selected = false, requester = cancel, onClick = onClose)
            MuiPill(confirmLabel, selected = false, onClick = onConfirm)
        }
    }
}

/** A switch in a panel: a Nuvio row with its state at the end. */
@Composable
internal fun MuiSwitchRow(
    label: String, note: String?, on: Boolean, modifier: Modifier = Modifier, requester: FocusRequester? = null, onClick: () -> Unit,
) = MuiValueRow(
    label, androidx.compose.ui.res.stringResource(if (on) com.nuvio.tv.R.string.mui_disp_on else com.nuvio.tv.R.string.mui_disp_off),
    modifier, requester, note, onClick,
)

/** A setting in a panel: a Nuvio row with what it is set to at the end. */
@Composable
internal fun MuiValueRow(
    label: String, value: String?, modifier: Modifier = Modifier, requester: FocusRequester? = null, note: String? = null, onClick: () -> Unit,
) = NuvioSize {
    NuvioMenuRow(
        label = label, onClick = onClick, value = value?.takeIf { it.isNotBlank() }, description = note,
        modifier = modifier.then(if (requester != null) Modifier.focusRequester(requester) else Modifier),
    )
}

/** A switch in a [MuiSettingsSheet]: Nuvio's settings row. */
@Composable
internal fun MuiSheetSwitch(
    label: String, note: String?, on: Boolean, modifier: Modifier = Modifier, requester: FocusRequester? = null, onClick: () -> Unit,
) = NuvioSize {
    SettingsToggleRow(
        title = label, subtitle = note, checked = on, onToggle = onClick,
        modifier = modifier.then(if (requester != null) Modifier.focusRequester(requester) else Modifier),
    )
}

/** A setting with a value in a [MuiSettingsSheet]: Nuvio's settings row. */
@Composable
internal fun MuiSheetValue(
    label: String, value: String?, modifier: Modifier = Modifier, requester: FocusRequester? = null, note: String? = null, onClick: () -> Unit,
) = NuvioSize {
    SettingsActionRow(
        title = label, subtitle = note, value = value, onClick = onClick,
        modifier = modifier.then(if (requester != null) Modifier.focusRequester(requester) else Modifier),
    )
}
