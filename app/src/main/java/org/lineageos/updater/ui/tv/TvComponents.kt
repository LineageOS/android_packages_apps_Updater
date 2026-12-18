/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.updater.ui.tv

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Android TV design guidelines: keep content within the overscan safe area, 5% of the
 * screen on each side (48dp x 27dp on a 960dp x 540dp TV).
 */
private val OverscanHorizontal = 48.dp
private val OverscanVertical = 27.dp
private val PaneSpacing = 48.dp

private const val FOCUSED_SCALE = 1.02f
private const val DISABLED_ALPHA = 0.38f

/* Row text sizes close to TV Settings' */
@Composable
internal fun TvTitleStyle() = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp)

@Composable
internal fun TvSummaryStyle() = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)

/** Whether the app runs on a TV, where it uses the TV layout. */
@Composable
fun isTelevision(): Boolean {
    val uiMode = LocalConfiguration.current.uiMode
    return (uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
}

/**
 * TV Settings like layout: a title and information on the start side, and the focusable
 * content on the end side.
 */
@Composable
fun TvTwoPaneScaffold(
    title: String,
    start: @Composable ColumnScope.() -> Unit,
    end: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = OverscanHorizontal, vertical = OverscanVertical),
        ) {
            Column(
                modifier = Modifier
                    .weight(0.4f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.size(24.dp))
                start()
            }
            Spacer(modifier = Modifier.width(PaneSpacing))
            Box(
                modifier = Modifier
                    .weight(0.6f)
                    .fillMaxHeight(),
            ) {
                end()
            }
        }
    }
}

/** A focusable row of the end pane, highlighted when focused like TV Settings' rows. */
@Composable
fun TvListItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused) FOCUSED_SCALE else 1f,
        label = "TvListItemScale",
    )
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (focused) colors.inverseSurface else Color.Transparent,
        contentColor = if (focused) colors.inverseOnSurface else colors.onSurface,
        interactionSource = interactionSource,
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                icon?.invoke()
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = TvTitleStyle())
                    if (!summary.isNullOrEmpty()) {
                        CompositionLocalProvider(
                            LocalContentColor provides LocalContentColor.current.copy(alpha = 0.8f)
                        ) {
                            Text(text = summary, style = TvSummaryStyle())
                        }
                    }
                }
                trailing?.invoke()
            }
            below?.invoke(this)
        }
    }
}

/** Text of the end pane that is not focusable, such as an empty state. */
@Composable
fun TvMessage(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = TvTitleStyle(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!description.isNullOrEmpty()) {
            Text(
                text = description,
                style = TvSummaryStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
