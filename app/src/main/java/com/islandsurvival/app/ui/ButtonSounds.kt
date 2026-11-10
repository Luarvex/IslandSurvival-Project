package com.islandsurvival.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.islandsurvival.app.platform.Sfx
import com.islandsurvival.app.platform.Sounds

/**
 * The 8-bit "pip" on every button (競賽版 0.60.10). Put once on the root of each window (the
 * screen, and each dialog or bottom sheet, which are windows of their own). It only watches the
 * touches, never takes them: when a tap ends on something that can be clicked (a button, a chip,
 * a card, a switch) and is enabled, it plays [Sfx.TAP]. Sounds that an action plays itself (a
 * coin, a purchase) cut the pip short, so the two don't pile up ([Sounds.play]).
 */
fun Modifier.buttonSounds(): Modifier = composed {
    val view = LocalView.current
    val where = remember { arrayOfNulls<LayoutCoordinates>(1) }
    this
        .onGloballyPositioned { where[0] = it }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val start = down.position
                var moved = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val c = event.changes.firstOrNull { it.id == down.id } ?: break
                    if ((c.position - start).getDistance() > viewConfiguration.touchSlop) moved = true
                    if (!c.pressed) {
                        val long = c.uptimeMillis - down.uptimeMillis > viewConfiguration.longPressTimeoutMillis
                        val coords = where[0]
                        if (!moved && !long && coords != null && coords.isAttached) {
                            val root = (view as? androidx.compose.ui.node.RootForTest)?.semanticsOwner?.unmergedRootSemanticsNode
                            if (root != null && ButtonSoundRules.clickableAt(root, coords.localToRoot(start))) Sounds.play(Sfx.TAP)
                        }
                        break
                    }
                }
            }
        }
}

object ButtonSoundRules {
    /** Is there an enabled clickable or switch under [point] (root coordinates)? */
    fun clickableAt(node: SemanticsNode, point: Offset): Boolean {
        if (!node.boundsInRoot.contains(point)) return node.children.any { clickableAt(it, point) } // overlays can sit outside their parent
        val c = node.config
        val clickable = SemanticsActions.OnClick in c
        val enabled = c.getOrNull(SemanticsProperties.Disabled) == null
        if (clickable && enabled) return true
        return node.children.any { clickableAt(it, point) }
    }
}
