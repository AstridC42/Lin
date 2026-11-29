package com.lin.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.lin.agent.R

/**
 * The header every screen except the conversation shares: a large title that folds into the bar
 * as the page scrolls, on the page's own background rather than a tinted slab.
 *
 * One component, so a screen cannot drift from the others. The expanded title is the readable
 * sans, the folded one is the pixel face, which is the only place a screen title wears it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LinTopBar(
  title: String,
  scroll: TopAppBarScrollBehavior,
  onBack: (() -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
) {
  MediumTopAppBar(
    title = { Text(title, maxLines = 1) },
    navigationIcon = {
      if (onBack != null) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
      }
    },
    actions = actions,
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
      ),
    scrollBehavior = scroll,
  )
}

/** The scroll behaviour [LinTopBar] folds with; the Scaffold needs its nested-scroll connection. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberBarScroll(): TopAppBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

/**
 * The one card every settings page and list screen uses: a soft panel with a hairline edge,
 * rather than the default tonal slab, so groups read as groups on both themes.
 */
@Composable
internal fun LinCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    content = content,
  )
}
