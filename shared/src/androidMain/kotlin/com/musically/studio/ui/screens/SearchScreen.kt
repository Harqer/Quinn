/**
 * @AtomicLevel: Template/Page
 * @SemanticPurpose: Android Component for SearchScreen.kt
 */

package com.musically.studio.ui.screens
import androidx.compose.material3.MaterialTheme

import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.musically.studio.ui.theme.FormFactorPreviews

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.musically.studio.ui.MainViewModel
import com.musically.studio.ui.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musically.studio.ui.components.camera.SearchCategoryGrid
import com.musically.studio.ui.components.camera.SearchResultsGrid
import com.musically.studio.ui.components.feed.SearchTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    onNavigateToCamera: () -> Unit,
    onNavigateToCategory: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToSettings: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    val colors = listOf(
        androidx.compose.ui.graphics.Color(0xFFFF5722), androidx.compose.ui.graphics.Color(0xFF4CAF50), androidx.compose.ui.graphics.Color(0xFFE91E63), androidx.compose.ui.graphics.Color(0xFF2196F3),
        androidx.compose.ui.graphics.Color(0xFFFFC107), androidx.compose.ui.graphics.Color(0xFF7B1FA2), androidx.compose.ui.graphics.Color(0xFF00BCD4), androidx.compose.ui.graphics.Color(0xFF8BC34A),
        androidx.compose.ui.graphics.Color(0xFFCDDC39), androidx.compose.ui.graphics.Color(0xFFFF9800), androidx.compose.ui.graphics.Color(0xFF673AB7), androidx.compose.ui.graphics.Color(0xFF3F51B5)
    )

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            SearchTopBar(
                scrollBehavior = scrollBehavior,
                onNavigateToSettings = onNavigateToSettings
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { 
                        query = it
                        viewModel.searchCatalog(it)
                    },
                    placeholder = { Text("What do you want to listen to?", color = Color.Black.copy(alpha = 0.6f)) },
                    leadingIcon = { 
                        Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.Black)
                    },
                    trailingIcon = null,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (query.isEmpty()) {
                    Text(
                        text = "Browse all",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(top = 16.dp, bottom = 16.dp)
                    )
                    
                    SearchCategoryGrid(
                        categories = categories,
                        colors = colors,
                        contentPadding = PaddingValues(bottom = paddingValues.calculateBottomPadding() + 100.dp),
                        onNavigateToCategory = onNavigateToCategory
                    )
                } else {
                    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
                    
                    Text(
                        text = "Search results for \"$query\"",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(top = 16.dp, bottom = 16.dp)
                    )
                    
                    if (searchResults.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(top = 32.dp), contentAlignment = Alignment.TopCenter) {
                            Text("No tracks found", color = Color.White.copy(alpha = 0.7f))
                        }
                    } else {
                        SearchResultsGrid(
                            filteredResults = searchResults,
                            contentPadding = PaddingValues(bottom = paddingValues.calculateBottomPadding() + 100.dp),
                            onPlayTrack = { viewModel.playTrack(it) },
                            onNavigateToAlbum = onNavigateToAlbum
                        )
                    }
                }
            }
        }
    }
}

@FormFactorPreviews
@Composable
fun SearchScreenPreview() {
    MaterialTheme {
        SearchScreen(
            viewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
            onNavigateToCamera = {},
            onNavigateToCategory = {},
            onNavigateToAlbum = {}
        )
    }
}
