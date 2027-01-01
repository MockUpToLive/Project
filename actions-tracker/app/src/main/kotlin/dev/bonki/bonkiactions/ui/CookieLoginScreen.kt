package dev.bonki.bonkiactions.ui

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.bonki.bonkiactions.R

private const val LOGIN_URL = "https://github.com/login"

/** GitHub signs a browser in with these cookies. */
private val SESSION_COOKIE_NAMES =
    setOf("user_session", "__Host-user_session_same_site", "_gh_sess")

/**
 * PebbleTube's cookie login method: GitHub's own sign-in page runs in a WebView, so the app
 * never sees the password. After sign-in, the github.com session cookies are copied and sent
 * with later GitHub requests.
 */
private fun collectGithubCookies(): String {
    val jar = CookieManager.getInstance()
    jar.flush()
    val origins =
        listOf(
            "https://github.com",
            "https://github.com/login",
            "https://github.com/sessions",
            "https://www.github.com",
        )
    val merged = LinkedHashMap<String, String>()
    for (origin in origins) {
        val raw = jar.getCookie(origin) ?: continue
        for (part in raw.split(';')) {
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq <= 0) continue
            val name = trimmed.substring(0, eq).trim()
            val value = trimmed.substring(eq + 1).trim()
            if (name.isNotEmpty() && name !in merged) merged[name] = value
        }
    }
    return merged.entries.joinToString("; ") { (name, value) -> "$name=$value" }
}

private fun hasSessionCookie(cookie: String): Boolean =
    cookie.split(';').any { part ->
        val trimmed = part.trim()
        val name = trimmed.substringBefore('=').trim()
        val value = trimmed.substringAfter('=', "").trim()
        name in SESSION_COOKIE_NAMES && value.isNotEmpty()
    }

private fun isLoginPath(url: String): Boolean {
    val uri = Uri.parse(url)
    val host = uri.host?.lowercase().orEmpty()
    if (host != "github.com" && host != "www.github.com") return true
    val path = uri.path.orEmpty()
    return path.startsWith("/login") ||
        path.startsWith("/session") ||
        path.startsWith("/signup") ||
        path.startsWith("/password_reset") ||
        path.startsWith("/account_verifications")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CookieLoginScreen(
    onDone: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ty = MaterialTheme.typography
    val currentOnDone by rememberUpdatedState(onDone)
    var handled by remember { mutableStateOf(false) }

    BackHandler(onBack = onCancel)

    Surface(modifier = Modifier.fillMaxSize(), color = cs.surfaceContainer) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCancel) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Back",
                        tint = cs.onSurface,
                    )
                }
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text("Sign in to GitHub", style = ty.titleLargeEmphasized, color = cs.onSurface)
                    Text(
                        "Optional · your session stays on this device",
                        style = ty.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient =
                            object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (handled || url == null) return
                                    if (isLoginPath(url)) return
                                    val cookie = collectGithubCookies()
                                    if (hasSessionCookie(cookie)) {
                                        handled = true
                                        CookieManager.getInstance().flush()
                                        currentOnDone(cookie)
                                    }
                                }
                            }
                        loadUrl(LOGIN_URL)
                    }
                },
            )
        }
    }
}
