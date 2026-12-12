package com.moneole.hub.ui.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Classes de largeur Material : téléphone (< 600 dp), tablette portrait / téléphone paysage /
 * pliable (600-839 dp), grande tablette / bureau (>= 840 dp).
 */
enum class WidthClass { COMPACT, MEDIUM, EXPANDED }

@Immutable
data class WindowInfo(val widthDp: Int, val heightDp: Int) {
    val widthClass: WidthClass = when {
        widthDp < 600 -> WidthClass.COMPACT
        widthDp < 840 -> WidthClass.MEDIUM
        else -> WidthClass.EXPANDED
    }

    /** Rail de navigation latéral au lieu de la barre du bas. */
    val useRail: Boolean get() = widthClass != WidthClass.COMPACT

    /** Petit téléphone : onglets sans libellé pour que tout tienne. */
    val isSmallPhone: Boolean get() = widthDp < 360

    /** Paysage écrasé (téléphone couché) : en-têtes plus compacts. */
    val isShort: Boolean get() = heightDp < 480

    /** Colonnes des listes de cartes (largeur disponible hors rail). */
    val listColumns: Int get() {
        val available = widthDp - if (useRail) 96 else 0
        return when {
            available >= 1240 -> 3
            available >= 680 -> 2
            else -> 1
        }
    }

    val horizontalPadding: Dp get() = if (widthClass == WidthClass.COMPACT) 16.dp else 24.dp

    fun maxContentWidth(columns: Int): Dp = when (columns) {
        1 -> 720.dp
        2 -> 1120.dp
        else -> 1560.dp
    }
}

val LocalWindowInfo = staticCompositionLocalOf { WindowInfo(400, 800) }

@Composable
fun rememberWindowInfo(): WindowInfo {
    val c = LocalConfiguration.current
    return remember(c.screenWidthDp, c.screenHeightDp) { WindowInfo(c.screenWidthDp, c.screenHeightDp) }
}
