package dev.bonki.bonkiactions.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.graphics.BitmapFactory
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.bonki.bonkiactions.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

// The same developer and channels as PebbleTube (README and onboarding developer page).
const val DEVELOPER_NAME = "BonkerUnkil (Bonki)"
const val DEVELOPER_ROLE = "Age 20 · Prompt Engineering · Android Debugging · UI/UX Designer"
const val DEVELOPER_OWNER = "MockUpToAlive"
const val DEVELOPER_ABOUT =
    "Builds Android apps in Kotlin and Compose — prompt engineering, debugging and UI/UX design. " +
        "Say hello on Telegram."
const val TELEGRAM_CHANNEL = "MockUpToAlive"
const val TELEGRAM_CHANNEL_URL = "https://t.me/MockUpToAlive"
const val TELEGRAM_GROUP = "WorkFluentlySupport"
const val TELEGRAM_GROUP_URL = "https://t.me/WorkFluentlySupport"
const val DEVELOPER_GITHUB = "https://github.com/MockUpToLive"
const val APP_REPO_URL = "https://github.com/MockUpToLive/Project"
val DEVELOPER_STACK = listOf("Kotlin", "Compose", "Gradle", "XML")

private const val APP_ABOUT =
    "GitActions is a GitHub Actions workflow tracker for Android, built with BonkiGram's " +
        "Material 3 Expressive design. It reads public github.com pages, shows runs, jobs and " +
        "steps live, checks for finished runs every minute and keeps an optional GitHub login " +
        "on the device only."

/** Public preview data of a Telegram channel or group, from its t.me page. */
data class TelegramChannelInfo(
    val title: String,
    val members: String?,
    val photoUrl: String? = null,
)

data class TelegramPhoto(val url: String, val bitmap: ImageBitmap?)

private object TelegramChannelCache {
    val cached = mutableMapOf<String, TelegramChannelInfo>()
    val photos = mutableMapOf<String, ImageBitmap>()
}

private val TitleRegex = Regex("""<meta property="og:title" content="([^"]+)"""")
private val MembersRegex = Regex("""tgme_page_extra">([^<]+)<""")
private val PhotoRegex = Regex("""<meta property="og:image" content="([^"]+)"""")

private suspend fun fetchTelegramPhoto(url: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val conn =
                (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6_000
                    readTimeout = 8_000
                }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val bytes = conn.inputStream.use { it.readBytes() }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

private suspend fun fetchTelegramChannel(handle: String): TelegramChannelInfo? =
    withContext(Dispatchers.IO) {
        runCatching {
            val conn =
                (URL("https://t.me/$handle").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept-Language", "en")
                    connectTimeout = 6_000
                    readTimeout = 6_000
                }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val html = conn.inputStream.bufferedReader().use { it.readText() }
                val title = TitleRegex.find(html)?.groupValues?.get(1)?.trim() ?: return@runCatching null
                TelegramChannelInfo(
                    title = title,
                    members = MembersRegex.find(html)?.groupValues?.get(1)?.trim(),
                    photoUrl =
                        PhotoRegex.find(html)
                            ?.groupValues
                            ?.get(1)
                            ?.replace("&amp;", "&")
                            ?.trim()
                            ?.takeIf { it.startsWith("https://") },
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

/** The support channel card: its name and member line from t.me, with a Join button. */
@Composable
fun TelegramChannelCard(
    handle: String,
    url: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val uri = LocalUriHandler.current
    val info by produceState<TelegramChannelInfo?>(initialValue = TelegramChannelCache.cached[handle]) {
        val fresh = fetchTelegramChannel(handle)
        if (fresh != null) TelegramChannelCache.cached[handle] = fresh
        value = fresh ?: TelegramChannelCache.cached[handle]
    }
    val photoUrl = info?.photoUrl
    val photo by produceState<ImageBitmap?>(initialValue = photoUrl?.let { TelegramChannelCache.photos[it] }, photoUrl) {
        val url = photoUrl
        if (url == null) {
            value = null
            return@produceState
        }
        val existing = TelegramChannelCache.photos[url]
        if (existing != null) {
            value = existing
            return@produceState
        }
        val loaded = fetchTelegramPhoto(url)
        if (loaded != null) {
            TelegramChannelCache.photos[url] = loaded
            value = loaded
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val bitmap = photo
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Photo of $handle",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(CircleShape),
                )
            } else {
                InitialAvatar(name = handle, index = 0, size = 48.dp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = info?.title ?: handle,
                    style = ty.titleMediumEmphasized,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = info?.members ?: "@$handle",
                    style = ty.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = { runCatching { uri.openUri(url) } },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text("Join", style = ty.labelLargeEmphasized)
            }
        }
    }
}

/** The developer card: portrait, name, role, owner, bio, stack and links. */
@Composable
fun DeveloperCard(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val uri = LocalUriHandler.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.developer_avatar),
                contentDescription = "Portrait of $DEVELOPER_NAME",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(112.dp).clip(CircleShape),
            )
            Text(
                text = DEVELOPER_NAME,
                style = ty.titleLargeEmphasized,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = DEVELOPER_ROLE,
                style = ty.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Owned by $DEVELOPER_OWNER",
                style = ty.labelMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = DEVELOPER_ABOUT,
                style = ty.bodyMedium,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DEVELOPER_STACK.forEach { item ->
                    Pill(item, cs.secondaryContainer, cs.onSecondaryContainer)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { runCatching { uri.openUri(DEVELOPER_GITHUB) } },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_person_filled),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("GitHub", style = ty.labelLargeEmphasized, maxLines = 1)
                }
                Button(
                    onClick = { runCatching { uri.openUri(TELEGRAM_CHANNEL_URL) } },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_work_filled),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Telegram", style = ty.labelLargeEmphasized, maxLines = 1)
                }
            }
            Text(
                text = "@$TELEGRAM_CHANNEL",
                style = ty.labelMedium,
                color = cs.primary,
            )
        }
    }
}

/** About screen: the app, the developer and the support channels. */
@Composable
fun AboutAppScreen(
    onBack: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val version =
        remember {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            }.getOrDefault("")
        }

    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = cs.surfaceContainer,
        topBar = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(cs.surfaceContainer)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(R.drawable.ic_arrow_back, "Back", onBack)
                Text(
                    text = "About",
                    style = ty.titleLargeEmphasized,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                RoundIconButton(
                    iconRes = R.drawable.ic_arrow_forward,
                    contentDescription = "Open project on GitHub",
                    onClick = { runCatching { uri.openUri(APP_REPO_URL) } },
                )
            }
        },
    ) { innerPadding ->
        ContentSheet(innerPadding = innerPadding) { contentPadding ->
            val direction = LocalLayoutDirection.current
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = contentPadding.calculateStartPadding(direction) + 12.dp,
                        end = contentPadding.calculateEndPadding(direction) + 12.dp,
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 110.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_app_logo),
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                        )
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text("GitActions", style = ty.headlineSmallEmphasized, color = cs.onSurface)
                            Text(
                                text = if (version.isNotBlank()) "Version $version" else "GitHub Actions tracker",
                                style = ty.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
                item { SectionHeader(text = "About the app") }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = cs.surfaceContainer,
                        contentColor = cs.onSurface,
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(APP_ABOUT, style = ty.bodyMedium, color = cs.onSurface)
                            Text(
                                text = "No GitHub token is needed. Data comes from public github.com pages. " +
                                    "Everything else stays on this device.",
                                style = ty.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
                item { SectionHeader(text = "Developer") }
                item { DeveloperCard() }
                item { SectionHeader(text = "Channels") }
                item { TelegramChannelCard(handle = TELEGRAM_CHANNEL, url = TELEGRAM_CHANNEL_URL) }
                item { TelegramChannelCard(handle = TELEGRAM_GROUP, url = TELEGRAM_GROUP_URL) }
                item { SectionHeader(text = "Setup") }
                item {
                    Surface(
                        onClick = onOpenSetup,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = cs.surfaceContainer,
                        contentColor = cs.onSurface,
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconCircle(
                                iconRes = R.drawable.ic_tune,
                                container = cs.primaryContainer,
                                content = cs.onPrimaryContainer,
                            )
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text("Show setup again", style = ty.titleMediumEmphasized)
                                Text(
                                    "Open the welcome and developer pages.",
                                    style = ty.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_forward),
                                contentDescription = null,
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** First-run setup: welcome, the developer page, then a ready page with an optional account. */
@Composable
fun SetupScreen(
    initialUsername: String,
    onFinish: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val motion = MaterialTheme.motionScheme
    val spatial = motion.defaultSpatialSpec<IntOffset>()
    val effects = motion.defaultEffectsSpec<Float>()
    var step by rememberSaveable { mutableStateOf(0) }
    var login by rememberSaveable { mutableStateOf(initialUsername) }

    BackHandler(enabled = step > 0) { step-- }

    Surface(modifier = Modifier.fillMaxSize(), color = cs.background) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding()
                    .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(3) { index ->
                        Box(
                            modifier =
                                Modifier
                                    .height(6.dp)
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (index <= step) cs.primary else cs.surfaceContainerHighest),
                        )
                    }
                }
                if (step < 2) {
                    TextButton(onClick = { onFinish(login) }) {
                        Text("Skip", style = ty.labelLargeEmphasized)
                    }
                }
            }
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    if (forward) {
                        (slideInHorizontally(spatial) { it / 5 } + fadeIn(effects)) togetherWith
                            (slideOutHorizontally(spatial) { -it / 5 } + fadeOut(effects))
                    } else {
                        (slideInHorizontally(spatial) { -it / 5 } + fadeIn(effects)) togetherWith
                            (slideOutHorizontally(spatial) { it / 5 } + fadeOut(effects))
                    }
                },
                label = "setupStep",
                modifier = Modifier.weight(1f),
            ) { current ->
                when (current) {
                    0 -> SetupWelcomePage()
                    1 -> SetupDeveloperPage()
                    else -> {
                        SetupReadyPage(
                            login = login,
                            onLoginChange = { login = it },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    TextButton(onClick = { step-- }) {
                        Text("Back", style = ty.labelLargeEmphasized)
                    }
                }
                Button(
                    onClick = {
                        if (step < 2) step++ else onFinish(login)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (step < 2) "Next" else "Start tracking",
                        style = ty.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupWelcomePage() {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_app_logo),
            contentDescription = null,
            modifier = Modifier.size(88.dp),
        )
        Text(
            text = "GitActions",
            style = ty.displaySmallEmphasized,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Track your GitHub Actions",
            style = ty.titleMediumEmphasized,
            color = cs.primary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "A quiet tracker for public repositories, workflows and runs. " +
                "No token needed. Setup takes a minute.",
            style = ty.bodyLarge,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        SetupFeatureRow(R.drawable.ic_work_filled, "Every workflow", "See workflows and runs of every tracked account.")
        SetupFeatureRow(R.drawable.ic_history, "Live runs", "Open a run to follow its jobs and steps live.")
        SetupFeatureRow(R.drawable.ic_schedule, "Minute alerts", "Get a local alert when a run finishes. No server.")
    }
}

@Composable
private fun SetupFeatureRow(iconRes: Int, title: String, body: String) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.surfaceContainer,
        contentColor = cs.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(
                iconRes = iconRes,
                container = cs.primaryContainer,
                content = cs.onPrimaryContainer,
            )
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(title, style = ty.titleMediumEmphasized)
                Text(body, style = ty.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SetupDeveloperPage() {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "Maintained by",
            style = ty.displaySmallEmphasized,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "GitActions is built by one person, and he reads the support channel.",
            style = ty.bodyLarge,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        DeveloperCard()
        Spacer(Modifier.height(4.dp))
        TelegramChannelCard(handle = TELEGRAM_CHANNEL, url = TELEGRAM_CHANNEL_URL)
    }
}

@Composable
private fun SetupReadyPage(
    login: String,
    onLoginChange: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(88.dp).clip(CircleShape).background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check_circle_filled),
                contentDescription = null,
                tint = cs.onPrimaryContainer,
                modifier = Modifier.size(44.dp),
            )
        }
        Text(
            text = "You're all set",
            style = ty.displaySmallEmphasized,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Add a GitHub account to start. You can add more later on the Repos tab.",
            style = ty.bodyLarge,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OutlinedTextField(
            value = login,
            onValueChange = onLoginChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("GitHub username (optional)") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_person_filled), contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {}),
        )
        Text(
            text = "No login or token is needed. The app reads public github.com pages. " +
                "You can sign in later in More if you want a higher limit.",
            style = ty.bodySmall,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
