package com.mediasaver.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {

    private var sharedUrlState = mutableStateOf("")

    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNeededPermissions()
        extractSharedUrl(intent)

        val app = application as MediaSaverApp
        val manager = MediaDownloadManager(applicationContext)

        setContent {
            MediaSaverTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MediaSaverRoot(
                        app = app,
                        manager = manager,
                        incomingSharedUrl = sharedUrlState.value,
                        onConsumeSharedUrl = { sharedUrlState.value = "" }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedUrl(intent)
    }

    private fun extractSharedUrl(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val url = PlatformDetector.extractFirstUrl(text)
            if (url.isNotBlank()) {
                sharedUrlState.value = url
            }
        }
    }

    private fun requestNeededPermissions() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaSaverRoot(
    app: MediaSaverApp,
    manager: MediaDownloadManager,
    incomingSharedUrl: String,
    onConsumeSharedUrl: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engineState by app.engineState.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var urlInput by remember { mutableStateOf("") }
    var outputMode by remember { mutableStateOf(OutputMode.VIDEO) }
    var videoQuality by remember { mutableStateOf(VideoQuality.BEST) }
    var audioFormat by remember { mutableStateOf(AudioFormat.MP3) }
    var audioBitrate by remember { mutableStateOf(AudioBitrate.B192) }
    var allowPlaylist by remember { mutableStateOf(false) }

    var isFetchingInfo by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<MediaPreview?>(null) }

    var isDownloading by remember { mutableStateOf(false) }
    var activeProcessId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var etaSec by remember { mutableLongStateOf(-1L) }
    var statusLine by remember { mutableStateOf("") }
    var lastMessage by remember { mutableStateOf<String?>(null) }
    var lastError by remember { mutableStateOf<String?>(null) }

    var downloads by remember { mutableStateOf<List<DownloadedItem>>(emptyList()) }
    var isUpdatingEngine by remember { mutableStateOf(false) }
    var engineUpdateMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(incomingSharedUrl) {
        if (incomingSharedUrl.isNotBlank()) {
            urlInput = incomingSharedUrl
            selectedTab = 0
            preview = null
            lastMessage = "تم استلام الرابط من المشاركة"
            lastError = null
            onConsumeSharedUrl()
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            downloads = manager.listDownloads()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "حافظ الوسائط",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "تحميل الفيديو وتحويل الصوت",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                    label = { Text("التحميل") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                    label = { Text("التنزيلات") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("الإعدادات") }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (selectedTab) {
                0 -> DownloadTab(
                    engineState = engineState,
                    onRetryInit = { app.initEngine() },
                    urlInput = urlInput,
                    onUrlChange = {
                        urlInput = it
                        preview = null
                        lastError = null
                    },
                    onPaste = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clipText = cb.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        if (clipText.isNotBlank()) {
                            urlInput = PlatformDetector.extractFirstUrl(clipText)
                            preview = null
                            lastError = null
                        } else {
                            Toast.makeText(context, "الحافظة فارغة", Toast.LENGTH_SHORT).show()
                        }
                    },
                    outputMode = outputMode,
                    onOutputModeChange = { outputMode = it },
                    videoQuality = videoQuality,
                    onVideoQualityChange = { videoQuality = it },
                    audioFormat = audioFormat,
                    onAudioFormatChange = { audioFormat = it },
                    audioBitrate = audioBitrate,
                    onAudioBitrateChange = { audioBitrate = it },
                    allowPlaylist = allowPlaylist,
                    onAllowPlaylistChange = { allowPlaylist = it },
                    isFetchingInfo = isFetchingInfo,
                    preview = preview,
                    onFetchInfo = {
                        val clean = PlatformDetector.extractFirstUrl(urlInput)
                        if (!clean.startsWith("http")) {
                            lastError = "يرجى إدخال رابط صحيح يبدأ بـ http أو https"
                            return@DownloadTab
                        }
                        if (engineState !is EngineInitState.Ready) {
                            lastError = "يرجى انتظار جاهزية المحرك أولاً"
                            return@DownloadTab
                        }
                        urlInput = clean
                        isFetchingInfo = true
                        lastError = null
                        lastMessage = null
                        scope.launch {
                            val result = manager.fetchInfo(clean)
                            isFetchingInfo = false
                            result.onSuccess { preview = it }
                                .onFailure {
                                    lastError = "تعذّر قراءة معلومات الرابط. تأكد أنه فيديو عام ومسموح بتحميله."
                                }
                        }
                    },
                    isDownloading = isDownloading,
                    progress = progress,
                    etaSec = etaSec,
                    statusLine = statusLine,
                    lastMessage = lastMessage,
                    lastError = lastError,
                    onStartDownload = {
                        val clean = PlatformDetector.extractFirstUrl(urlInput)
                        if (!clean.startsWith("http")) {
                            lastError = "يرجى إدخال رابط صحيح يبدأ بـ http أو https"
                            return@DownloadTab
                        }
                        if (engineState !is EngineInitState.Ready) {
                            lastError = "المحرك غير جاهز بعد، انتظر ثواني قليلة"
                            return@DownloadTab
                        }
                        urlInput = clean
                        val procId = "dl_${UUID.randomUUID()}"
                        activeProcessId = procId
                        isDownloading = true
                        progress = 0f
                        etaSec = -1L
                        statusLine = "جارٍ الاتصال وتجهيز الرابط..."
                        lastMessage = null
                        lastError = null

                        scope.launch {
                            val result = manager.download(
                                processId = procId,
                                url = clean,
                                mode = outputMode,
                                videoQuality = videoQuality,
                                audioFormat = audioFormat,
                                audioBitrate = audioBitrate,
                                allowPlaylist = allowPlaylist
                            ) { p, eta, line ->
                                progress = p.coerceIn(0f, 100f)
                                etaSec = eta
                                if (line.isNotBlank()) statusLine = line.take(120)
                            }
                            isDownloading = false
                            activeProcessId = null
                            result.onSuccess { msg ->
                                progress = 100f
                                lastMessage = msg
                                downloads = manager.listDownloads()
                                Toast.makeText(context, "اكتمل التحميل!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                lastError = "فشل التحميل: ${err.localizedMessage?.take(160) ?: "تأكد من الرابط أو حدّث محرك yt-dlp من الإعدادات"}"
                            }
                        }
                    },
                    onCancelDownload = {
                        activeProcessId?.let { manager.cancel(it) }
                        isDownloading = false
                        activeProcessId = null
                        statusLine = "تم إلغاء التحميل"
                        lastMessage = "تم إلغاء العملية"
                    }
                )

                1 -> DownloadsTab(
                    items = downloads,
                    onRefresh = {
                        scope.launch { downloads = manager.listDownloads() }
                    },
                    onOpen = { item -> openMediaFile(context, item) },
                    onShare = { item -> shareMediaFile(context, item) },
                    onDelete = { item ->
                        scope.launch {
                            manager.deleteDownload(item.file)
                            downloads = manager.listDownloads()
                        }
                    }
                )

                2 -> SettingsTab(
                    engineState = engineState,
                    savePath = manager.getOutputDir().absolutePath,
                    isUpdating = isUpdatingEngine,
                    updateMessage = engineUpdateMsg,
                    onUpdateEngine = {
                        if (isUpdatingEngine) return@SettingsTab
                        isUpdatingEngine = true
                        engineUpdateMsg = "جارٍ البحث عن تحديث yt-dlp..."
                        scope.launch {
                            val result = manager.updateEngine()
                            isUpdatingEngine = false
                            result.onSuccess { status ->
                                app.refreshVersion()
                                engineUpdateMsg = when (status) {
                                    YoutubeDL.UpdateStatus.DONE -> "تم تحديث المحرك بنجاح!"
                                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "المحرك محدّث بالفعل لأحدث إصدار"
                                }
                            }.onFailure { e ->
                                engineUpdateMsg = "تعذّر التحديث: ${e.localizedMessage ?: "تحقق من الإنترنت"}"
                            }
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadTab(
    engineState: EngineInitState,
    onRetryInit: () -> Unit,
    urlInput: String,
    onUrlChange: (String) -> Unit,
    onPaste: () -> Unit,
    outputMode: OutputMode,
    onOutputModeChange: (OutputMode) -> Unit,
    videoQuality: VideoQuality,
    onVideoQualityChange: (VideoQuality) -> Unit,
    audioFormat: AudioFormat,
    onAudioFormatChange: (AudioFormat) -> Unit,
    audioBitrate: AudioBitrate,
    onAudioBitrateChange: (AudioBitrate) -> Unit,
    allowPlaylist: Boolean,
    onAllowPlaylistChange: (Boolean) -> Unit,
    isFetchingInfo: Boolean,
    preview: MediaPreview?,
    onFetchInfo: () -> Unit,
    isDownloading: Boolean,
    progress: Float,
    etaSec: Long,
    statusLine: String,
    lastMessage: String?,
    lastError: String?,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit
) {
    val platform = remember(urlInput) { PlatformDetector.detect(urlInput) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Engine init banner
        when (engineState) {
            is EngineInitState.Initializing -> {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "جارٍ تجهيز محرك yt-dlp و FFmpeg لأول مرة...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            is EngineInitState.Failed -> {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = engineState.message,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onRetryInit) {
                            Text("إعادة")
                        }
                    }
                }
            }
            is EngineInitState.Ready -> Unit
        }

        // URL Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "رابط الفيديو",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (platform != null) {
                        Surface(
                            color = Color(platform.badgeColorHex).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = platform.name,
                                color = Color(platform.badgeColorHex),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("الصق رابط YouTube أو TikTok أو Instagram أو Facebook...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (urlInput.isNotEmpty()) {
                            IconButton(onClick = { onUrlChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "مسح")
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPaste,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("لصق الرابط")
                    }
                    OutlinedButton(
                        onClick = onFetchInfo,
                        enabled = !isFetchingInfo && !isDownloading && urlInput.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isFetchingInfo) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("فحص الرابط")
                    }
                }
            }
        }

        // Preview Info Card
        if (preview != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preview.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${preview.uploader} • ${formatDuration(preview.durationSec)} • ${preview.extractor}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Output Format & Quality Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "صيغة الحفظ",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    OutputMode.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = outputMode == option,
                            onClick = { onOutputModeChange(option) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = OutputMode.entries.size
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (option == OutputMode.VIDEO) Icons.Rounded.VideoFile else Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(option.labelAr)
                        }
                    }
                }

                if (outputMode == OutputMode.VIDEO) {
                    Text(
                        text = "جودة الفيديو",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoQuality.entries.forEach { q ->
                            FilterChip(
                                selected = videoQuality == q,
                                onClick = { onVideoQualityChange(q) },
                                label = { Text(q.labelAr) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = "صيغة الصوت",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = audioFormat == fmt,
                                onClick = { onAudioFormatChange(fmt) },
                                label = { Text(fmt.label) }
                            )
                        }
                    }
                    if (audioFormat != AudioFormat.WAV) {
                        Text(
                            text = "جودة الصوت (Bitrate)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioBitrate.entries.forEach { br ->
                                FilterChip(
                                    selected = audioBitrate == br,
                                    onClick = { onAudioBitrateChange(br) },
                                    label = { Text(br.label) }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تحميل قائمة تشغيل كاملة",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "عند إيقافه يتم تحميل الفيديو المحدد فقط",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = allowPlaylist,
                        onCheckedChange = onAllowPlaylistChange
                    )
                }
            }
        }

        // Action Button
        if (!isDownloading) {
            Button(
                onClick = onStartDownload,
                enabled = urlInput.isNotBlank() && engineState is EngineInitState.Ready,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (outputMode == OutputMode.AUDIO) {
                        "تحميل وتحويل إلى ${audioFormat.label}"
                    } else {
                        "تحميل الفيديو (${videoQuality.labelAr})"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "جارٍ التحميل... ${progress.toInt()}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (etaSec > 0) {
                            Text(
                                text = "المتبقي ~${etaSec}ث",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (progress > 0f) {
                        LinearProgressIndicator(
                            progress = { (progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    if (statusLine.isNotBlank()) {
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إلغاء التحميل")
                    }
                }
            }
        }

        // Status Feedback
        if (lastMessage != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = lastMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        if (lastError != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Supported platforms chips
        Text(
            text = "أبرز المنصات العامة المدعومة:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("YouTube", "Facebook", "Instagram", "TikTok", "X", "Reddit", "Vimeo", "Dailymotion", "SoundCloud", "+1000 موقع عام").forEach { name ->
                AssistChip(
                    onClick = {},
                    label = { Text(name, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Responsibility notice
        Row(
            modifier = Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "يدعم التطبيق المحتوى العام المسموح بتحميله فقط. لا يدعم المحتوى الخاص أو المدفوع أو المحمي بـ DRM.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DownloadsTab(
    items: List<DownloadedItem>,
    onRefresh: () -> Unit,
    onOpen: (DownloadedItem) -> Unit,
    onShare: (DownloadedItem) -> Unit,
    onDelete: (DownloadedItem) -> Unit
) {
    val formatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "الملفات المحفوظة (${items.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "تحديث")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(52.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "لا توجد ملفات محمّلة بعد",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "سيتم حفظ الفيديوهات والصوتيات في Download/MediaSaver",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.file.absolutePath }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (item.isAudio) Icons.Rounded.AudioFile else Icons.Rounded.VideoFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatFileSize(item.sizeBytes)} • ${formatter.format(Date(item.lastModified))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onOpen(item) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "تشغيل")
                            }
                            IconButton(onClick = { onShare(item) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "مشاركة")
                            }
                            IconButton(onClick = { onDelete(item) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "حذف",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    engineState: EngineInitState,
    savePath: String,
    isUpdating: Boolean,
    updateMessage: String?,
    onUpdateEngine: () -> Unit
) {
    val versionLabel = when (engineState) {
        is EngineInitState.Ready -> engineState.version
        is EngineInitState.Initializing -> "جارٍ التهيئة..."
        is EngineInitState.Failed -> "غير متوفر"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "محرك التحميل (yt-dlp + FFmpeg)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "الإصدار الحالي: $versionLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onUpdateEngine,
                    enabled = !isUpdating && engineState is EngineInitState.Ready,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isUpdating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تحديث محرك yt-dlp")
                }
                if (updateMessage != null) {
                    Text(
                        text = updateMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "تحديث المحرك مهم عندما تغيّر منصات مثل YouTube أو TikTok أو Instagram طريقة عرض الروابط.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "مجلد الحفظ",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = savePath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "تظهر الملفات المحفوظة تلقائياً في المعرض وتطبيق الموسيقى.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "ميزة المشاركة السريعة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "يمكنك من داخل تطبيق YouTube أو TikTok أو Instagram أو Facebook الضغط على زر «مشاركة» واختيار «حافظ الوسائط» ليدخل الرابط هنا تلقائياً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "تنويه الاستخدام",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "مخصص لحفظ المحتوى العام الذي تملك إذن أو حق تحميله للاستخدام الشخصي. لا يتجاوز التطبيق حماية DRM أو الحسابات الخاصة أو القيود المدفوعة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun mimeTypeFor(item: DownloadedItem): String {
    val ext = item.file.extension.lowercase()
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        ?: if (item.isAudio) "audio/*" else "video/*"
}

private fun openMediaFile(context: Context, item: DownloadedItem) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", item.file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeTypeFor(item))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "تشغيل الملف"))
    } catch (_: Throwable) {
        Toast.makeText(context, "لا يوجد تطبيق لتشغيل هذا الملف", Toast.LENGTH_SHORT).show()
    }
}

private fun shareMediaFile(context: Context, item: DownloadedItem) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", item.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeTypeFor(item)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة الملف"))
    } catch (_: Throwable) {
        Toast.makeText(context, "تعذّرت مشاركة الملف", Toast.LENGTH_SHORT).show()
    }
}
