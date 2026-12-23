package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalChoreDuelColors

@Composable
fun TugOfWarBar(
    partnerAName: String,
    partnerBName: String,
    partnerAScore: Int,
    partnerBScore: Int,
    modifier: Modifier = Modifier,
    barHeight: Dp = 14.dp,
    partnerAColor: Color = LocalChoreDuelColors.current.partnerA,
    partnerBColor: Color = LocalChoreDuelColors.current.partnerB,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showLabels: Boolean = true
) {
    val total = partnerAScore + partnerBScore
    val targetFraction = if (total == 0) 0.5f else (partnerAScore.toFloat() / total.toFloat()).coerceIn(0.04f, 0.96f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "tug_of_war_fraction"
    )
    val aPct = if (total == 0) 50 else ((partnerAScore * 100f) / total).toInt().coerceIn(0, 100)
    val bPct = if (total == 0) 50 else (100 - aPct).coerceIn(0, 100)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(CircleShape)
                .background(partnerBColor)
        ) {
            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFraction)
                        .clip(
                            RoundedCornerShape(
                                topStart = barHeight,
                                bottomStart = barHeight,
                                topEnd = if (total == 0 || animatedFraction in 0.05f..0.95f) 4.dp else barHeight,
                                bottomEnd = if (total == 0 || animatedFraction in 0.05f..0.95f) 4.dp else barHeight
                            )
                        )
                        .background(partnerAColor)
                )
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                )
            }
        }

        if (showLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$partnerAName · $aPct%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = partnerAColor
                )
                if (total > 0) {
                    val margin = kotlin.math.abs(partnerAScore - partnerBScore)
                    val status = when {
                        partnerAScore > partnerBScore -> "$partnerAName +$margin"
                        partnerBScore > partnerAScore -> "$partnerBName +$margin"
                        else -> "Tied!"
                    }
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor
                    )
                } else {
                    Text(
                        text = "Even start",
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor
                    )
                }
                Text(
                    text = "$bPct% · $partnerBName",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = partnerBColor
                )
            }
        }
    }
}
