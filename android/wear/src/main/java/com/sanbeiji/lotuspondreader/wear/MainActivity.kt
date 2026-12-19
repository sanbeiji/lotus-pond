package com.sanbeiji.lotuspondreader.wear

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.*
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.InputDevice
import androidx.wear.compose.foundation.rememberSwipeToDismissBoxState
import androidx.wear.compose.foundation.SwipeToDismissValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.sanbeiji.lotuspondreader.wear.models.HistoryItem
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity(), MessageClient.OnMessageReceivedListener, DataClient.OnDataChangedListener {

    private var phoneNodeId: String? = null
    
    // States for Compose
    private val isLoading = mutableStateOf(true)
    private val historyList = mutableStateOf<List<HistoryItem>>(emptyList())
    private val selectedStory = mutableStateOf<HistoryItem?>(null)
    private val errorMessage = mutableStateOf<String?>(null)
    private val isGeneratingStory = mutableStateOf(false)

    // Hoisted list states
    private val homeListState = ScalingLazyListState()
    private val readingListState = ScalingLazyListState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Register Wearable Message & Data Listeners
        Wearable.getMessageClient(this).addListener(this)
        Wearable.getDataClient(this).addListener(this)

        // Find connected phone node
        findPhoneNode {
            fetchHistoryFromDataClient()
        }

        setContent {
            WearAppTheme {
                MainLayout()
            }
        }
    }

    private fun findPhoneNode(onReady: () -> Unit = {}) {
        Wearable.getNodeClient(this).connectedNodes
            .addOnSuccessListener { nodes ->
                val node = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull()
                if (node != null) {
                    phoneNodeId = node.id
                    Log.d("WearMainActivity", "Found phone node: ${node.displayName} (id: ${node.id})")
                    onReady()
                } else {
                    Log.e("WearMainActivity", "No paired phone node found.")
                    errorMessage.value = "Cannot connect to phone. Make sure Bluetooth is on."
                    isLoading.value = false
                }
            }
            .addOnFailureListener { e ->
                Log.e("WearMainActivity", "Failed to search connected nodes", e)
                errorMessage.value = "Connection check failed: ${e.localizedMessage}"
                isLoading.value = false
            }
    }

    private fun fetchHistory() {
        val node = phoneNodeId
        if (node == null) {
            findPhoneNode { fetchHistory() }
            return
        }
        isLoading.value = true
        errorMessage.value = null

        Wearable.getMessageClient(this)
            .sendMessage(node, "/fetch_history", ByteArray(0))
            .addOnFailureListener { e ->
                Log.e("WearMainActivity", "Failed to send fetch request", e)
                errorMessage.value = "Sync request failed. Try again."
                isLoading.value = false
            }
    }

    private fun fetchHistoryFromDataClient() {
        isLoading.value = true
        errorMessage.value = null

        Wearable.getDataClient(this).getDataItem(
            android.net.Uri.parse("wear://*/history")
        ).addOnSuccessListener { dataItem ->
            if (dataItem != null) {
                try {
                    val dataMap = DataMapItem.fromDataItem(dataItem).dataMap
                    val jsonStr = dataMap.getString("history_json") ?: "[]"
                    val list = Json.decodeFromString<List<HistoryItem>>(jsonStr)
                    historyList.value = list
                    errorMessage.value = null
                    isLoading.value = false
                    Log.d("WearMainActivity", "Successfully loaded initial history from DataClient cache.")
                } catch (e: Exception) {
                    Log.e("WearMainActivity", "Error parsing initial history DataItem, falling back", e)
                    fetchHistory()
                }
            } else {
                Log.d("WearMainActivity", "No history DataItem cached yet, fetching via message")
                fetchHistory()
            }
        }.addOnFailureListener { e ->
            Log.e("WearMainActivity", "Failed to get initial history DataItem, falling back", e)
            fetchHistory()
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        Log.d("WearMainActivity", "onDataChanged triggered, events count: ${dataEvents.count}")
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == "/history") {
                try {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val jsonStr = dataMap.getString("history_json") ?: "[]"
                    val list = Json.decodeFromString<List<HistoryItem>>(jsonStr)
                    
                    val oldIds = historyList.value.map { it.id }.toSet()
                    val newStory = if (isGeneratingStory.value) {
                        if (oldIds.isEmpty()) list.firstOrNull() else list.firstOrNull { it.id !in oldIds }
                    } else {
                        null
                    }

                    historyList.value = list
                    errorMessage.value = null
                    isLoading.value = false
                    isGeneratingStory.value = false
                    Log.d("WearMainActivity", "Real-time history list synced: ${list.size} stories.")

                    if (newStory != null) {
                        selectedStory.value = newStory
                    } else {
                        // If a story is currently being read, make sure to update its reference from the fresh list
                        val currentSelected = selectedStory.value
                        if (currentSelected != null) {
                            selectedStory.value = list.firstOrNull { it.id == currentSelected.id } ?: currentSelected
                        }
                    }
                } catch (e: Exception) {
                    Log.e("WearMainActivity", "Error decoding real-time history payload", e)
                    errorMessage.value = "Data format error from phone."
                    isLoading.value = false
                }
            }
        }
    }

    private fun generateStory() {
        val node = phoneNodeId
        if (node == null) {
            errorMessage.value = "No phone connected to generate."
            return
        }
        isLoading.value = true
        isGeneratingStory.value = true
        errorMessage.value = null

        Wearable.getMessageClient(this)
            .sendMessage(node, "/generate_story", ByteArray(0))
            .addOnFailureListener { e ->
                Log.e("WearMainActivity", "Failed to send generate request", e)
                errorMessage.value = "Failed to start generation."
                isGeneratingStory.value = false
                isLoading.value = false
            }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        Log.d("WearMainActivity", "Message received path: ${messageEvent.path}")
        when (messageEvent.path) {
            "/history_response" -> {
                try {
                    val jsonStr = String(messageEvent.data)
                    val list = Json.decodeFromString<List<HistoryItem>>(jsonStr)
                    
                    val oldIds = historyList.value.map { it.id }.toSet()
                    val newStory = if (isGeneratingStory.value) {
                        if (oldIds.isEmpty()) list.firstOrNull() else list.firstOrNull { it.id !in oldIds }
                    } else {
                        null
                    }

                    historyList.value = list
                    errorMessage.value = null
                    isLoading.value = false
                    isGeneratingStory.value = false
                    
                    if (newStory != null) {
                        selectedStory.value = newStory
                    } else {
                        // If a story is currently being read, make sure to update its reference from the fresh list
                        val currentSelected = selectedStory.value
                        if (currentSelected != null) {
                            selectedStory.value = list.firstOrNull { it.id == currentSelected.id } ?: currentSelected
                        }
                    }
                } catch (e: Exception) {
                    Log.e("WearMainActivity", "Error decoding history payload", e)
                    errorMessage.value = "Data format error from phone."
                    isLoading.value = false
                }
            }
            "/error_response" -> {
                val errorMsg = String(messageEvent.data)
                errorMessage.value = errorMsg
                isGeneratingStory.value = false
                isLoading.value = false
            }
        }
    }

    @Composable
    fun MainLayout() {
        val story = selectedStory.value
        val state = rememberSwipeToDismissBoxState()

        if (story != null) {
            // SwipeToDismissBox provides native WearOS swipe right to dismiss
            SwipeToDismissBox(
                state = state,
                onDismissed = { selectedStory.value = null }
            ) { isBackground ->
                if (!isBackground) {
                    ReadingScreen(story = story)
                }
            }
            
            // Sync swipe dismissal state
            LaunchedEffect(state.currentValue) {
                if (state.currentValue == SwipeToDismissValue.Dismissed) {
                    selectedStory.value = null
                    state.snapTo(SwipeToDismissValue.Default)
                }
            }
        } else {
            HomeScreen()
        }
    }

    @Composable
    fun HomeScreen() {
        val loading = isLoading.value
        val err = errorMessage.value
        val list = historyList.value

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(36.dp),
                        indicatorColor = MaterialTheme.colors.primary,
                        trackColor = MaterialTheme.colors.surface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Syncing stories...",
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colors.onBackground.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            } else if (err != null) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Connection Issue",
                        style = MaterialTheme.typography.title3,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colors.error
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.caption1,
                        color = MaterialTheme.colors.onBackground.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CompactChip(
                        onClick = { fetchHistory() },
                        colors = ChipDefaults.primaryChipColors(),
                        label = { Text("Retry") }
                    )
                }
            } else if (list.isEmpty()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(MaterialTheme.colors.primaryVariant, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "蓮",
                            fontFamily = WearIansuiFontFamily,
                            fontSize = 18.sp,
                            color = MaterialTheme.colors.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Lotus Pond",
                        style = MaterialTheme.typography.title3,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colors.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "No saved stories yet.",
                        style = MaterialTheme.typography.caption1,
                        color = MaterialTheme.colors.onBackground.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Chip(
                        onClick = { generateStory() },
                        shape = CircleShape,
                        label = { Text("New Story", textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold) },
                        colors = ChipDefaults.primaryChipColors()
                    )
                }
            } else {
                StoryListScreen(list = list)
            }
        }
    }

    @Composable
    fun StoryListScreen(list: List<HistoryItem>) {
        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = homeListState) }
        ) {
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = homeListState,
                contentPadding = PaddingValues(top = 30.dp, bottom = 30.dp, start = 12.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(MaterialTheme.colors.primaryVariant, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "蓮",
                                fontFamily = WearIansuiFontFamily,
                                fontSize = 15.sp,
                                color = MaterialTheme.colors.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Lotus Pond",
                            style = MaterialTheme.typography.title3,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colors.onBackground
                        )
                    }
                }

                item {
                    Chip(
                        onClick = { generateStory() },
                        shape = CircleShape,
                        label = {
                            Text(
                                text = "+ New Story",
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        },
                        colors = ChipDefaults.primaryChipColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                    )
                }

                items(list) { item ->
                    Chip(
                        onClick = { selectedStory.value = item },
                        shape = RoundedCornerShape(22.dp),
                        label = {
                            Text(
                                text = item.title,
                                fontFamily = WearIansuiFontFamily,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Start
                            )
                        },
                        colors = ChipDefaults.secondaryChipColors(
                            backgroundColor = MaterialTheme.colors.surface,
                            contentColor = MaterialTheme.colors.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    @Composable
    fun ReadingScreen(story: HistoryItem) {
        val textContent = remember(story) {
            story.data.sentences.joinToString("") { it.mandarin }
        }

        // Reset scroll position to top when a new story is opened
        LaunchedEffect(story.id) {
            readingListState.scrollToItem(0, 0)
        }

        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = readingListState) }
        ) {
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = readingListState,
                contentPadding = PaddingValues(top = 30.dp, bottom = 52.dp, start = 18.dp, end = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                autoCentering = null
            ) {
                item {
                    Text(
                        text = story.title,
                        style = MaterialTheme.typography.title2.copy(
                            fontFamily = WearIansuiFontFamily,
                            fontWeight = FontWeight.Normal,
                            lineHeight = 24.sp
                        ),
                        color = MaterialTheme.colors.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                item {
                    Text(
                        text = textContent,
                        style = MaterialTheme.typography.body1.copy(
                            fontFamily = WearIansuiFontFamily,
                            fontSize = 17.sp,
                            lineHeight = 28.sp
                        ),
                        color = MaterialTheme.colors.onBackground,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Unregister listeners
        Wearable.getMessageClient(this).removeListener(this)
        Wearable.getDataClient(this).removeListener(this)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_SCROLL && event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            val delta = -event.getAxisValue(MotionEvent.AXIS_SCROLL)
            val scrollFactor = ViewConfiguration.get(this).scaledVerticalScrollFactor
            val pixels = delta * scrollFactor
            
            if (selectedStory.value != null) {
                readingListState.dispatchRawDelta(pixels)
            } else {
                homeListState.dispatchRawDelta(pixels)
            }
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}

val WearIansuiFontFamily = FontFamily(
    Font(R.font.iansui, FontWeight.Normal)
)

@Composable
fun WearAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = Colors(
            primary = Color(0xFFFFB1C5),           // Kaohsiung Lotus Dusk rose
            primaryVariant = Color(0xFF7F2945),    // Lotus container dusk
            secondary = Color(0xFFA2D2B8),         // Pond jade accent
            secondaryVariant = Color(0xFF23523D),  // Pond jade container
            background = Color.Black,
            surface = Color(0xFF241C1F),           // Dusk surface container
            error = Color(0xFFFFB4AB),
            onPrimary = Color(0xFF5F112C),
            onSecondary = Color(0xFF0B3826),
            onBackground = Color(0xFFF3E8EA),
            onSurface = Color(0xFFF3E8EA),
            onError = Color(0xFF690005)
        ),
        content = content
    )
}
