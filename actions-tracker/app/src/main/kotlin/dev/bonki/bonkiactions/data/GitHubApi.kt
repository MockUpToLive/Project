package dev.bonki.bonkiactions.data

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Duration
import java.time.Instant

class GitHubApiException(
    message: String,
    val rateLimited: Boolean = false,
    val notFound: Boolean = false,
) : IOException(message)

/**
 * The GitHub REST API, read-only: public endpoints with an optional personal access token
 * for a higher rate limit (60 to 5,000 requests per hour). No third-party network library.
 */
object GitHubApi {
    private const val BASE = "https://api.github.com"

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun get(
        path: String,
        token: String?,
    ): String {
        val conn =
            (URL(BASE + path).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "BonkiActions")
                if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer ${token.trim()}")
                connectTimeout = 15_000
                readTimeout = 20_000
            }
        try {
            val code = conn.responseCode
            when {
                code == 404 -> throw GitHubApiException("Not found on GitHub.", notFound = true)
                code == 401 -> throw GitHubApiException("The GitHub token is not valid. Check it in Settings.")
                code == 403 || code == 429 -> {
                    val remaining = conn.getHeaderField("X-RateLimit-Remaining")
                    if (remaining == "0" || code == 429) {
                        throw GitHubApiException(
                            "GitHub rate limit reached. Add a personal access token in Settings to raise the limit.",
                            rateLimited = true,
                        )
                    }
                    throw GitHubApiException("GitHub refused the request. Try again in a moment.")
                }
                code !in 200..299 -> throw GitHubApiException("GitHub returned error $code.")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: GitHubApiException) {
            throw e
        } catch (e: IOException) {
            throw GitHubApiException("No connection to GitHub. Check your network and try again.")
        } finally {
            conn.disconnect()
        }
    }

    fun getUser(
        username: String,
        token: String?,
    ): GitHubUser {
        val o = JSONObject(get("/users/${encode(username)}", token))
        return GitHubUser(
            login = o.optString("login"),
            name = o.optStringOrNull("name"),
            avatarUrl = o.optStringOrNull("avatar_url"),
            publicRepos = o.optInt("public_repos"),
        )
    }

    /** Every public repository of the account, most recently pushed first (up to 300). */
    fun getRepos(
        username: String,
        token: String?,
    ): List<Repo> {
        val repos = mutableListOf<Repo>()
        for (page in 1..3) {
            val array =
                org.json.JSONArray(
                    get("/users/${encode(username)}/repos?per_page=100&page=$page&sort=pushed&type=owner", token),
                )
            if (array.length() == 0) break
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                if (o.optBoolean("private")) continue
                repos += parseRepo(o)
            }
            if (array.length() < 100) break
        }
        return repos
    }

    /** The latest workflow run of a repository, and how many runs it has. Null when Actions is off. */
    fun getLatestRun(
        owner: String,
        repo: String,
        token: String?,
    ): Pair<WorkflowRun?, Int> {
        val body =
            try {
                get("/repos/${encode(owner)}/${encode(repo)}/actions/runs?per_page=1", token)
            } catch (e: GitHubApiException) {
                if (e.notFound) return null to 0
                throw e
            }
        val o = JSONObject(body)
        val runs = o.optJSONArray("workflow_runs")
        val total = o.optInt("total_count")
        val first = if (runs != null && runs.length() > 0) parseRun(runs.getJSONObject(0)) else null
        return first to total
    }

    fun getWorkflows(
        owner: String,
        repo: String,
        token: String?,
    ): List<Workflow> {
        val body =
            try {
                get("/repos/${encode(owner)}/${encode(repo)}/actions/workflows?per_page=50", token)
            } catch (e: GitHubApiException) {
                if (e.notFound) return emptyList()
                throw e
            }
        val array = JSONObject(body).optJSONArray("workflows") ?: return emptyList()
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Workflow(
                id = o.optLong("id"),
                name = o.optString("name", "Workflow"),
                path = o.optString("path"),
                state = o.optString("state", ""),
            )
        }
    }

    fun getRuns(
        owner: String,
        repo: String,
        token: String?,
    ): List<WorkflowRun> {
        val body =
            try {
                get("/repos/${encode(owner)}/${encode(repo)}/actions/runs?per_page=25", token)
            } catch (e: GitHubApiException) {
                if (e.notFound) return emptyList()
                throw e
            }
        val array = JSONObject(body).optJSONArray("workflow_runs") ?: return emptyList()
        return (0 until array.length()).map { i -> parseRun(array.getJSONObject(i)) }
    }

    private fun parseRepo(o: JSONObject): Repo =
        Repo(
            id = o.optLong("id"),
            name = o.optString("name"),
            fullName = o.optString("full_name"),
            description = o.optStringOrNull("description"),
            language = o.optStringOrNull("language"),
            stars = o.optInt("stargazers_count"),
            forks = o.optInt("forks_count"),
            defaultBranch = o.optString("default_branch", "main"),
            updatedAt = o.optString("updated_at"),
            pushedAt = o.optStringOrNull("pushed_at"),
            htmlUrl = o.optString("html_url"),
            archived = o.optBoolean("archived"),
            fork = o.optBoolean("fork"),
        )

    private fun parseRun(o: JSONObject): WorkflowRun =
        WorkflowRun(
            id = o.optLong("id"),
            name = o.optString("name", "Workflow"),
            displayTitle =
                o.optString("display_title").ifBlank {
                    o.optString("head_commit", "").ifBlank { o.optString("name", "Run") }
                },
            runNumber = o.optInt("run_number"),
            status = o.optString("status"),
            conclusion = o.optStringOrNull("conclusion"),
            branch = o.optString("head_branch"),
            event = o.optString("event"),
            createdAt = o.optString("created_at"),
            updatedAt = o.optString("updated_at"),
            htmlUrl = o.optString("html_url"),
            actor = o.optJSONObject("actor")?.optString("login"),
        )
}

private fun JSONObject.optStringOrNull(name: String): String? =
    if (isNull(name)) null else optString(name).takeIf { it.isNotEmpty() }

/** "2h ago" from GitHub's ISO-8601 timestamp. */
fun relativeTime(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return try {
        val then = Instant.parse(iso)
        val seconds = Duration.between(then, Instant.now()).seconds.coerceAtLeast(0)
        when {
            seconds < 60 -> "now"
            seconds < 3_600 -> "${seconds / 60}m ago"
            seconds < 86_400 -> "${seconds / 3_600}h ago"
            seconds < 2_592_000 -> "${seconds / 86_400}d ago"
            else -> "${seconds / 2_592_000}mo ago"
        }
    } catch (e: Exception) {
        ""
    }
}
