package com.mjt.pocketnotes.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import com.mjt.pocketnotes.ui.theme.Motion

/** Where the app currently is. Kept small so back handling is predictable. */
sealed interface Screen {
    data object Home : Screen
    data class Editor(val noteId: Long, val newNote: Boolean = false) : Screen
    data object Search : Screen
    data object Library : Screen
    data object Settings : Screen
    data class FolderDetail(val folderId: Long) : Screen
    data class TagDetail(val tag: String) : Screen
    data object Archive : Screen
    data object Trash : Screen
    data object Reminders : Screen

    /** True when the system back button should exit rather than pop. */
    val isRoot: Boolean get() = this == Home
}

/** Higher values are "deeper" so the slide direction stays consistent. */
fun Screen.depth(): Int = when (this) {
    Screen.Home -> 0
    Screen.Library, Screen.Search, Screen.Settings -> 1
    is Screen.FolderDetail, is Screen.TagDetail, Screen.Archive, Screen.Trash, Screen.Reminders -> 2
    is Screen.Editor -> 3
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ScreenSwitcher(
    screen: Screen,
    reduceMotion: Boolean,
    content: @Composable (Screen) -> Unit,
) {
    val duration = if (reduceMotion) 1 else 300
    val slide: FiniteAnimationSpec<IntOffset> = tween(duration, easing = Motion.Emphasized)
    val fade: FiniteAnimationSpec<Float> = tween(duration, easing = Motion.Emphasized)

    AnimatedContent(
        targetState = screen,
        contentKey = { it::class },
        transitionSpec = {
            val forward = targetState.depth() >= initialState.depth()
            if (forward) {
                (slideInHorizontally(slide) { it / 8 } + fadeIn(fade)) togetherWith
                    (slideOutHorizontally(slide) { -it / 14 } + fadeOut(fade) + scaleOut(fade, 0.985f))
            } else {
                (slideInHorizontally(slide) { -it / 14 } + fadeIn(fade) + scaleIn(fade, 0.985f)) togetherWith
                    (slideOutHorizontally(slide) { it / 8 } + fadeOut(fade))
            }
        },
        label = "screen",
    ) { target -> content(target) }
}

/** Modal-style transition for the editor, which reads as a raised writing surface. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun EditorTransition(
    visible: Boolean,
    reduceMotion: Boolean,
    content: @Composable () -> Unit,
) {
    val duration = if (reduceMotion) 1 else 340
    AnimatedContent(
        targetState = visible,
        transitionSpec = {
            if (targetState) {
                (slideInVertically(tween(duration, easing = Motion.Emphasized)) { it / 5 } + fadeIn(tween(duration))) togetherWith
                    (fadeOut(tween(duration / 2)) + scaleOut(tween(duration / 2), 0.97f))
            } else {
                (fadeIn(tween(duration / 2)) + scaleIn(tween(duration / 2), 0.97f)) togetherWith
                    (slideOutVertically(tween(duration, easing = Motion.Emphasized)) { it / 5 } + fadeOut(tween(duration)))
            }
        },
        label = "editor sheet",
    ) { show -> if (show) content() }
}
