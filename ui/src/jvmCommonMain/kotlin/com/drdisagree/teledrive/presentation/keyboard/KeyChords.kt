package com.drdisagree.teledrive.presentation.keyboard

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import com.drdisagree.teledrive.domain.model.KeyChord

/**
 * Translates a Compose key event into the platform-neutral [KeyChord]
 * the shortcut registry works in (spec Part 2: layout-safe handling —
 * letters and digits resolve by their key, not by typed characters).
 * Returns null for bare modifier presses and keys outside the table,
 * which callers treat as "not a chord".
 */
fun KeyEvent.toChord(): KeyChord? {
    val name = keyName(key) ?: return null
    return KeyChord(
        key = name,
        ctrl = isCtrlPressed,
        alt = isAltPressed,
        shift = isShiftPressed,
        meta = isMetaPressed
    )
}

fun keyName(key: Key): String? = when (key) {
    Key.A -> "A"
    Key.B -> "B"
    Key.C -> "C"
    Key.D -> "D"
    Key.E -> "E"
    Key.F -> "F"
    Key.G -> "G"
    Key.H -> "H"
    Key.I -> "I"
    Key.J -> "J"
    Key.K -> "K"
    Key.L -> "L"
    Key.M -> "M"
    Key.N -> "N"
    Key.O -> "O"
    Key.P -> "P"
    Key.Q -> "Q"
    Key.R -> "R"
    Key.S -> "S"
    Key.T -> "T"
    Key.U -> "U"
    Key.V -> "V"
    Key.W -> "W"
    Key.X -> "X"
    Key.Y -> "Y"
    Key.Z -> "Z"
    Key.Zero -> "0"
    Key.One -> "1"
    Key.Two -> "2"
    Key.Three -> "3"
    Key.Four -> "4"
    Key.Five -> "5"
    Key.Six -> "6"
    Key.Seven -> "7"
    Key.Eight -> "8"
    Key.Nine -> "9"
    Key.F1 -> "F1"
    Key.F2 -> "F2"
    Key.F3 -> "F3"
    Key.F4 -> "F4"
    Key.F5 -> "F5"
    Key.F6 -> "F6"
    Key.F7 -> "F7"
    Key.F8 -> "F8"
    Key.F9 -> "F9"
    Key.F10 -> "F10"
    Key.F11 -> "F11"
    Key.F12 -> "F12"
    Key.Enter, Key.NumPadEnter -> "Enter"
    Key.Escape -> "Escape"
    Key.Spacebar -> "Space"
    Key.Tab -> "Tab"
    Key.Backspace -> "Backspace"
    Key.Delete -> "Delete"
    Key.DirectionLeft -> "Left"
    Key.DirectionRight -> "Right"
    Key.DirectionUp -> "Up"
    Key.DirectionDown -> "Down"
    Key.MoveHome -> "Home"
    Key.MoveEnd -> "End"
    Key.PageUp -> "PageUp"
    Key.PageDown -> "PageDown"
    else -> null
}
