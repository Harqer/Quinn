/**
 * @AtomicLevel: Organism
 * @SemanticPurpose: Android Component for PlanCard.kt
 */

package com.musically.studio.ui.components.premium
import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import com.musically.studio.ui.components.premium.PlanFeatureRow
import com.musically.studio.ui.components.premium.PlanCtaButton
import com.musically.studio.ui.theme.*

@Composable
fun PlanCard(
    planName: String,
    price: String,
    billingPeriod: String,
    features: List<String>,
    badge: String? = null,
    isHighlighted: Boolean = false,
    isCurrentPlan: Boolean = false,
    isLoading: Boolean = false,
    onSelectClick: () -> Unit = {},
    onAutomatedKitesurfClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    style: Style = Style,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val styleState = rememberUpdatedStyleState(interactionSource) {}

    val cardColor = if (isHighlighted) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainer
    val borderColor = if (isHighlighted) MaterialTheme.colorScheme.primary else Color.Transparent
    val borderWidth = if (isHighlighted) 2.dp else 0.dp

    val cardA11yDescription = "$planName plan, $price. " + (badge?.let { "$it. " } ?: "") +
        (if (isCurrentPlan) "This is your current plan." else "Tap to subscribe.")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = cardA11yDescription }
            ,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(borderWidth, borderColor),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isHighlighted) 8.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.primary).padding(horizontal = 8.dp, vertical = 3.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isHighlighted) Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(text = planName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }

            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = price, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                Text(text = billingPeriod, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
            }

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
            Spacer(modifier = Modifier.height(4.dp))

            features.forEach { feature -> PlanFeatureRow(feature = feature) }

            Spacer(modifier = Modifier.height(8.dp))

            PlanCtaButton(
                planName = planName,
                isHighlighted = isHighlighted,
                isCurrentPlan = isCurrentPlan,
                isLoading = isLoading,
                onSelectClick = onSelectClick
            )

            if (!isCurrentPlan) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onAutomatedKitesurfClick,
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Instant Kitesurf Pay",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
