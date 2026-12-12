package com.moneole.hub.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.moneole.hub.ui.adaptive.LocalWindowInfo
import com.moneole.hub.ui.theme.LocalBrand
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.ui.theme.subjectColor
import com.moneole.hub.utils.initialOf
import com.moneole.hub.utils.offlineLabel
import com.moneole.hub.utils.syncLabel
import com.moneole.hub.viewmodel.LoadState
import com.moneole.hub.viewmodel.isOffline
import com.moneole.hub.viewmodel.syncedAt

/* ============================== Surfaces ============================== */

/** Ombre douce teintée (clair) ou liseré discret (sombre). */
@Composable
fun Modifier.softCard(shape: RoundedCornerShape = RoundedCornerShape(22.dp), elevation: Dp = 10.dp): Modifier {
    val brand = LocalBrand.current
    val tint = Color(0xFF1E3A8A)
    return if (brand.isDark) {
        this.clip(shape).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    } else {
        this.shadow(elevation, shape, ambientColor = tint.copy(alpha = 0.10f), spotColor = tint.copy(alpha = 0.14f))
            .clip(shape).background(MaterialTheme.colorScheme.surface)
    }
}

/**
 * Carte standard : coins 22, ombre douce, et en option une bande de couleur à gauche
 * (couleur de la matière) pour repérer d'un coup d'œil.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    accent: Color? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .softCard()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(
                if (accent != null) Modifier.drawBehind {
                    drawRect(accent, size = Size(5.dp.toPx(), size.height))
                } else Modifier,
            )
            .padding(contentPadding)
            .then(if (accent != null) Modifier.padding(start = 4.dp) else Modifier),
    ) { content() }
}

/** Bloc en dégradé de marque avec halos lumineux. */
@Composable
fun GradientSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    brush: Brush = LocalBrand.current.hero,
    content: @Composable BoxScope.() -> Unit,
) {
    val brand = LocalBrand.current
    Box(
        modifier
            .clip(shape)
            .background(brush)
            .drawWithCache {
                // Halos calculés une seule fois par taille (pas à chaque image).
                val c1 = Offset(size.width * 0.95f, size.height * 0.05f)
                val r1 = size.width * 0.55f
                val halo1 = Brush.radialGradient(listOf(brand.glow2.copy(alpha = 0.55f), Color.Transparent), center = c1, radius = r1)
                val c2 = Offset(0f, size.height)
                val r2 = size.width * 0.5f
                val halo2 = Brush.radialGradient(listOf(brand.glow1.copy(alpha = 0.40f), Color.Transparent), center = c2, radius = r2)
                onDrawBehind {
                    drawCircle(halo1, radius = r1, center = c1)
                    drawCircle(halo2, radius = r2, center = c2)
                }
            },
        content = content,
    )
}

/** Tuile « verre » à poser sur un fond en dégradé. */
@Composable
fun GlassTile(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.13f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
    ) { content() }
}

/* ============================== Matières & badges ============================== */

@Composable
fun SubjectDot(key: String, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(subjectColor(key)))
}

private fun subjectInitials(name: String): String {
    val words = name.trim().split(Regex("[\\s\\-_/.]+")).filter { it.isNotBlank() && it.length > 1 }
    return when {
        words.isEmpty() -> name.take(2).uppercase()
        words.size == 1 -> words[0].take(2).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

/** Pastille carrée arrondie avec les initiales de la matière, dans sa couleur fixe. */
@Composable
fun SubjectIcon(code: String, name: String, size: Dp = 42.dp) {
    val c = subjectColor(code.ifBlank { name })
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f))
            .background(Brush.linearGradient(listOf(c, c.copy(alpha = 0.72f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            subjectInitials(name.ifBlank { code }),
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.34f).sp,
            maxLines = 1,
        )
    }
}

@Composable
fun StatusBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SubjectBadge(code: String, name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SubjectDot(code.ifBlank { name }, 8.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            name.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 0.6.sp,
            color = subjectColor(code.ifBlank { name }),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, onSeeAll: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(LocalBrand.current.accent))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (onSeeAll != null) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onSeeAll)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f))
                    .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tout voir", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

/* ============================== États ============================== */

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String? = null,
    actionLabel: String? = "Réessayer",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(76.dp).clip(RoundedCornerShape(26.dp)).background(LocalBrand.current.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(36.dp))
        }
        Text(title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        if (!message.isNullOrBlank()) {
            Text(message, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        if (onAction != null && actionLabel != null) {
            PillButton(actionLabel, onAction)
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    EmptyState(Icons.Outlined.ErrorOutline, "Chargement impossible", message, "Réessayer", onRetry)
}

/** Position animée du reflet shimmer, lue uniquement pendant le dessin (aucune recomposition par image). */
@Composable
fun rememberShimmerProgress(): State<Float> {
    val transition = rememberInfiniteTransition(label = "shimmer")
    return transition.animateFloat(
        initialValue = -400f, targetValue = 1200f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX",
    )
}

/** Effet shimmer pour les chargements (pas de spinner bloquant). */
@Composable
fun Modifier.shimmer(progress: State<Float> = rememberShimmerProgress()): Modifier {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surface
    return this.drawBehind {
        val x = progress.value
        drawRect(Brush.linearGradient(listOf(base, highlight, base), start = Offset(x, 0f), end = Offset(x + 400f, 200f)))
    }
}

@Composable
fun ShimmerBlock(modifier: Modifier = Modifier, height: Dp = 16.dp, progress: State<Float> = rememberShimmerProgress()) {
    Box(modifier.height(height).clip(RoundedCornerShape(8.dp)).shimmer(progress))
}

@Composable
fun ShimmerCard() {
    val progress = rememberShimmerProgress()
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).shimmer(progress))
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBlock(Modifier.fillMaxWidth(0.4f), 12.dp, progress)
                ShimmerBlock(Modifier.fillMaxWidth(0.85f), 14.dp, progress)
                ShimmerBlock(Modifier.fillMaxWidth(0.6f), 10.dp, progress)
            }
        }
    }
}

fun LazyListScope.shimmerItems(count: Int = 5) {
    items(count) { ShimmerCard() }
}

@Composable
fun OfflineBanner(syncedAt: Long?) {
    val warning = LocalStatusColors.current.warning
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(warning.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CloudOff, null, tint = warning, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(if (syncedAt != null) offlineLabel(syncedAt) else "Mode hors ligne",
            style = MaterialTheme.typography.labelMedium, color = warning)
    }
}

fun syncText(syncedAt: Long?, refreshing: Boolean) = when {
    refreshing -> "Synchronisation…"
    syncedAt != null -> "Dernière synchro : ${syncLabel(syncedAt).replaceFirstChar { it.lowercase() }}"
    else -> "Pas encore synchronisé"
}

/** Icône Actualiser qui tourne pendant la synchronisation. */
@Composable
fun RefreshIcon(refreshing: Boolean, tint: Color, modifier: Modifier = Modifier) {
    if (refreshing) {
        val t = rememberInfiniteTransition(label = "refresh")
        val angle = t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "angle")
        // Rotation appliquée au niveau du calque : pas de recomposition à chaque image.
        Icon(Icons.Outlined.Refresh, "Actualiser", tint = tint, modifier = modifier.graphicsLayer { rotationZ = angle.value })
    } else {
        Icon(Icons.Outlined.Refresh, "Actualiser", tint = tint, modifier = modifier)
    }
}

@Composable
fun SyncLine(syncedAt: Long?, refreshing: Boolean, onRefresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            syncText(syncedAt, refreshing),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f))
                .clickable(enabled = !refreshing, onClick = onRefresh),
            contentAlignment = Alignment.Center,
        ) {
            RefreshIcon(refreshing, MaterialTheme.colorScheme.secondary, Modifier.size(18.dp))
        }
    }
}

/* ============================== Champs & filtres ============================== */

@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    // Texte tenu localement : la frappe s'affiche immédiatement, le filtrage suit en arrière-plan.
    var text by rememberSaveable { mutableStateOf(query) }
    val update: (String) -> Unit = { text = it; onQueryChange(it) }
    SearchFieldContent(text, update, placeholder, modifier)
}

@Composable
private fun SearchFieldContent(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().softCard(RoundedCornerShape(50), elevation = 6.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close, "Effacer",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onQueryChange("") },
            )
        }
    }
}

/** Pilule de filtre : sélectionnée = dégradé de marque. */
@Composable
fun PillChip(label: String, selected: Boolean, onClick: () -> Unit, dot: String? = null) {
    val brand = LocalBrand.current
    val textColor by animateColorAsState(
        if (selected) Color.White else MaterialTheme.colorScheme.onSurface, label = "chipText",
    )
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .then(
                if (selected) Modifier.background(brand.accent)
                else Modifier.background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (selected) Color.White else subjectColor(dot)))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = textColor, maxLines = 1)
    }
}

/** Rangée de filtres en pilules. key = null pour « Tout ». */
@Composable
fun <K> FilterChipsRow(
    options: List<Pair<K, String>>,
    selected: K,
    onSelect: (K) -> Unit,
    modifier: Modifier = Modifier,
    dotFor: ((K) -> String?)? = null,
) {
    LazyRow(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options.size) { i ->
            val (key, label) = options[i]
            PillChip(label, key == selected, { onSelect(key) }, dotFor?.invoke(key))
        }
    }
}

/** Sélecteur segmenté en pilule (remplace les SegmentedButton). */
@Composable
fun <K> SegmentedPill(options: List<Pair<K, String>>, selected: K, onSelect: (K) -> Unit, modifier: Modifier = Modifier) {
    val brand = LocalBrand.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
    ) {
        options.forEach { (key, label) ->
            val isSel = key == selected
            val color by animateColorAsState(if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, label = "seg")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .then(if (isSel) Modifier.background(brand.accent) else Modifier)
                    .clickable { onSelect(key) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
            }
        }
    }
}

/* ============================== Divers ============================== */

@Composable
fun Avatar(name: String?, photoUrl: String?, size: Dp = 48.dp, ring: Brush? = null) {
    val brand = LocalBrand.current
    val fallback = @Composable {
        Box(
            Modifier.fillMaxSize().clip(CircleShape).background(brand.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(initialOf(name), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.4f).sp)
        }
    }
    Box(
        Modifier.size(size).clip(CircleShape)
            .then(if (ring != null) Modifier.border(BorderStroke(2.5.dp, ring), CircleShape).padding(4.dp) else Modifier)
            .clip(CircleShape),
    ) {
        if (photoUrl.isNullOrBlank()) {
            fallback()
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(photoUrl)
                    .addHeader("Referer", "https://www.ecoledirecte.com/")
                    .crossfade(true)
                    .build(),
                contentDescription = "Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { fallback() },
                error = { fallback() },
            )
        }
    }
}

/** Élément sur toute la largeur de la grille (en-têtes, filtres, états vides…). */
fun LazyStaggeredGridScope.fullItem(
    key: Any? = null,
    contentType: Any? = null,
    content: @Composable LazyStaggeredGridItemScope.() -> Unit,
) = item(key = key, contentType = contentType, span = StaggeredGridItemSpan.FullLine, content = content)

fun LazyStaggeredGridScope.shimmerGridItems(count: Int = 6) {
    items(count, contentType = { "shimmer" }) { ShimmerCard() }
}

/**
 * Liste avec pull-to-refresh qui relance réellement l'appel API, et gestion des états
 * Loading (shimmer) / Empty / Error. [header] reste affiché dans tous les états (recherche, filtres).
 * S'adapte à l'écran : 1 colonne sur téléphone, 2 ou 3 colonnes de cartes sur tablette.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> RefreshableList(
    state: LoadState<T>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    emptyIcon: ImageVector,
    modifier: Modifier = Modifier,
    header: (LazyStaggeredGridScope.() -> Unit)? = null,
    noResult: Boolean = false,
    noResultText: String = "Aucun résultat pour ces filtres.",
    singleColumn: Boolean = false,
    content: LazyStaggeredGridScope.(T) -> Unit,
) {
    val window = LocalWindowInfo.current
    val columns = if (singleColumn) 1 else window.listColumns
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            modifier = Modifier.fillMaxHeight().widthIn(max = window.maxContentWidth(columns)).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = window.horizontalPadding, end = window.horizontalPadding, top = 4.dp, bottom = 28.dp,
            ),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isOffline) fullItem(key = "offline") { OfflineBanner(state.syncedAt) }
            header?.invoke(this)
            when (state) {
                LoadState.Loading -> shimmerGridItems(if (columns > 1) 6 else 5)
                is LoadState.Error -> fullItem(key = "error") { ErrorState(state.message, onRefresh) }
                is LoadState.Empty -> fullItem(key = "empty") {
                    EmptyState(emptyIcon, state.message, "Tire vers le bas pour actualiser.", "Réessayer", onRefresh)
                }
                is LoadState.Success -> {
                    if (noResult) fullItem(key = "noresult") { EmptyState(Icons.Outlined.Search, noResultText, null, null, null) }
                    else content(state.data)
                }
            }
        }
    }
}

fun Modifier.contentWidth(): Modifier = this.widthIn(max = 720.dp).fillMaxWidth()

@Composable
fun LabelValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ClickableRow(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) { content() }
}

/** Bouton principal en dégradé. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val brand = LocalBrand.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier.fillMaxWidth().height(56.dp)
            .then(if (enabled) Modifier.shadow(14.dp, shape, spotColor = Color(0xFF4F46E5), ambientColor = Color(0xFF4F46E5)) else Modifier)
            .clip(shape)
            .background(if (enabled) brand.accent else SolidColor(MaterialTheme.colorScheme.surfaceVariant))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(LocalBrand.current.accent).clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 11.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/** Icône dans un carré arrondi coloré (menus, paramètres). */
@Composable
fun IconTile(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}
