/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for PremiumPlansScreen.kt
 */

package com.musically.studio.ui.screens

import timber.log.Timber

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musically.studio.ui.MainViewModel
import com.musically.studio.ui.*
import com.musically.studio.ui.components.core.FaqAccordionItem
import com.musically.studio.ui.components.core.FeatureHighlightRow
import com.musically.studio.ui.components.premium.PlanCard
import com.musically.studio.ui.components.premium.PremiumFooter
import com.musically.studio.ui.components.premium.PremiumHeroHeader
import com.musically.studio.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumPlansScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    val currentProductId by viewModel.currentProductId.collectAsStateWithLifecycle()
    val billingDetails by viewModel.billingProductDetails.collectAsStateWithLifecycle(initialValue = emptyList())

    var dynamicSubscriptionTiers by remember { mutableStateOf(emptyList<SubscriptionTier>()) }
    var dynamicFaqItems by remember { mutableStateOf(emptyList<FaqItem>()) }
    var dynamicFeatureHighlights by remember { mutableStateOf(emptyList<FeatureHighlight>()) }

    LaunchedEffect(billingDetails) {
        if (billingDetails.isNotEmpty()) {
            dynamicSubscriptionTiers = billingDetails.map {
                SubscriptionTier(
                    productId = it.productId,
                    name = it.name,
                    price = it.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice ?: "$9",
                    features = listOf("Unlimited generations", "High quality audio", "Commercial use"),
                    badge = if (it.productId == "monthly_pro") "MOST POPULAR" else null,
                    isHighlighted = it.productId == "monthly_pro"
                )
            }
        } else {
            dynamicSubscriptionTiers = listOf(
                SubscriptionTier(
                    productId = "monthly_pro",
                    name = "Pro",
                    price = "$9",
                    features = listOf("Unlimited generations", "High quality audio", "Commercial use"),
                    badge = "MOST POPULAR",
                    isHighlighted = true
                )
            )
        }
        dynamicFaqItems = listOf(
            FaqItem("What is Premium?", "Unlock all features.")
        )
        dynamicFeatureHighlights = listOf(
            FeatureHighlight(Icons.Default.Star, "High Quality", "Better audio quality.")
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Mave Premium",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(
                start = MaveSpacing().medium,
                end = MaveSpacing().medium,
                top = MaveSpacing().large,
                bottom = 120.dp // clearance for mini-player
            ),
            verticalArrangement = Arrangement.spacedBy(MaveSpacing().medium),
            horizontalArrangement = Arrangement.spacedBy(MaveSpacing().medium)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                PremiumHeroHeader(isPremium = isPremium)
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Choose Your Plan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { heading() }
                )
            }

            items(dynamicSubscriptionTiers, key = { it.productId }) { tier ->
                PlanCard(
                    planName = tier.name,
                    price = tier.price,
                    billingPeriod = tier.billingPeriod,
                    features = tier.features,
                    badge = tier.badge,
                    isHighlighted = tier.isHighlighted,
                    isCurrentPlan = isPremium && tier.productId == currentProductId,
                    isLoading = isLoading,
                    onSelectClick = {
                        activity?.let { viewModel.launchBillingFlow(it, tier.productId) }
                    },
                    onAutomatedKitesurfClick = {
                        viewModel.executeCloudflareKitesurfAutomatedPayment(tier.productId) { success, txOrError ->
                            if (success) {
                                Timber.d("Cloudflare Kitesurf Automated Payment Succeeded: tx=$txOrError")
                            } else {
                                Timber.e("Cloudflare Kitesurf Automated Payment Failed: $txOrError")
                            }
                        }
                    }
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(modifier = Modifier.height(MaveSpacing().large))
                Text(
                    text = "What You Unlock",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { heading() }
                )
                Spacer(modifier = Modifier.height(MaveSpacing().medium))
            }

            items(dynamicFeatureHighlights, key = { it.title }) { highlight ->
                FeatureHighlightRow(highlight = highlight)
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(modifier = Modifier.height(MaveSpacing().large))
                Text(
                    text = "Common Questions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { heading() }
                )
                Spacer(modifier = Modifier.height(MaveSpacing().small))
            }

            items(dynamicFaqItems, key = { it.question }) { faq ->
                FaqAccordionItem(faq = faq)
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                PremiumFooter(
                    isPremium = isPremium,
                    onManageSubscription = { viewModel.launchStripePortal() },
                    onRestorePurchases = { viewModel.restorePurchases() }
                )
            }
        }
    }
}
