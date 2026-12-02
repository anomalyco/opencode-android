package ai.opencode.feature.settings.onboarding

import ai.opencode.core.R as CoreR
import ai.opencode.core.ui.OpenCodeAlertDialog
import ai.opencode.core.ui.OpenCodeShape
import ai.opencode.core.ui.OpenCodeSheetHandle
import ai.opencode.core.ui.openCodeTapTarget
import ai.opencode.feature.settings.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** Add Server: a pairing link or address and an optional name, then Connect. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResonanceManualSheet(
    isOpen: Boolean,
    screen: ResonanceScreen,
    palette: ResonancePalette,
    link: String,
    name: String,
    onLinkChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    send: (ResonanceFeature.Action) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var shown by remember { mutableStateOf(isOpen) }
    LaunchedEffect(isOpen) {
        if (isOpen) {
            shown = true
        } else if (shown) {
            sheetState.hide()
            shown = false
        }
    }
    if (!shown) return
    // Leaving, the sheet keeps what it showed.
    val current = ResonanceManualContent(screen, link, name)
    var last by remember { mutableStateOf(current) }
    SideEffect { if (isOpen) last = current }
    val content = if (isOpen) current else last

    ModalBottomSheet(
        onDismissRequest = {
            shown = false
            if (isOpen) send(ResonanceFeature.Action.ManualCancelTapped)
        },
        sheetState = sheetState,
        shape = OpenCodeShape.sheetTop,
        containerColor = palette.sheet,
        contentColor = palette.fg,
        tonalElevation = 0.dp,
        scrimColor = palette.scrim,
        dragHandle = { OpenCodeSheetHandle() },
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal) },
    ) {
        ResonanceManualForm(content.screen, palette, content.link, content.name, onLinkChange, onNameChange, send)
    }
}

private data class ResonanceManualContent(val screen: ResonanceScreen, val link: String, val name: String)

@Composable
private fun ResonanceManualForm(
    screen: ResonanceScreen,
    palette: ResonancePalette,
    link: String,
    name: String,
    onLinkChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    send: (ResonanceFeature.Action) -> Unit,
) {
    val connect = { if (screen.isConnectEnabled) send(ResonanceFeature.Action.ConnectTapped) }
    // The keyboard leaves with the sheet, not after it.
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(screen.isManualOpen) {
        if (!screen.isManualOpen) keyboard?.hide()
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
    ) {
        ResonanceNavBar(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            leading = {
                TextButton(onClick = { send(ResonanceFeature.Action.ManualCancelTapped) }, shape = OpenCodeShape.control) {
                    Text(stringResource(CoreR.string.common_cancel), style = ResonanceText.sheetButton, color = palette.fg)
                }
            },
            title = {
                Text(
                    stringResource(R.string.settings_resonance_add_server),
                    style = ResonanceText.navTitle,
                    color = palette.fg,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
            },
        )

        ResonanceGroupHead(stringResource(R.string.settings_resonance_link_header), palette, Modifier.padding(top = 8.dp))
        val linkLabel = stringResource(R.string.settings_resonance_link_header)
        ResonanceFieldRow(palette, Modifier.padding(top = 8.dp)) {
            ResonanceTextField(
                value = link,
                onValueChange = onLinkChange,
                placeholder = stringResource(R.string.settings_resonance_link_placeholder),
                style = ResonanceText.fieldMono,
                palette = palette,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { connect() }),
                accessibilityLabel = linkLabel,
                modifier = Modifier.weight(1f),
            )
            ResonancePasteButton(screen.linkPasted, palette, onClick = { send(ResonanceFeature.Action.ManualPasteTapped) })
        }
        val problem = screen.manualProblem
        val hint = if (problem != null) {
            resonanceRichText(problem, SpanStyle(), codeSpan(palette.problem))
        } else {
            val text = stringResource(R.string.settings_resonance_link_hint)
            remember(text, palette) {
                resonanceRichText(text, SpanStyle(fontWeight = FontWeight.Medium, color = palette.fg2), codeSpan(palette.fg2))
            }
        }
        Text(
            hint,
            style = ResonanceText.groupHint,
            color = if (problem != null) palette.problem else palette.fg3,
            modifier = Modifier.padding(top = 9.dp).padding(horizontal = 14.dp),
        )

        ResonanceGroupHead(stringResource(R.string.settings_resonance_name_header), palette, Modifier.padding(top = 24.dp))
        val nameLabel = stringResource(R.string.settings_resonance_name_label)
        ResonanceFieldRow(palette, Modifier.padding(top = 8.dp)) {
            ResonanceTextField(
                value = name,
                onValueChange = onNameChange,
                placeholder = screen.namePrompt,
                style = ResonanceText.field,
                palette = palette,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { connect() }),
                accessibilityLabel = nameLabel,
                modifier = Modifier.weight(1f),
            )
        }

        ResonancePrimaryButton(
            stringResource(R.string.settings_resonance_connect),
            palette,
            onClick = { send(ResonanceFeature.Action.ConnectTapped) },
            enabled = screen.isConnectEnabled,
            modifier = Modifier.padding(top = 28.dp).padding(horizontal = 4.dp),
        )
        TextButton(
            onClick = { send(ResonanceFeature.Action.EnterAddressTapped) },
            shape = OpenCodeShape.control,
            modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.settings_resonance_enter_address), style = ResonanceText.sheetButton, color = palette.fg2)
        }
    }
}

@Composable
private fun ResonanceGroupHead(text: String, palette: ResonancePalette, modifier: Modifier = Modifier) {
    Text(
        text,
        style = ResonanceText.groupHead,
        color = palette.fg3,
        modifier = modifier.padding(horizontal = 16.dp).heightIn(min = 22.dp).semantics { heading() },
    )
}

@Composable
private fun ResonanceFieldRow(palette: ResonancePalette, modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(OpenCodeShape.card)
            .background(palette.group)
            .border(1.dp, palette.sep, OpenCodeShape.card)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun ResonanceTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    palette: ResonancePalette,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    accessibilityLabel: String,
    modifier: Modifier = Modifier,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = style.copy(color = palette.fg),
        cursorBrush = SolidColor(palette.fg),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = true,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = accessibilityLabel },
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, style = style, color = palette.fg3, maxLines = 1)
                inner()
            }
        },
    )
}

/** Paste, reading Pasted for a moment; the button keeps the wider label's width. */
@Composable
private fun ResonancePasteButton(pasted: Boolean, palette: ResonancePalette, onClick: () -> Unit) {
    val paste = stringResource(R.string.settings_resonance_paste)
    val done = stringResource(R.string.settings_resonance_pasted)
    Box(
        Modifier
            .clip(OpenCodeShape.control)
            .clickable(role = Role.Button, onClick = onClick)
            .openCodeTapTarget()
            .semantics { contentDescription = if (pasted) done else paste },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .heightIn(min = 30.dp)
                .background(palette.track, OpenCodeShape.control)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(paste, style = ResonanceText.pasteButton, color = palette.fg, modifier = Modifier.graphicsLayer { alpha = if (pasted) 0f else 1f })
            Text(done, style = ResonanceText.pasteButton, color = palette.fg, modifier = Modifier.graphicsLayer { alpha = if (pasted) 1f else 0f })
        }
    }
}

/** Pair with the server a link opened the app for, or not. Tapping outside doesn't dismiss it. */
@Composable
internal fun ResonanceDeepLinkDialog(deepLink: ResonanceScreen.DeepLink, onCancel: () -> Unit, onPair: () -> Unit) {
    OpenCodeAlertDialog(
        onDismissRequest = onCancel,
        title = { Text(deepLink.title) },
        text = { Text(deepLink.message) },
        confirmButton = { TextButton(onClick = onPair) { Text(stringResource(R.string.settings_resonance_pair)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(CoreR.string.common_cancel)) } },
        properties = DialogProperties(dismissOnClickOutside = false),
    )
}
