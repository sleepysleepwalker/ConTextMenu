package org.sleepysleepwalker.contextmenu

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.dp

private val DarkBlueIndicator = Color(0xFF116AF6)

fun Modifier.debugMouseClickIndicator(): Modifier =
    this then DebugMouseClickElement

private data object DebugMouseClickElement : ModifierNodeElement<DebugMouseClickNode>() {
    override fun create(): DebugMouseClickNode = DebugMouseClickNode()
    override fun update(node: DebugMouseClickNode) = Unit
}

private class DebugMouseClickNode : DelegatingNode(), DrawModifierNode {
    private var pressPosition by mutableStateOf<Offset?>(null)

    init {
        delegate(
            SuspendingPointerInputModifierNode {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressPosition = down.position
                    waitForUpOrCancellation()
                    pressPosition = null
                }
            }
        )
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        pressPosition?.let { pos ->
            drawCircle(
                color = DarkBlueIndicator.copy(alpha = 0.8f),
                radius = 24.dp.toPx(),
                center = pos,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = DarkBlueIndicator.copy(alpha = 0.3f),
                radius = 24.dp.toPx(),
                center = pos
            )
        }
    }
}

