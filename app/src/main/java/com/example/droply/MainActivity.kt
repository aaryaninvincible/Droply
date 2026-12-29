package com.example.droply

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.droply.theme.DroplyTheme
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val Ink = Color(0xFF050505)
private val Panel = Color(0xFF111111)
private val PanelRaised = Color(0xFF191919)
private val Hairline = Color(0xFF292929)
private val Paper = Color(0xFFF5F5F2)
private val Muted = Color(0xFF898989)
private val Signal = Color(0xFFE93B36)
private val Lime = Color(0xFFC9F56A)

private val avatarChoices = listOf("🦊", "🐼", "🐸", "🐯", "🐙", "🐰", "🐻", "🐱")
private val animeNames = listOf("Kakashi", "Mikasa", "Gojo", "Sakura", "Levi", "Tanjiro", "Nami", "Itachi")

class MainActivity : ComponentActivity() {
    private var incomingShare by mutableStateOf<IncomingShare?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingShare = intent.toIncomingShare()
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        setContent {
            DroplyTheme {
                Surface(Modifier.fillMaxSize(), color = Ink) {
                    DroplyApp(
                        incomingShare = incomingShare,
                        onDismissIncoming = { incomingShare = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingShare = intent.toIncomingShare()
    }
}

private data class IncomingShare(val title: String, val uris: List<Uri>, val text: String? = null)
private data class InstalledApp(val name: String, val packageName: String, val sourceDir: String, val splitSourceDirs: List<String>, val icon: Drawable)
private enum class AppTab { Send, Nearby, You }

private fun Intent.toIncomingShare(): IncomingShare? {
    if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return null
    val sharedText = getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.takeIf(String::isNotBlank)
    val streams = if (android.os.Build.VERSION.SDK_INT >= 33) {
        getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
    } else {
        @Suppress("DEPRECATION")
        (getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty())
    }
    val single = if (android.os.Build.VERSION.SDK_INT >= 33) {
        getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
    }
    val uris = (streams + listOfNotNull(single) + listOfNotNull(data)).distinct()
    if (uris.isEmpty() && sharedText == null) return null
    val label = getStringExtra(Intent.EXTRA_TITLE)
        ?: clipData?.description?.label?.toString()
        ?: uris.firstOrNull()?.lastPathSegment?.substringAfterLast('/')
        ?: if (uris.size > 1) "${uris.size} items" else "A message"
    return IncomingShare(label, uris, sharedText)
}

@Composable
private fun DroplyApp(incomingShare: IncomingShare?, onDismissIncoming: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("droply_profile", Context.MODE_PRIVATE) }
    var displayName by remember { mutableStateOf(prefs.getString("name", null) ?: animeNames.random()) }
    var avatar by remember { mutableStateOf(prefs.getString("avatar", null) ?: avatarChoices.random()) }
    var currentTab by remember { mutableStateOf(AppTab.Send) }
    var editingProfile by remember { mutableStateOf(false) }
    var writingText by remember { mutableStateOf(false) }
    var appPicker by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var recentItems by remember { mutableStateOf(listOf<String>()) }
    var nearbyState by remember { mutableStateOf(NearbyDiscoveryState()) }
    var radarRequested by remember { mutableStateOf(false) }
    val nearbyDiscovery = remember(context) {
        NearbyDiscovery(context) { nearbyState = it }
    }
    val latestTab = rememberUpdatedState(currentTab)
    val latestName = rememberUpdatedState(displayName)
    val latestAvatar = rememberUpdatedState(avatar)
    val latestRadarRequested = rememberUpdatedState(radarRequested)
    val nearbyPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (currentTab == AppTab.Nearby && radarRequested && hasNearbyPermissions(context)) {
            nearbyDiscovery.start(displayName, avatar)
        } else {
            radarRequested = false
            nearbyDiscovery.permissionDenied()
        }
    }
    val requestNearbyAccess = {
        radarRequested = true
        val missingPermissions = missingNearbyPermissions(context)
        if (missingPermissions.isEmpty()) nearbyDiscovery.start(displayName, avatar)
        else nearbyPermissionLauncher.launch(missingPermissions.toTypedArray())
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(currentTab) {
        if (currentTab != AppTab.Nearby) {
            radarRequested = false
            nearbyDiscovery.stop()
        }
    }
    DisposableEffect(lifecycleOwner, nearbyDiscovery) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> nearbyDiscovery.stop()
                Lifecycle.Event.ON_START -> {
                    if (latestTab.value == AppTab.Nearby && latestRadarRequested.value && hasNearbyPermissions(context)) {
                        nearbyDiscovery.start(latestName.value, latestAvatar.value)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            nearbyDiscovery.stop()
        }
    }

    LaunchedEffect(Unit) {
        if (prefs.getString("name", null) == null) prefs.edit().putString("name", displayName).apply()
        if (prefs.getString("avatar", null) == null) prefs.edit().putString("avatar", avatar).apply()
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            shareUris(context, uris)
            recentItems = (listOf(uris.first().displayName(context)) + recentItems).take(4)
        }
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        if (appPicker) {
            AppsPickerScreen(
                onBack = { appPicker = false },
                onSelect = { app ->
                    appPicker = false
                    runCatching { shareInstalledApp(context, app) }
                        .onSuccess { recentItems = (listOf(app.name) + recentItems).take(4) }
                        .onFailure { toastMessage = "Couldn't prepare that app to share." }
                },
            )
        } else {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).padding(bottom = 78.dp)) {
                when (currentTab) {
                    AppTab.Send -> SendScreen(
                        name = displayName,
                        avatar = avatar,
                        incomingShare = incomingShare,
                        recentItems = recentItems,
                        onProfile = { currentTab = AppTab.You },
                        onFiles = { filePicker.launch(arrayOf("*/*")) },
                        onPhotos = { filePicker.launch(arrayOf("image/*", "video/*")) },
                        onApps = { appPicker = true },
                        onText = { writingText = true },
                        onForward = {
                            incomingShare?.let { incoming ->
                                if (incoming.uris.isNotEmpty()) shareUris(context, incoming.uris, incoming.text)
                                else shareText(context, incoming.text.orEmpty())
                                onDismissIncoming()
                            }
                        },
                        onDismissIncoming = onDismissIncoming,
                    )
                    AppTab.Nearby -> NearbyScreen(
                        name = displayName,
                        avatar = avatar,
                        state = nearbyState,
                        onToggleRadar = {
                            if (nearbyState.status == NearbyDiscoveryStatus.Active || nearbyState.status == NearbyDiscoveryStatus.Starting) {
                                radarRequested = false
                                nearbyDiscovery.stop()
                            } else {
                                requestNearbyAccess()
                            }
                        },
                    )
                    AppTab.You -> ProfileScreen(
                        name = displayName,
                        avatar = avatar,
                        onEdit = { editingProfile = true },
                        onBack = { currentTab = AppTab.Send },
                    )
                }
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                BottomBar(currentTab = currentTab, onSelect = { currentTab = it })
            }
        }

        toastMessage?.let { message ->
            Text(
                message,
                color = Paper,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 82.dp)
                    .clip(RoundedCornerShape(18.dp)).background(PanelRaised).padding(horizontal = 18.dp, vertical = 12.dp),
            )
            LaunchedEffect(message) {
                kotlinx.coroutines.delay(2200)
                toastMessage = null
            }
        }
    }

    if (editingProfile) {
        ProfileDialog(
            initialName = displayName,
            initialAvatar = avatar,
            onDismiss = { editingProfile = false },
            onSave = { name, newAvatar ->
                displayName = name.ifBlank { animeNames.random() }
                avatar = newAvatar
                prefs.edit().putString("name", displayName).putString("avatar", avatar).apply()
                editingProfile = false
            },
        )
    }

    if (writingText) {
        TextShareDialog(
            onDismiss = { writingText = false },
            onShare = { text ->
                shareText(context, text)
                writingText = false
            },
        )
    }
}

@Composable
private fun SendScreen(
    name: String,
    avatar: String,
    incomingShare: IncomingShare?,
    recentItems: List<String>,
    onProfile: () -> Unit,
    onFiles: () -> Unit,
    onPhotos: () -> Unit,
    onApps: () -> Unit,
    onText: () -> Unit,
    onForward: () -> Unit,
    onDismissIncoming: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("droply", color = Paper, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.2).sp)
                Spacer(Modifier.width(7.dp))
                Box(Modifier.size(7.dp).clip(CircleShape).background(Signal))
            }
            Row(
                modifier = Modifier.clip(CircleShape).clickable(onClick = onProfile).background(Panel).padding(start = 11.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, color = Paper, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(8.dp))
                Avatar(avatar, 34)
            }
        }

        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                Text("THE SHARE APP", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp)
                Spacer(Modifier.height(12.dp))
                Text("Send anything.\nNo fuss.", color = Paper, fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.8).sp)
                Spacer(Modifier.height(10.dp))
                Text("Files, apps, photos — your call.", color = Muted, fontSize = 14.sp)
                Spacer(Modifier.height(24.dp))
            }
            if (incomingShare != null) {
                item {
                    IncomingCard(incomingShare, onForward, onDismissIncoming)
                    Spacer(Modifier.height(18.dp))
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("PICK YOUR DROP", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Spacer(Modifier.weight(1f))
                    Text("ANY FORMAT", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
                }
                Spacer(Modifier.height(11.dp))
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShareTile("Files", "↗", "PDFs, docs & more", Modifier.weight(1f), onFiles)
                    ShareTile("Photos", "▧", "Pics & videos", Modifier.weight(1f), onPhotos)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShareTile("Apps", "✳", "Share an app", Modifier.weight(1f), onApps)
                    ShareTile("Text / link", "⌁", "Send a message", Modifier.weight(1f), onText)
                }
                Spacer(Modifier.height(21.dp))
            }
            item {
                NearbyPreview(name = name, avatar = avatar)
                Spacer(Modifier.height(22.dp))
            }
            if (recentItems.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("RECENTLY SHARED", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                        Spacer(Modifier.weight(1f))
                        Text("JUST NOW", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                items(recentItems) { item -> RecentRow(item) }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun ShareTile(title: String, icon: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.height(112.dp).clip(RoundedCornerShape(17.dp)).background(Panel)
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(PanelRaised), contentAlignment = Alignment.Center) {
                Text(icon, color = Paper, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            }
            Text("↗", color = Muted, fontSize = 14.sp)
        }
        Column {
            Text(title, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun NearbyPreview(name: String, avatar: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                listOf(.34f, .62f, .9f).forEach { radius ->
                    drawCircle(Hairline, radius = size.minDimension * radius / 2f, center = center, style = Stroke(width = 1.dp.toPx()))
                }
                drawCircle(Signal, radius = 3.dp.toPx(), center = center)
                drawLine(Hairline, center, androidx.compose.ui.geometry.Offset(size.width * .82f, size.height * .28f), 1.dp.toPx())
            }
            Avatar(avatar, 24)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text("Nearby", color = Paper, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("Find Droply users close by", color = Muted, fontSize = 11.sp)
        }
        Text("•••", color = Signal, fontSize = 15.sp, letterSpacing = 2.sp)
    }
}

@Composable
private fun IncomingCard(share: IncomingShare, onForward: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Color(0xFF1A1413)).border(1.dp, Color(0xFF3A211F), RoundedCornerShape(17.dp)).padding(15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("↓", color = Signal, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Something came your way", color = Paper, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(share.title, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton(onClick = onForward, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
            Text("Forward", color = Lime, fontSize = 12.sp)
        }
        Text("×", color = Muted, fontSize = 18.sp, modifier = Modifier.clickable(onClick = onDismiss).padding(start = 3.dp))
    }
}

@Composable
private fun NearbyScreen(
    name: String,
    avatar: String,
    state: NearbyDiscoveryState,
    onToggleRadar: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4800, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )
    val scanning = state.status == NearbyDiscoveryStatus.Active || state.status == NearbyDiscoveryStatus.Starting
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(16.dp))
        Text("droply  /  NEARBY", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(18.dp))
        Text("Close by.\nDrop it.", color = Paper, fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp)
        Spacer(Modifier.height(7.dp))
        Text("Find people with Droply nearby.", color = Muted, fontSize = 13.sp)
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(270.dp)) {
                val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                listOf(.34f, .57f, .8f, 1f).forEachIndexed { index, fraction ->
                    drawCircle(if (index == 3) Hairline else Color(0xFF202020), size.minDimension * fraction / 2f, c, style = Stroke(width = if (index == 3) 1.dp.toPx() else 1.2.dp.toPx()))
                }
                drawLine(Hairline, androidx.compose.ui.geometry.Offset(c.x, 0f), androidx.compose.ui.geometry.Offset(c.x, size.height), 1.dp.toPx())
                drawLine(Hairline, androidx.compose.ui.geometry.Offset(0f, c.y), androidx.compose.ui.geometry.Offset(size.width, c.y), 1.dp.toPx())
                if (scanning) {
                    drawArc(
                        color = Signal.copy(alpha = .24f),
                        startAngle = sweep,
                        sweepAngle = 32f,
                        useCenter = true,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                        size = androidx.compose.ui.geometry.Size(size.width, size.height),
                    )
                }
                val maxRadius = size.minDimension * .43f
                state.peers.forEach { peer ->
                    val seed = peer.endpointId.hashCode().toLong() and 0x7fffffffL
                    val angle = Math.toRadians((seed % 360).toDouble())
                    // Discovery reports presence, not calibrated range; keep every peer on the same ring.
                    val radius = maxRadius * .78f
                    val point = androidx.compose.ui.geometry.Offset(
                        c.x + kotlin.math.cos(angle).toFloat() * radius,
                        c.y + kotlin.math.sin(angle).toFloat() * radius,
                    )
                    drawCircle(Signal.copy(alpha = .22f), radius = 10.dp.toPx(), center = point)
                    drawCircle(Signal, radius = 4.dp.toPx(), center = point)
                }
                drawCircle(Signal, radius = 4.dp.toPx(), center = c)
            }
            Box(Modifier.size(68.dp).clip(CircleShape).background(PanelRaised).border(1.dp, Hairline, CircleShape), contentAlignment = Alignment.Center) {
                Avatar(avatar, 38)
            }
            Text(name.uppercase(), color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp, modifier = Modifier.align(Alignment.Center).padding(top = 102.dp))
        }

        if (state.peers.isNotEmpty()) {
            Text("NEARBY  /  ${state.peers.size} ${if (state.peers.size == 1) "USER" else "USERS"}", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(7.dp))
            LazyColumn(Modifier.heightIn(max = 116.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.peers, key = { it.endpointId }) { peer -> NearbyPeerRow(peer) }
            }
            Spacer(Modifier.height(10.dp))
        }

        NearbyStatusCard(state = state, onToggleRadar = onToggleRadar)
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun NearbyPeerRow(peer: NearbyPeer) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Panel).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(peer.avatar, 34)
        Spacer(Modifier.width(10.dp))
        Text(peer.name, color = Paper, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("IN RANGE", color = Lime, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun NearbyStatusCard(state: NearbyDiscoveryState, onToggleRadar: () -> Unit) {
    val title = when (state.status) {
        NearbyDiscoveryStatus.Off -> "Radar is paused"
        NearbyDiscoveryStatus.Starting -> "Looking nearby…"
        NearbyDiscoveryStatus.Active -> if (state.peers.isEmpty()) "Your radar is live" else "You're discoverable"
        NearbyDiscoveryStatus.Error -> "Couldn't find nearby devices"
    }
    val subtitle = state.message ?: when (state.status) {
        NearbyDiscoveryStatus.Off -> "Turn it on to find other Droply users"
        NearbyDiscoveryStatus.Starting -> "This can take a few seconds"
        NearbyDiscoveryStatus.Active -> if (state.peers.isEmpty()) "Visible to nearby Droply users" else "${state.peers.size} Droply ${if (state.peers.size == 1) "user is" else "users are"} in range"
        NearbyDiscoveryStatus.Error -> "Check your settings and try again"
    }
    val actionLabel = when (state.status) {
        NearbyDiscoveryStatus.Off -> "Start radar"
        NearbyDiscoveryStatus.Starting -> "Stop"
        NearbyDiscoveryStatus.Active -> "Turn off radar"
        NearbyDiscoveryStatus.Error -> "Try again"
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Panel).padding(15.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (state.status == NearbyDiscoveryStatus.Active) Lime else Signal))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, color = Paper, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(11.dp))
        Button(
            onClick = onToggleRadar,
            modifier = Modifier.fillMaxWidth().height(42.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.status == NearbyDiscoveryStatus.Active || state.status == NearbyDiscoveryStatus.Starting) PanelRaised else Signal,
                contentColor = Paper,
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ProfileScreen(name: String, avatar: String, onEdit: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(15.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("droply  /  YOU", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("←", color = Paper, fontSize = 20.sp, modifier = Modifier.clickable(onClick = onBack).padding(4.dp))
        }
        Spacer(Modifier.height(44.dp))
        Box(Modifier.size(92.dp).clip(CircleShape).background(Panel).border(1.dp, Hairline, CircleShape), contentAlignment = Alignment.Center) { Avatar(avatar, 53) }
        Spacer(Modifier.height(19.dp))
        Text(name, color = Paper, fontSize = 33.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
        Spacer(Modifier.height(8.dp))
        Text("Your Droply name. No account needed.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(23.dp))
        Button(onClick = onEdit, colors = ButtonDefaults.buttonColors(containerColor = Paper, contentColor = Ink), shape = RoundedCornerShape(13.dp)) {
            Text("Make it yours", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(34.dp))
        Text("YOUR SPACE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(12.dp))
        ProfileInfoRow("◉", "No sign-up", "Just you and your files")
        ProfileInfoRow("⌁", "Your name, your choice", "Change it whenever")
        Spacer(Modifier.weight(1f))
        Text("Droply", color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text("Made by Aryan", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(25.dp))
    }
}

@Composable
private fun ProfileInfoRow(icon: String, title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(icon, color = Signal, fontSize = 17.sp, modifier = Modifier.width(35.dp))
        Column {
            Text(title, color = Paper, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun TextShareDialog(onDismiss: () -> Unit, onShare: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelRaised,
        title = { Text("Send a message", color = Paper, fontWeight = FontWeight.Bold) },
        text = {
            BasicTextField(
                value = text,
                onValueChange = { text = it.take(2000) },
                textStyle = androidx.compose.ui.text.TextStyle(color = Paper, fontSize = 14.sp),
                modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)).background(Panel).padding(13.dp),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) Text("Type something or paste a link…", color = Muted, fontSize = 14.sp)
                        inner()
                    }
                },
            )
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onShare(text.trim()) }, enabled = text.isNotBlank()) {
                Text("Choose an app", color = if (text.isNotBlank()) Lime else Muted, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } },
    )
}

@Composable
private fun ProfileDialog(initialName: String, initialAvatar: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var avatar by remember { mutableStateOf(initialAvatar) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelRaised,
        title = { Text("Make it yours", color = Paper, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("PICK AN AVATAR", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    avatarChoices.forEach { choice ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(if (avatar == choice) Color(0xFF333333) else Panel)
                                .border(if (avatar == choice) 1.dp else 0.dp, if (avatar == choice) Signal else Color.Transparent, CircleShape)
                                .clickable { avatar = choice },
                            contentAlignment = Alignment.Center,
                        ) { Text(choice, fontSize = 17.sp) }
                    }
                }
                Spacer(Modifier.height(19.dp))
                Text("YOUR NAME", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Spacer(Modifier.height(8.dp))
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(20) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Paper, fontSize = 15.sp),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Panel).padding(13.dp),
                    decorationBox = { inner ->
                        if (name.isEmpty()) Text("Pick a name", color = Muted, fontSize = 15.sp)
                        inner()
                    },
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim(), avatar) }) { Text("Save", color = Lime, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now", color = Muted) } },
    )
}

@Composable
private fun AppsPickerScreen(onBack: () -> Unit, onSelect: (InstalledApp) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { apps = loadShareableApps(context) }
    val filtered = apps.filter { it.name.contains(search, ignoreCase = true) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).background(Ink)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("←", color = Paper, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 17.dp))
            Column {
                Text("Your apps", color = Paper, fontSize = 23.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.6).sp)
                Text("Pick an app to share", color = Muted, fontSize = 12.sp)
            }
        }
        BasicTextField(
            value = search,
            onValueChange = { search = it },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Paper, fontSize = 14.sp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).clip(RoundedCornerShape(12.dp)).background(Panel).padding(horizontal = 14.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⌕", color = Muted, fontSize = 18.sp)
                    Spacer(Modifier.width(9.dp))
                    Box {
                        if (search.isEmpty()) Text("Search installed apps", color = Muted, fontSize = 14.sp)
                        inner()
                    }
                }
            },
        )
        Spacer(Modifier.height(14.dp))
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No apps found", color = Muted, fontSize = 14.sp) }
        } else {
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp, vertical = 4.dp)) {
                items(filtered, key = { it.packageName }) { app -> AppRow(app, onClick = { onSelect(app) }) }
            }
        }
    }
}

@Composable
private fun AppRow(app: InstalledApp, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable(onClick = onClick).padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.graphics.painter.BitmapPainter(app.icon.toBitmapImage()),
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(13.dp))
        Text(app.name, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("↗", color = Muted, fontSize = 16.sp)
    }
}

@Composable
private fun BottomBar(currentTab: AppTab, onSelect: (AppTab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Ink).windowInsetsPadding(WindowInsets.navigationBars).padding(start = 14.dp, end = 14.dp, top = 9.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BottomItem("⌂", "Send", currentTab == AppTab.Send, Modifier.weight(1f)) { onSelect(AppTab.Send) }
        BottomItem("◎", "Nearby", currentTab == AppTab.Nearby, Modifier.weight(1f)) { onSelect(AppTab.Nearby) }
        BottomItem("◉", "You", currentTab == AppTab.You, Modifier.weight(1f)) { onSelect(AppTab.You) }
    }
}

@Composable
private fun BottomItem(icon: String, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).background(if (selected) Panel else Ink).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(icon, color = if (selected) Paper else Muted, fontSize = 17.sp, lineHeight = 18.sp)
        Text(label, color = if (selected) Paper else Muted, fontSize = 10.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun RecentRow(label: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(PanelRaised), contentAlignment = Alignment.Center) {
            Text("↗", color = Muted, fontSize = 17.sp)
        }
        Spacer(Modifier.width(11.dp))
        Text(label, color = Paper, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(6.dp).clip(CircleShape).background(Lime))
    }
}

@Composable
private fun Avatar(avatar: String, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color(0xFF222222)), contentAlignment = Alignment.Center) {
        Text(avatar, fontSize = (size * .48f).sp)
    }
}

private fun hasNearbyPermissions(context: Context): Boolean = missingNearbyPermissions(context).isEmpty()

private fun missingNearbyPermissions(context: Context): List<String> {
    val required = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
    }
    return required.filter { permission ->
        ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
    }
}

private fun loadShareableApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager
    val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return runCatching {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launchIntent, 0)
            .mapNotNull { resolve ->
                val packageName = resolve.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                val info = runCatching { pm.getApplicationInfo(packageName, PackageManager.GET_META_DATA) }.getOrNull() ?: return@mapNotNull null
                if (info.flags and ApplicationInfo.FLAG_SYSTEM != 0) return@mapNotNull null
                InstalledApp(
                    name = pm.getApplicationLabel(info).toString(),
                    packageName = packageName,
                    sourceDir = info.sourceDir,
                    splitSourceDirs = info.splitSourceDirs?.toList().orEmpty(),
                    icon = pm.getApplicationIcon(info),
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.name.lowercase() }
    }.getOrDefault(emptyList())
}

private fun shareInstalledApp(context: Context, app: InstalledApp) {
    val shareDirectory = File(context.cacheDir, "shared").apply { mkdirs() }
    val base = File(app.sourceDir)
    require(base.exists())
    val sharedFile = if (app.splitSourceDirs.isEmpty()) {
        File(shareDirectory, "${safeFileName(app.name)}.apk").also { output -> base.copyTo(output, overwrite = true) }
    } else {
        File(shareDirectory, "${safeFileName(app.name)}.zip").also { output ->
            ZipOutputStream(FileOutputStream(output)).use { zip ->
                (listOf(app.sourceDir) + app.splitSourceDirs).forEachIndexed { index, path ->
                    zip.putNextEntry(ZipEntry(if (index == 0) "base.apk" else "split_$index.apk"))
                    FileInputStream(path).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", sharedFile)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = if (sharedFile.extension == "apk") "application/vnd.android.package-archive" else "application/zip"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, app.name)
        clipData = ClipData.newUri(context.contentResolver, app.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share ${app.name}"))
}

private fun shareUris(context: Context, uris: List<Uri>, text: String? = null) {
    if (uris.isEmpty()) {
        if (text != null) shareText(context, text)
        return
    }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris.first()) }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)) }
    }.apply {
        type = if (uris.size == 1) context.contentResolver.getType(uris.first()) ?: "*/*" else "*/*"
        text?.let { putExtra(Intent.EXTRA_TEXT, it) }
        clipData = ClipData.newUri(context.contentResolver, "Droply share", uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Send with"))
    } catch (_: ActivityNotFoundException) {
        // The system chooser reports an empty state when there is no matching app.
    }
}

private fun shareText(context: Context, text: String = "Sent with Droply ✦") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Send with")) }
}

private fun Uri.displayName(context: Context): String {
    return runCatching {
        context.contentResolver.query(this, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: lastPathSegment?.substringAfterLast('/') ?: "Shared item"
}

private fun safeFileName(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "app" }

private fun Drawable.toBitmapImage(): androidx.compose.ui.graphics.ImageBitmap {
    val bitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap.asImageBitmap()
}

