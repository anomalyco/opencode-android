package ai.opencode.feature.settings.onboarding

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset

/** The field's touch channel, one per screen. Points are dp in the field view's space. */
class ResonanceFieldInput {
    var isDown: Boolean = false
        private set

    fun prepare() {}

    fun touchBegan(at: Offset) {
        isDown = true
    }

    fun touchMoved(to: Offset) {}

    fun touchEnded() {
        isDown = false
    }
}

/** The Resonance onboarding's field: a lattice of needles around the OpenCode mark. */
@Composable
fun ResonanceFieldView(scene: ResonanceFieldScene, input: ResonanceFieldInput, modifier: Modifier = Modifier) {
    Spacer(modifier.fillMaxSize())
}

/** Sends a finger on this element to the field. */
fun Modifier.resonanceFieldTouches(input: ResonanceFieldInput): Modifier = this
