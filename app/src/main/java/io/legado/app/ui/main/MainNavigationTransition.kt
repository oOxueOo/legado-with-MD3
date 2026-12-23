package io.legado.app.ui.main

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith

/** 统一的最简整页转场：只动 alpha，不做位移、缩放、裁剪或共享元素。 */
internal const val SimplePageFadeMillis = 200
internal const val BookInfoEnterMillis = SimplePageFadeMillis

internal fun simplePageFadeTransform(): ContentTransform =
    fadeIn(tween(SimplePageFadeMillis, easing = FastOutSlowInEasing)) togetherWith
        fadeOut(tween(SimplePageFadeMillis, easing = FastOutSlowInEasing))
