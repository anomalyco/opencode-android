package ai.opencode.feature.settings.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The Resonance onboarding's root: the field under every page, the page [screen] says shows, the
 * scanner's camera, the Add Server sheet and the deep link dialog.
 */
@Composable
fun ResonanceView(
    screen: ResonanceScreen,
    link: String,
    name: String,
    onLinkChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    send: (ResonanceFeature.Action) -> Unit,
    onDeepLinkCancel: (id: String) -> Unit,
    onDeepLinkPair: (id: String) -> Unit,
    onCopy: (text: String) -> Unit,
    onCopyErrorReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
}
