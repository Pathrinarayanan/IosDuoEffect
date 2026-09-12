package com.duomotion.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duomotion.demo.CardScreen
import com.duomotion.demo.DemoPalette
import com.duomotion.demo.FoldScreen
import com.duomotion.demo.ShowcaseScreen
import com.duomotion.demo.SimpleScreen
import com.duomotion.demo.TunerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = DemoColorScheme) {
                DemoHost()
            }
        }
    }
}

private enum class Demo(val label: String) {
    Music("Music"),
    Fold("Fold"),
    Showcase("Scene"),
    Card("Card"),
    Simple("Wrap"),
    Tuner("Tune"),
}

@Composable
private fun DemoHost() {
    var current by remember { mutableStateOf(Demo.Music) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DemoPalette.Void),
    ) {
        when (current) {
            Demo.Music -> MusicPlayerScreen(Modifier.fillMaxSize())
            Demo.Fold -> FoldScreen(Modifier.fillMaxSize())
            Demo.Showcase -> ShowcaseScreen(Modifier.fillMaxSize())
            Demo.Card -> CardScreen(Modifier.fillMaxSize())
            Demo.Simple -> SimpleScreen(Modifier.fillMaxSize())
            // The tuner owns the whole height, so it keeps clear of the status bar itself.
            Demo.Tuner -> TunerScreen(Modifier.fillMaxSize().statusBarsPadding())
        }

        DemoSwitcher(
            current = current,
            onSelect = { current = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        )
    }
}

/** A floating pill rather than a solid bar, so it never hides the effect behind it. */
@Composable
private fun DemoSwitcher(
    current: Demo,
    onSelect: (Demo) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(DemoPalette.Void.copy(alpha = 0.82f))
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
    ) {
        Demo.entries.forEach { demo ->
            val selected = demo == current
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (selected) DemoPalette.Violet else androidx.compose.ui.graphics.Color.Transparent,
                    )
                    .selectable(selected = selected, onClick = { onSelect(demo) })
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = demo.label,
                    color = if (selected) DemoPalette.Paper else DemoPalette.Muted,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    // Six destinations will not fit a phone width unless each stays on one
                    // line; the row scrolls instead of wrapping.
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private val DemoColorScheme = darkColorScheme(
    primary = DemoPalette.Violet,
    secondary = DemoPalette.Cyan,
    background = DemoPalette.Void,
    surface = DemoPalette.Ink,
    onBackground = DemoPalette.Paper,
    onSurface = DemoPalette.Paper,
)

@Suppress("unused")
private fun Modifier.unusedFullWidth(): Modifier = fillMaxWidth()
