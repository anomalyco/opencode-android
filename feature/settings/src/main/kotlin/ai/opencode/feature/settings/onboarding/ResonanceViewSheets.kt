package ai.opencode.feature.settings.onboarding

import ai.opencode.core.R as CoreR
import ai.opencode.core.diagnostics.HidesFromScreenshots
import ai.opencode.core.motion.Motion
import ai.opencode.core.ui.OpenCodeIconButton
import ai.opencode.core.ui.OpenCodeIconButtonStyle
import ai.opencode.core.ui.SFSymbol
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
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

/** Add Server: a pairing link, or a server's address and password, with an optional name, then Connect. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResonanceManualSheet(
    isOpen: Boolean,
    screen: ResonanceScreen,
    palette: ResonancePalette,
    link: String,
    name: String,
    password: String,
    reduceMotion: Boolean,
    onLinkChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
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
    val current = ResonanceManualContent(screen, link, name, password)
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
        ResonanceManualForm(content, palette, reduceMotion, onLinkChange, onNameChange, onPasswordChange, send)
    }
}

private data class ResonanceManualContent(
    val screen: ResonanceScreen,
    val link: String,
    val name: String,
    val password: String,
)

@Composable
private fun ResonanceManualForm(
    content: ResonanceManualContent,
    palette: ResonancePalette,
    reduceMotion: Boolean,
    onLinkChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    send: (ResonanceFeature.Action) -> Unit,
) {
    val screen = content.screen
    val usesPassword = screen.manualMethod == ResonanceFeature.ManualMethod.password
    val keyboard = LocalSoftwareKeyboardController.current
    val connect = {
        if (screen.isConnectEnabled) {
            keyboard?.hide()
            send(ResonanceFeature.Action.ConnectTapped)
        }
    }
    // The keyboard leaves with the sheet, not after it.
    LaunchedEffect(screen.isManualOpen) {
        if (!screen.isManualOpen) keyboard?.hide()
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 12.dp),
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

        // Its password, out of problem reports and voice screenshots.
        HidesFromScreenshots(usesPassword)
        // Typing carries over: the keyboard stays up on the other method's first field.
        val focus = LocalFocusManager.current
        val linkFocus = remember { FocusRequester() }
        val addressFocus = remember { FocusRequester() }
        var fieldsHaveFocus by remember { mutableStateOf(false) }
        LaunchedEffect(usesPassword) {
            if (!fieldsHaveFocus) return@LaunchedEffect
            withFrameNanos {}
            val moved = (if (usesPassword) addressFocus else linkFocus).requestFocus()
            if (!moved) focus.clearFocus()
        }
        // The sheet grows and shrinks with its fields; they swap on the next frame.
        ResonanceMethodFields(
            usesPassword = usesPassword,
            modifier = Modifier
                .onFocusChanged { fieldsHaveFocus = it.hasFocus }
                .animateContentSize(Motion.layout.animation(reduceMotion = reduceMotion)),
            link = { ResonanceLinkFields(content, palette, linkFocus, onLinkChange, connect, send) },
            password = { ResonancePasswordFields(content, palette, addressFocus, onLinkChange, onPasswordChange, connect) },
        )

        ResonanceGroupHead(stringResource(R.string.settings_resonance_name_header), palette, Modifier.padding(top = 24.dp))
        val nameLabel = stringResource(R.string.settings_resonance_name_label)
        ResonanceFieldRow(palette, Modifier.padding(top = 8.dp)) {
            ResonanceTextField(
                value = content.name,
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
            screen.manualProgress ?: stringResource(R.string.settings_resonance_connect),
            palette,
            onClick = connect,
            enabled = screen.isConnectEnabled,
            modifier = Modifier.padding(top = 28.dp).padding(horizontal = 4.dp),
        )
        ResonanceMethodSwitch(usesPassword, screen.isConnectEnabled, palette, reduceMotion, send)
    }
}

/** Both methods' fields stay composed, so switching places the other set without building it. */
@Composable
private fun ResonanceMethodFields(
    usesPassword: Boolean,
    modifier: Modifier,
    link: @Composable () -> Unit,
    password: @Composable () -> Unit,
) {
    Layout(
        contents = listOf({ Column { link() } }, { Column { password() } }),
        modifier = modifier,
    ) { (linkFields, passwordFields), constraints ->
        val linkPlaceable = linkFields.first().measure(constraints)
        val passwordPlaceable = passwordFields.first().measure(constraints)
        val shown = if (usesPassword) passwordPlaceable else linkPlaceable
        layout(shown.width, shown.height) { shown.place(0, 0) }
    }
}

/**
 * The quiet way to the other method, as the desktop's connect dialog has it: a pairing link is
 * the way in, a password the fallback. With a password, the full server form is one more tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResonanceMethodSwitch(
    usesPassword: Boolean,
    enabled: Boolean,
    palette: ResonancePalette,
    reduceMotion: Boolean,
    send: (ResonanceFeature.Action) -> Unit,
) {
    val other = if (usesPassword) ResonanceFeature.ManualMethod.link else ResonanceFeature.ManualMethod.password
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(if (usesPassword) R.string.settings_resonance_have_link_prompt else R.string.settings_resonance_no_link_prompt),
            style = ResonanceText.groupHint,
            color = palette.fg3,
        )
        TextButton(
            onClick = { send(ResonanceFeature.Action.ManualMethodTapped(other)) },
            enabled = enabled,
            shape = OpenCodeShape.control,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(if (usesPassword) R.string.settings_resonance_use_link else R.string.settings_resonance_use_password),
                style = ResonanceText.groupHint,
                fontWeight = FontWeight.SemiBold,
                color = palette.fg,
            )
        }
    }
    AnimatedVisibility(
        visible = usesPassword,
        enter = expandVertically(Motion.layout.animation(reduceMotion = reduceMotion), Alignment.Top) +
            fadeIn(Motion.layout.animation(reduceMotion = reduceMotion)),
        exit = shrinkVertically(Motion.layout.animation(reduceMotion = reduceMotion), Alignment.Top) +
            fadeOut(Motion.layout.animation(reduceMotion = reduceMotion)),
    ) {
        TextButton(
            onClick = { send(ResonanceFeature.Action.MoreOptionsTapped) },
            enabled = enabled,
            shape = OpenCodeShape.control,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.settings_resonance_more_options), style = ResonanceText.groupHint, color = palette.fg2)
        }
    }
}

/** The link, with Paste, and where to copy it from. */
@Composable
private fun ResonanceLinkFields(
    content: ResonanceManualContent,
    palette: ResonancePalette,
    focus: FocusRequester,
    onLinkChange: (String) -> Unit,
    connect: () -> Unit,
    send: (ResonanceFeature.Action) -> Unit,
) {
    val screen = content.screen
    val linkLabel = stringResource(R.string.settings_resonance_link_header)
    ResonanceGroupHead(linkLabel, palette, Modifier.padding(top = 8.dp))
    ResonanceFieldRow(palette, Modifier.padding(top = 8.dp)) {
        ResonanceTextField(
            value = content.link,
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
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        ResonancePasteButton(screen.linkPasted, palette, onClick = { send(ResonanceFeature.Action.ManualPasteTapped) })
    }
    ResonanceManualHint(screen.manualProblem, stringResource(R.string.settings_resonance_link_hint), palette)
}

/** The server's address and its password. */
@Composable
private fun ResonancePasswordFields(
    content: ResonanceManualContent,
    palette: ResonancePalette,
    focus: FocusRequester,
    onAddressChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    connect: () -> Unit,
) {
    val addressLabel = stringResource(R.string.settings_resonance_address_header)
    ResonanceGroupHead(addressLabel, palette, Modifier.padding(top = 8.dp))
    ResonanceFieldRow(palette, Modifier.padding(top = 8.dp)) {
        ResonanceTextField(
            value = content.link,
            onValueChange = onAddressChange,
            placeholder = ADDRESS_PLACEHOLDER,
            style = ResonanceText.fieldMono,
            palette = palette,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions.Default,
            accessibilityLabel = addressLabel,
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
    }
    val passwordLabel = stringResource(R.string.settings_resonance_password_header)
    ResonanceGroupHead(passwordLabel, palette, Modifier.padding(top = 16.dp))
    var revealsPassword by rememberSaveable { mutableStateOf(false) }
    var isPasswordFocused by remember { mutableStateOf(false) }
    var refocusesPassword by remember { mutableStateOf(false) }
    val passwordFocus = remember { FocusRequester() }
    val eyeFocus = remember { FocusRequester() }
    ResonanceFieldRow(palette, Modifier.padding(top = 8.dp)) {
        // A new field each time the password is shown or hidden: Compose keeps a field's first
        // password flag, so TalkBack would read a shown password as hidden.
        key(revealsPassword) {
            ResonanceTextField(
                value = content.password,
                onValueChange = onPasswordChange,
                placeholder = passwordLabel,
                style = ResonanceText.field,
                palette = palette,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (revealsPassword) KeyboardType.Text else KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { connect() }),
                accessibilityLabel = passwordLabel,
                visualTransformation = if (revealsPassword) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(passwordFocus)
                    .onFocusChanged { isPasswordFocused = it.isFocused },
            )
        }
        OpenCodeIconButton(
            symbol = if (revealsPassword) SFSymbol.EyeSlash else SFSymbol.Eye,
            contentDescription = stringResource(
                if (revealsPassword) R.string.settings_resonance_hide_password else R.string.settings_resonance_show_password,
            ),
            onClick = {
                refocusesPassword = isPasswordFocused
                // Through the eye, so focus doesn't fall out of the sheet while the field swaps.
                if (isPasswordFocused) eyeFocus.requestFocus()
                revealsPassword = !revealsPassword
            },
            style = OpenCodeIconButtonStyle.Standard,
            tint = palette.fg2,
            modifier = Modifier.focusRequester(eyeFocus),
        )
    }
    LaunchedEffect(revealsPassword) {
        if (!refocusesPassword) return@LaunchedEffect
        refocusesPassword = false
        passwordFocus.requestFocus()
    }
    ResonanceManualHint(content.screen.manualProblem, stringResource(R.string.settings_resonance_password_hint), palette)
}

/** A field group's hint, or what's wrong in its place. */
@Composable
private fun ResonanceManualHint(problem: String?, hint: String, palette: ResonancePalette) {
    val text = if (problem != null) {
        resonanceRichText(problem, SpanStyle(), codeSpan(palette.problem))
    } else {
        remember(hint, palette) {
            resonanceRichText(hint, SpanStyle(fontWeight = FontWeight.Medium, color = palette.fg2), codeSpan(palette.fg2))
        }
    }
    Text(
        text,
        style = ResonanceText.groupHint,
        color = if (problem != null) palette.problem else palette.fg3,
        modifier = Modifier.padding(top = 9.dp).padding(horizontal = 14.dp),
    )
}

private const val ADDRESS_PLACEHOLDER = "http://192.168.1.20:4096"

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
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = style.copy(color = palette.fg),
        cursorBrush = SolidColor(palette.fg),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = true,
        visualTransformation = visualTransformation,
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
