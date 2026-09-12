package com.duomotion.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duomotion.compose.DuoEffect
import com.duomotion.core.config.DuoConfig

/**
 * The zero-effort case.
 *
 * An ordinary screen that knows nothing about DuoMotion, wrapped in `DuoEffect { }`. This
 * is the whole developer-facing promise: no rewrite, no layer annotations, no sensor code.
 */
@Composable
fun SimpleScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DemoPalette.DeepNavy, DemoPalette.Void))),
        contentAlignment = Alignment.Center,
    ) {
        DuoEffect(config = DuoConfig.Pronounced) {
            OrdinaryContent()
        }
    }
}

/** Deliberately plain: nothing in here references the SDK. */
@Composable
private fun OrdinaryContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(listOf(DemoPalette.Violet, DemoPalette.Cyan)),
                ),
        )
        Text(
            text = "An ordinary screen",
            color = DemoPalette.Paper,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "This content has no idea DuoMotion exists. It is wrapped in " +
                "DuoEffect { } and nothing else changed.",
            color = DemoPalette.Muted,
            fontSize = 14.sp,
            lineHeight = 21.sp,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            listOf(DemoPalette.Gold, DemoPalette.Rose, DemoPalette.Cyan)[index]
                                .copy(alpha = 0.85f),
                        ),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(DemoPalette.Paper)
                    .padding(horizontal = 22.dp, vertical = 11.dp),
            ) {
                Text("Add", color = DemoPalette.Ink, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
