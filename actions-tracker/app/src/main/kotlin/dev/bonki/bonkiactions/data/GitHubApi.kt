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
) : IOException(message) {
    /** For a rate limit: the local time (HH:mm) when GitHub's limit resets, when known. */
    var resetsAt: String? = null
}

/**
 * GitHub's public REST API, read-only and without any login, account or token.
 * GitHub allows 60 requests per hour per network address without a token, so the app
 * checks the latest run of the most recently pushed repositories only.
 */
object GitHubApi {
    private const val BASE = "https://api.github.com"

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun get(path: String): String {
        val conn =
            (URL(BASE + path).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "BonkiActions")
                connectTimeout = 15_000
                readTimeout = 20_000
            }
        try {
            val code = conn.responseCode
            when {
                code == 404 -> throw GitHubApiException("Not found on GitHub.", notFound = true)
                code == 403 || code == 429 -> {
                    val remaining = conn.getHeaderField("X-RateLimit-Remaining")
                    if (remaining == "0" || code == 429) {
                        val reset = conn.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()
                        val resetsAt =
                            reset?.let {
                                Instant.ofEpochSecond(it).atZone(java.time.ZoneId.systemDefault())
                                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                            }
                        throw GitHubApiException(
                            "GitHub public request limit reached. Try again ${resetsAt?.let { "at $it" } ?: "in a few minutes"}.",
                            rateLimited = true,
                        ).apply { this.resetsAt = resetsAt }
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

    fun getUser(username: String): GitHubUser {
        val o = JSONObject(get("/users/${encode(username)}"))
        return GitHubUser(
            login = o.optString("login"),
            name = o.optStringOrNull("name"),
            avatarUrl = o.optStringOrNull("avatar_url"),
            publicRepos = o.optInt("public_repos"),
        )
    }

    /** Every public repository of the account, most recently pushed first (up to 300). */
    fun getRepos(username: String): List<Repo> {
        val repos = mutableListOf<Repo>()
        for (page in 1..3) {
            val array =
                org.json.JSONArray(
                    get("/users/${encode(username)}/repos?per_page=100&page=$page&sort=pushed&type=owner"),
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
    ): Pair<WorkflowRun?, Int> {
        val body =
            try {
                get("/repos/${encode(owner)}/${encode(repo)}/actions/runs?per_page=1")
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
    ): List<Workflow> {
        val body =
            try {
                get("/repos/${encode(owner)}/${encode(repo)}/actions/workflows?per_page=50")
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
    ): List<WorkflowRun> {
        val body =
            try {
                get("/repos/${encode(owner)}/${encode(repo)}/actions/runs?per_page=25")
            } catch (e: GitHubApiException) {
                if (e.notFound) return emptyList()
                throw e
            }
        val array = JSONObject(body).optJSONArray("workflow_runs") ?: return emptyList()
        return (0 until array.length()).map { i -> parseRun(array.getJSONObject(i)) }
    }

    /** One run, fresh from GitHub: used to follow a running workflow live. */
    fun getRun(
        owner: String,
        repo: String,
        runId: Long,
    ): WorkflowRun = parseRun(JSONObject(get("/repos/${encode(owner)}/${encode(repo)}/actions/runs/$runId")))

    /** The jobs of a run and their steps, with each step's status. */
    fun getJobs(
        owner: String,
        repo: String,
        runId: Long,
    ): List<WorkflowJob> {
        val body =
            try {
                get("/repos/${encode(owner)}/${encode(repo)}/actions/runs/$runId/jobs?per_page=100")
            } catch (e: GitHubApiException) {
                if (e.notFound) return emptyList()
                throw e
            }
        val array = JSONObject(body).optJSONArray("jobs") ?: return emptyList()
        return (0 until array.length()).map { i -> parseJob(array.getJSONObject(i)) }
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
            startedAt = o.optStringOrNull("run_started_at"),
            htmlUrl = o.optString("html_url"),
            actor = o.optJSONObject("actor")?.optString("login"),
        )

    private fun parseJob(o: JSONObject): WorkflowJob {
        val stepsArray = o.optJSONArray("steps")
        val steps =
            if (stepsArray == null) {
                emptyList()
            } else {
                (0 until stepsArray.length()).map { i ->
                    val s = stepsArray.getJSONObject(i)
                    JobStep(
                        number = s.optInt("number"),
                        name = s.optString("name", "Step"),
                        status = s.optString("status"),
                        conclusion = s.optStringOrNull("conclusion"),
                    )
                }
            }
        return WorkflowJob(
            id = o.optLong("id"),
            name = o.optString("name", "Job"),
            status = o.optString("status"),
            conclusion = o.optStringOrNull("conclusion"),
            startedAt = o.optStringOrNull("started_at"),
            completedAt = o.optStringOrNull("completed_at"),
            runnerName = o.optStringOrNull("runner_name"),
            steps = steps,
        )
    }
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
