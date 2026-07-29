package org.torproject.vpn.ui.appsearch

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH
import android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL
import android.speech.RecognizerIntent.EXTRA_RESULTS
import android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.torproject.vpn.R
import org.torproject.vpn.database.app.App
import org.torproject.vpn.extensions.emptyPagingItems
import org.torproject.vpn.ui.appsearch.model.AppSearchViewModel
import org.torproject.vpn.ui.composable.AppListItem
import org.torproject.vpn.ui.composable.CategoryHeader
import org.torproject.vpn.ui.preview.AppPreviewProvider
import org.torproject.vpn.ui.preview.ThemePreviewProvider
import org.torproject.vpn.utils.hideKeyboard
import org.torproject.vpn.utils.showKeyboard
import kotlin.random.Random

@Composable
fun AppSearchScreen(
    onNavigateUp: () -> Unit,
    onNavigateToAppDetail: (packageName: String) -> Unit,
    viewModel: AppSearchViewModel = viewModel()
) {
    val searchResults = viewModel.searchResults.collectAsLazyPagingItems()
    val searchQueries by viewModel.searchQueries.collectAsStateWithLifecycle()

    ScreenContent(
        onNavigateUp = onNavigateUp,
        searchResults = searchResults,
        searchQueries = searchQueries,
        onSearch = { query -> viewModel.search(query) },
        onNavigateToAppDetail = onNavigateToAppDetail,
        onSaveSearchQuery = { query -> viewModel.saveSearchQuery(query) },
        onUpdateRoutingStatus = { packageName, enabled ->
            viewModel.updateRouting(packageName, enabled)
        }
    )
}

@Composable
fun ScreenContent(
    onNavigateUp: () -> Unit = {},
    searchResults: LazyPagingItems<App> = emptyPagingItems(),
    searchQueries: List<String> = emptyList(),
    onSearch: (String) -> Unit = {},
    onNavigateToAppDetail: (packageName: String) -> Unit = {},
    onUpdateRoutingStatus: (packageName: String, enabled: Boolean) -> Unit = { _, _ -> },
    onSaveSearchQuery: (query: String) -> Unit = {}
) {
    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState()
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    val context = LocalContext.current

    val isVoiceInputAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    LaunchedEffect(key1 = textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collectLatest { query -> onSearch(query) }
    }

    LaunchedEffect(key1 = Unit) {
        awaitFrame()
        focusRequester.requestFocus()
    }

    fun onRequestSearch(rawQuery: String) {
        val query = rawQuery.trim()
        textFieldState.setTextAndPlaceCursorAtEnd(query)
        coroutineScope.launch {
            focusManager.clearFocus()
        }
        onSearch(rawQuery)
        onSaveSearchQuery(rawQuery)
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val query = result.data?.getStringArrayListExtra(EXTRA_RESULTS)?.firstOrNull()
            if (!query.isNullOrBlank()) onRequestSearch(query)
        }
    }

    fun onRequestVoiceSearch() {
        Intent(ACTION_RECOGNIZE_SPEECH).also { intent ->
            intent.putExtra(EXTRA_LANGUAGE_MODEL, LANGUAGE_MODEL_FREE_FORM)
            speechLauncher.launch(intent)
        }
    }

    val inputField = @Composable {
        SearchBarDefaults.InputField(
            modifier = Modifier
                .focusRequester(focusRequester)
                .onFocusEvent {
                    // This needs to be done as AppBarWithSearch seems to be blocking keyboard
                    // unless we also use Expanded variants in conjunction which doesn't allow
                    // customizing search bar with in it
                    if (it.hasFocus) showKeyboard(view, context) else hideKeyboard(view, context)
                },
            searchBarState = searchBarState,
            textFieldState = textFieldState,
            onSearch = { query -> onRequestSearch(query) },
            placeholder = {
                Text(
                    text = stringResource(R.string.search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                IconButton(onClick = onNavigateUp) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_left),
                        contentDescription = stringResource(R.string.accessibility_back_button)
                    )
                }
            },
            trailingIcon = {
                if (textFieldState.text.isNotBlank()) {
                    IconButton(
                        onClick = {
                            textFieldState.clearText()
                            focusRequester.requestFocus()
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_x),
                            contentDescription = stringResource(R.string.action_clear)
                        )
                    }
                } else {
                    if (isVoiceInputAvailable) {
                        IconButton(onClick = ::onRequestVoiceSearch) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mic),
                                contentDescription = stringResource(R.string.voice_recognition)
                            )
                        }
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            AppBarWithSearch(state = searchBarState, inputField = inputField)
        }
    ) { paddingValues ->
        when {
            textFieldState.text.isBlank() -> {
                // We aren't searching for anything but have past search queries
                if (searchQueries.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        CategoryHeader(
                            category = stringResource(R.string.category_header_recent)
                        )

                        searchQueries.forEach { query ->
                            ListItem(
                                leadingContent = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_history),
                                        contentDescription = null
                                    )
                                },
                                content = {
                                    Text(
                                        text = query,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = { onRequestSearch(query) }
                            )
                        }
                    }
                } else {
                    // Nothing to show
                }
            }

            else -> {
                if (searchResults.itemSnapshotList.isEmpty()) {
                    // We are searching for something but have no matching results
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(
                            dimensionResource(R.dimen.compact_padding),
                            Alignment.CenterVertically
                        )
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_binoculars),
                            contentDescription = null
                        )
                        Text(
                            text = stringResource(R.string.search_error_title),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.search_error_message),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = paddingValues.calculateTopPadding()),
                        contentPadding = PaddingValues(
                            bottom = paddingValues.calculateBottomPadding()
                        )
                    ) {
                        item {
                            CategoryHeader(
                                category = stringResource(R.string.category_header_results)
                            )
                        }
                        items(
                            count = searchResults.itemCount,
                            key = searchResults.itemKey { it.packageName }
                        ) { index ->
                            searchResults[index]?.let { app ->
                                AppListItem(
                                    app = app,
                                    onClick = {
                                        onSaveSearchQuery(app.name)
                                        onNavigateToAppDetail(app.packageName)
                                    },
                                    onRoutingToggled = { enabled ->
                                        onUpdateRoutingStatus(app.packageName, enabled)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppSearchScreenResultsPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val apps = List(15) { app.copy(packageName = Random.nextInt().toString()) }
    val results = MutableStateFlow(PagingData.from(apps)).collectAsLazyPagingItems()
    ScreenContent(
        searchResults = results
    )
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun AppSearchScreenNoResultsPreview() {
    val results = MutableStateFlow(PagingData.from(emptyList<App>())).collectAsLazyPagingItems()
    ScreenContent(
        searchResults = results
    )
}
