package com.wxn.reader.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.reader.BuildConfig
import com.wxn.reader.data.source.local.ScrollPhysicsPref
import com.wxn.reader.data.source.local.UiLabPreferences
import kotlin.math.abs

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedContentScope = compositionLocalOf<AnimatedContentScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
private val BookCoverBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = 0.88f,
        stiffness = 620f,
    )
}

/**
 * Tracks when the user is returning to Home/Library from an open book so Library suppresses
 * its tab-switch upward entrance animation and avoids colliding with the shrink-to-cover transition.
 */
object BookTransitionState {
    @Volatile
    var isReturningFromBook: Boolean = false
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedBookCoverBounds(bookId: Long): Modifier = composed {
    if (bookId <= 0L) return@composed this
    val sharedScope = LocalSharedTransitionScope.current ?: return@composed this
    val animScope = LocalAnimatedContentScope.current ?: return@composed this
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val morphShape = RoundedCornerShape(16.dp)
    val edgeColor = if (isLight) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
    }
    val activeModifier = if (sharedScope.isTransitionActive) {
        Modifier
            .shadow(
                elevation = if (isLight) 10.dp else 6.dp,
                shape = morphShape,
                ambientColor = Color.Black.copy(alpha = if (isLight) 0.22f else 0.45f),
                spotColor = Color.Black.copy(alpha = if (isLight) 0.24f else 0.50f),
            )
            .border(
                width = 1.dp,
                color = edgeColor,
                shape = morphShape,
            )
    } else {
        Modifier
    }
    with(sharedScope) {
        this@composed
            .sharedBounds(
                sharedContentState = rememberSharedContentState(key = "book_cover_$bookId"),
                animatedVisibilityScope = animScope,
                boundsTransform = BookCoverBoundsTransform,
                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                clipInOverlayDuringTransition = OverlayClip(morphShape),
            )
            .then(activeModifier)
    }
}

@Composable
fun rememberConfiguredFlingBehavior(): FlingBehavior {
    val uiLabState by UiLabPreferences.state.collectAsStateWithLifecycle()
    val useWeightedGlide = BuildConfig.ENABLE_UI_LAB &&
        uiLabState.unlocked &&
        uiLabState.scrollPhysics == ScrollPhysicsPref.WEIGHTED_GLIDE
    val defaultFling = ScrollableDefaults.flingBehavior()
    if (!useWeightedGlide) return defaultFling

    val glideDecay = remember { exponentialDecay<Float>(frictionMultiplier = 0.55f) }
    return remember(glideDecay) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                if (abs(initialVelocity) < 1f) return initialVelocity
                var velocityLeft = initialVelocity
                var prev = 0f
                AnimationState(
                    initialValue = 0f,
                    initialVelocity = initialVelocity,
                ).animateDecay(glideDecay) {
                    val delta = value - prev
                    val consumed = scrollBy(delta)
                    prev = value
                    velocityLeft = velocity
                    if (abs(delta - consumed) > 0.5f) cancelAnimation()
                }
                return velocityLeft
            }
        }
    }
}
