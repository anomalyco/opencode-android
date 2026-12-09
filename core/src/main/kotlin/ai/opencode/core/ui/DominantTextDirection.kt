package ai.opencode.core.ui

import androidx.compose.ui.text.style.TextDirection

/**
 * The direction a paragraph reads in: right-to-left when it holds more right-to-left words than
 * left-to-right ones, so a Persian sentence that starts with (or is full of) English names, paths
 * and code stays right-to-left. Equal counts, or no letters at all, leave it to its first strong
 * character ([TextDirection.Content]).
 */
fun dominantTextDirection(text: CharSequence): TextDirection {
    var rightToLeft = 0
    var leftToRight = 0
    var word = Character.DIRECTIONALITY_UNDEFINED
    for (char in text) {
        when (Character.getDirectionality(char)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> {
                if (word != Character.DIRECTIONALITY_RIGHT_TO_LEFT) rightToLeft++
                word = Character.DIRECTIONALITY_RIGHT_TO_LEFT
            }
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> {
                if (word != Character.DIRECTIONALITY_LEFT_TO_RIGHT) leftToRight++
                word = Character.DIRECTIONALITY_LEFT_TO_RIGHT
            }
            Character.DIRECTIONALITY_EUROPEAN_NUMBER, Character.DIRECTIONALITY_ARABIC_NUMBER,
            Character.DIRECTIONALITY_NONSPACING_MARK, Character.DIRECTIONALITY_BOUNDARY_NEUTRAL -> Unit
            else -> word = Character.DIRECTIONALITY_UNDEFINED
        }
    }
    return when {
        rightToLeft > leftToRight -> TextDirection.Rtl
        leftToRight > rightToLeft -> TextDirection.Ltr
        else -> TextDirection.Content
    }
}
