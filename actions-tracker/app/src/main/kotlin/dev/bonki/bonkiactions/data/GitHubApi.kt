package dev.bonki.bonkiactions.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

class GitHubApiException(
    message: String,
    val notFound: Boolean = false,
) : IOException(message)

/**
 * Reads public GitHub data from the public github.com pages, not the REST API.
 * The REST API allows only 60 requests per hour without a login; the public pages have no
 * such quota. Pages are kept in a disk cache and revalidated with ETag (a 304 answer is free),
 * so repeated checks download nothing new.
 */
object GitHubApi {
    private const val WEB = "https://github.com"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0 Mobile Safari/537.36 BonkiActions"

    private var cacheDir: File? = null

    @Volatile
    private var sessionCookie: String = ""

    /** Call once from the Application, the ViewModel or the worker before any request. */
    fun init(context: Context) {
        if (cacheDir == null) {
            cacheDir = File(context.cacheDir, "github_pages").apply { mkdirs() }
        }
    }

    /**
     * Optional GitHub session cookies from the in-app sign-in. When set, every github.com
     * request carries them, like a signed-in browser. Pages are then read as that user (private
     * repositories too), so GitHub does not treat the app as an anonymous visitor.
     * A cookie change drops the page cache because the pages may differ.
     */
    @Synchronized
    fun setSessionCookie(cookie: String?) {
        val clean = cookie?.trim().orEmpty()
        if (clean == sessionCookie) return
        sessionCookie = clean
        cacheDir?.listFiles()?.forEach { file -> file.delete() }
    }

    fun hasSessionCookie(): Boolean = sessionCookie.isNotBlank()

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun key(url: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** GET a public github.com page, with an ETag disk cache. */
    private fun fetchHtml(url: String): String {
        val dir = cacheDir
        val safeKey = key(url)
        val bodyFile = dir?.let { File(it, "$safeKey.html") }
        val etagFile = dir?.let { File(it, "$safeKey.etag") }
        val oldEtag = etagFile?.takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotEmpty() }

        val conn =
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en")
                if (sessionCookie.isNotBlank()) setRequestProperty("Cookie", sessionCookie)
                if (oldEtag != null) setRequestProperty("If-None-Match", oldEtag)
                connectTimeout = 15_000
                readTimeout = 25_000
            }
        try {
            val code = conn.responseCode
            when {
                code == 304 && bodyFile != null && bodyFile.exists() -> {
                    return bodyFile.readText()
                }
                code == 404 -> throw GitHubApiException("Not found on GitHub.", notFound = true)
                code == 429 || code == 403 ->
                    throw GitHubApiException("GitHub is busy right now. Wait a moment and try again.")
                code !in 200..299 -> throw GitHubApiException("GitHub returned error $code.")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            if (bodyFile != null) {
                try {
                    bodyFile.writeText(body)
                    conn.getHeaderField("ETag")?.let { etagFile?.writeText(it) }
                } catch (e: IOException) {
                    // A cache write failure only costs a later download.
                }
            }
            return body
        } catch (e: GitHubApiException) {
            throw e
        } catch (e: IOException) {
            throw GitHubApiException("No connection to GitHub. Check your network and try again.")
        } finally {
            conn.disconnect()
        }
    }

    // ---------------------------------------------------------------- user and repositories

    /** The login name of the signed-in GitHub session, from the github.com home page. */
    fun getViewerLogin(): String {
        val html = fetchHtml("$WEB/")
        return Regex("""<meta name="user-login" content="([^"]*)"""")
            .find(html)?.groupValues?.get(1)?.trim().orEmpty()
    }

    fun getUser(username: String): GitHubUser {
        val html = fetchHtml("$WEB/${encode(username)}")
        val name = Regex("""class="p-name[^"]*"[^>]*>\s*(.*?)\s*</span>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)?.let(::cleanHtml)
        val login = Regex("""class="p-nickname[^"]*"[^>]*>\s*(.*?)\s*</span>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)?.let(::cleanHtml) ?: username
        val repoCount = Regex("""Repositories\s*<span[^>]*class="Counter"[^>]*>(\d+)</span>""")
            .find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return GitHubUser(
            login = login.trim().ifBlank { username },
            name = name?.trim()?.takeIf { it.isNotEmpty() },
            avatarUrl = null,
            publicRepos = repoCount,
        )
    }

    /** Every public repository of the account, from the public repositories tab (30 per page). */
    fun getRepos(username: String): List<Repo> {
        val repos = LinkedHashMap<String, Repo>()
        for (page in 1..10) {
            val url =
                if (page == 1) {
                    "$WEB/${encode(username)}?tab=repositories"
                } else {
                    "$WEB/${encode(username)}?tab=repositories&page=$page"
                }
            val html = fetchHtml(url)
            val blocks =
                Regex(
                    """<li class="col-12[^"]*"[^>]*itemtype="http://schema\.org/Code"[^>]*>(.*?)</li>""",
                    RegexOption.DOT_MATCHES_ALL,
                ).findAll(html).map { it.value }.toList()
            var added = 0
            for (block in blocks) {
                // Only public repositories.
                val head = block.substringBefore("itemtype=")
                if (!head.contains("public")) continue
                val link =
                    Regex("""<a href="/([^/"]+)/([^/"]+)"[^>]*itemprop="name codeRepository"[^>]*>\s*(.*?)\s*</a>""", RegexOption.DOT_MATCHES_ALL)
                        .find(block) ?: continue
                val owner = link.groupValues[1]
                val name = cleanHtml(link.groupValues[3]).ifBlank { link.groupValues[2] }
                if (name in repos) continue
                val description =
                    Regex("""<p[^>]*itemprop="description"[^>]*>(.*?)</p>""", RegexOption.DOT_MATCHES_ALL)
                        .find(block)?.groupValues?.get(1)?.let(::cleanHtml)?.takeIf { it.isNotEmpty() }
                val language =
                    Regex("""<span itemprop="programmingLanguage">(.*?)</span>""")
                        .find(block)?.groupValues?.get(1)?.let(::cleanHtml)?.takeIf { it.isNotEmpty() }
                val stars =
                    Regex("""id="repo-stars-counter-star"[^>]*title="([\d,]+)""")
                        .find(block)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() ?: 0
                val forks =
                    Regex("""id="repo-network-counter"[^>]*title="([\d,]+)""")
                        .find(block)?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() ?: 0
                val updated =
                    Regex("""<relative-time[^>]*datetime="([^"]+)"""")
                        .find(block)?.groupValues?.get(1) ?: ""
                val isFork = head.contains(" fork")
                val isArchived = block.contains(">Archived<")
                repos[name] = Repo(
                    id = "$owner/$name".hashCode().toLong(),
                    name = name,
                    fullName = "$owner/$name",
                    description = description,
                    language = language,
                    stars = stars,
                    forks = forks,
                    defaultBranch = "",
                    updatedAt = updated,
                    pushedAt = updated,
                    htmlUrl = "$WEB/$owner/$name",
                    archived = isArchived,
                    fork = isFork,
                )
                added++
            }
            if (added == 0) break
        }
        return repos.values.toList()
    }

    // ---------------------------------------------------------------- actions runs page

    private data class RunsPage(val runs: List<WorkflowRun>, val totalCount: Int)

    private fun parseRunsPage(html: String): RunsPage {
        val scripts =
            Regex(
                """<script type="application/json" data-target="react-app\.embeddedData">(.*?)</script>""",
                RegexOption.DOT_MATCHES_ALL,
            ).findAll(html).map { it.groupValues[1] }.toList()
        for (script in scripts) {
            try {
                val payload = JSONObject(script).optJSONObject("payload") ?: continue
                val route = payload.optJSONObject("allWorkflowRunsRoute") ?: continue
                val array = route.optJSONArray("workflowRuns") ?: continue
                val runs =
                    (0 until array.length()).mapNotNull { index ->
                        val item = array.optJSONObject(index) ?: return@mapNotNull null
                        parseRunJson(item)
                    }
                return RunsPage(runs, route.optInt("totalCount", runs.size))
            } catch (e: Exception) {
                // Try the next script block.
            }
        }
        return RunsPage(emptyList(), 0)
    }

    private fun enumState(status: String): String =
        when (status.uppercase()) {
            "WORKFLOW_RUN_STATUS_COMPLETED" -> "completed"
            "WORKFLOW_RUN_STATUS_IN_PROGRESS" -> "in_progress"
            "WORKFLOW_RUN_STATUS_QUEUED", "WORKFLOW_RUN_STATUS_WAITING", "WORKFLOW_RUN_STATUS_PENDING",
            "WORKFLOW_RUN_STATUS_REQUESTED" -> "queued"
            else -> status.lowercase()
        }

    private fun enumConclusion(conclusion: String?): String? =
        when (conclusion?.uppercase()) {
            null, "" -> null
            "WORKFLOW_RUN_CONCLUSION_SUCCESS" -> "success"
            "WORKFLOW_RUN_CONCLUSION_FAILURE" -> "failure"
            "WORKFLOW_RUN_CONCLUSION_CANCELLED" -> "cancelled"
            "WORKFLOW_RUN_CONCLUSION_SKIPPED" -> "skipped"
            "WORKFLOW_RUN_CONCLUSION_TIMED_OUT" -> "timed_out"
            "WORKFLOW_RUN_CONCLUSION_STARTUP_FAILURE" -> "startup_failure"
            "WORKFLOW_RUN_CONCLUSION_NEUTRAL" -> "neutral"
            "WORKFLOW_RUN_CONCLUSION_STALE" -> "stale"
            "WORKFLOW_RUN_CONCLUSION_ACTION_REQUIRED" -> "action_required"
            else -> conclusion?.lowercase()?.removePrefix("workflow_run_conclusion_")
        }

    private fun parseRunJson(o: JSONObject): WorkflowRun {
        val state = o.optJSONObject("state")
        val created = o.optJSONObject("createdAt")?.optString("timestamp") ?: ""
        val branch = o.optJSONObject("branch")?.optString("title") ?: ""
        val description = o.optJSONObject("description")
        val title = cleanHtml(o.optString("title").ifBlank { o.optString("name", "Run") })
        return WorkflowRun(
            id = o.optString("id").toLongOrNull() ?: 0L,
            name = cleanHtml(o.optString("workflowName").ifBlank { o.optString("name", "Workflow") }),
            displayTitle = title,
            runNumber = o.optInt("runNumber"),
            status = enumState(state?.optString("status") ?: ""),
            conclusion = enumConclusion(state?.optString("conclusion")),
            branch = branch,
            event = "",
            createdAt = created,
            updatedAt = created,
            startedAt = created,
            htmlUrl = o.optString("runUrl").ifBlank { "" },
            actor = description?.optString("actorName")?.takeIf { it.isNotBlank() && it != "null" },
        ).also {
            workflowPathCache["${it.id}"] = o.optString("workflowFilePath")
        }
    }

    private val workflowPathCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** The latest workflow run of a repository, and how many runs it has. Null when there are none. */
    fun getLatestRun(
        owner: String,
        repo: String,
    ): Pair<WorkflowRun?, Int> {
        val page =
            try {
                parseRunsPage(fetchHtml("$WEB/${encode(owner)}/${encode(repo)}/actions"))
            } catch (e: GitHubApiException) {
                if (e.notFound) return null to 0
                throw e
            }
        return page.runs.firstOrNull() to page.totalCount
    }

    /** Workflows of a repository, derived from the runs shown on its public Actions page. */
    fun getWorkflows(
        owner: String,
        repo: String,
    ): List<Workflow> {
        val page =
            try {
                parseRunsPage(fetchHtml("$WEB/${encode(owner)}/${encode(repo)}/actions"))
            } catch (e: GitHubApiException) {
                if (e.notFound) return emptyList()
                throw e
            }
        val groups = LinkedHashMap<String, Workflow>()
        for (run in page.runs) {
            val path = workflowPathCache[run.id.toString()].orEmpty()
            val keyName = if (path.isNotBlank()) path else run.name
            if (keyName !in groups) {
                groups[keyName] =
                    Workflow(
                        id = keyName.hashCode().toLong(),
                        name = run.name,
                        path = path.ifBlank { "workflow" },
                        state = "active",
                    )
            }
        }
        return groups.values.toList()
    }

    fun getRuns(
        owner: String,
        repo: String,
    ): List<WorkflowRun> {
        val page =
            try {
                parseRunsPage(fetchHtml("$WEB/${encode(owner)}/${encode(repo)}/actions"))
            } catch (e: GitHubApiException) {
                if (e.notFound) return emptyList()
                throw e
            }
        return page.runs
    }

    // ---------------------------------------------------------------- run detail: jobs and steps

    /** Fresh state of a run and all its jobs with steps, read from the public run and job pages. */
    fun getRunDetail(
        owner: String,
        repo: String,
        known: WorkflowRun,
    ): Pair<WorkflowRun, List<WorkflowJob>> {
        val fresh =
            try {
                parseRunsPage(fetchHtml("$WEB/${encode(owner)}/${encode(repo)}/actions"))
                    .runs.firstOrNull { it.id == known.id } ?: known
            } catch (e: GitHubApiException) {
                if (e.notFound) known else throw e
            }
        val jobs =
            try {
                getJobs(owner, repo, known.id)
            } catch (e: GitHubApiException) {
                if (e.notFound) emptyList() else throw e
            }
        return fresh to jobs
    }

    fun getJobs(
        owner: String,
        repo: String,
        runId: Long,
    ): List<WorkflowJob> {
        val runHtml = fetchHtml("$WEB/${encode(owner)}/${encode(repo)}/actions/runs/$runId")
        val anchors =
            Regex("""<a class="WorkflowJob-title[^"]*".*?</a>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(runHtml).map { it.value }.toList()
        val jobs = mutableListOf<WorkflowJob>()
        for (anchor in anchors) {
            val jobId = Regex("""/job/(\d+)""").find(anchor)?.groupValues?.get(1)?.toLongOrNull() ?: continue
            val name =
                Regex("""data-target="streaming-graph-job\.name"[^>]*>\s*(.*?)\s*</span>""", RegexOption.DOT_MATCHES_ALL)
                    .find(anchor)?.groupValues?.get(1)?.let(::cleanHtml)
                    ?: Regex("""id="workflow-job-name-[^"]*"[^>]*>\s*(.*?)\s*</a>""", RegexOption.DOT_MATCHES_ALL)
                        .find(anchor)?.groupValues?.get(1)?.let(::cleanHtml)
                    ?: "Job $jobId"
            val jobHtml =
                try {
                    fetchHtml("$WEB/${encode(owner)}/${encode(repo)}/actions/runs/$runId/job/$jobId")
                } catch (e: GitHubApiException) {
                    null
                }
            jobs += parseJob(jobId, name, jobHtml)
        }
        return jobs
    }

    private fun parseJob(jobId: Long, name: String, html: String?): WorkflowJob {
        if (html == null) {
            return WorkflowJob(jobId, name, "in_progress", null, null, null, null, emptyList())
        }
        val steps = mutableListOf<JobStep>()
        for (match in Regex("""<check-step\b([^>]*)>""", RegexOption.DOT_MATCHES_ALL).findAll(html)) {
            val attrs = match.groupValues[1]
            fun attr(key: String): String? =
                Regex("""data-$key="([^"]*)"""").find(attrs)?.groupValues?.get(1)
            val stepName = attr("name")?.let(::cleanHtml) ?: continue
            val number = attr("number")?.toIntOrNull() ?: (steps.size + 1)
            val conclusionRaw = attr("conclusion")?.takeIf { it.isNotBlank() }
            val started = attr("started-at")?.takeIf { it.isNotBlank() }
            val completed = attr("completed-at")?.takeIf { it.isNotBlank() }
            val status: String
            val conclusion: String?
            when {
                conclusionRaw != null -> {
                    status = "completed"
                    conclusion = conclusionRaw.lowercase()
                }
                started != null -> {
                    status = "in_progress"
                    conclusion = null
                }
                else -> {
                    status = "queued"
                    conclusion = null
                }
            }
            steps += JobStep(number = number, name = stepName, status = status, conclusion = conclusion)
        }
        val stepStates = steps.map { it.state }
        val jobStatus: String
        val jobConclusion: String?
        when {
            steps.isEmpty() -> {
                jobStatus = "in_progress"
                jobConclusion = null
            }
            stepStates.any { it == RunState.Failure } -> {
                jobStatus = "completed"
                jobConclusion = "failure"
            }
            stepStates.any { it == RunState.Running } -> {
                jobStatus = "in_progress"
                jobConclusion = null
            }
            stepStates.any { it == RunState.Queued } -> {
                jobStatus = "queued"
                jobConclusion = null
            }
            else -> {
                jobStatus = "completed"
                jobConclusion = "success"
            }
        }
        val started = steps.firstOrNull()?.let { stepStart(html, it.number) }
        val completed =
            if (jobStatus == "completed") {
                steps.lastOrNull()?.let { stepEnd(html, it.number) }
            } else {
                null
            }
        return WorkflowJob(
            id = jobId,
            name = name,
            status = jobStatus,
            conclusion = jobConclusion,
            startedAt = started,
            completedAt = completed,
            runnerName = null,
            steps = steps,
        )
    }

    private fun attrsOfStep(html: String, number: Int): String? =
        Regex("""<check-step\b([^>]*)>""", RegexOption.DOT_MATCHES_ALL).findAll(html)
            .map { it.groupValues[1] }
            .firstOrNull { Regex("""data-number="$number"""").containsMatchIn(it) }

    private fun stepStart(html: String, number: Int): String? =
        attrsOfStep(html, number)?.let { Regex("""data-started-at="([^"]*)"""").find(it)?.groupValues?.get(1) }

    private fun stepEnd(html: String, number: Int): String? =
        attrsOfStep(html, number)?.let { Regex("""data-completed-at="([^"]*)"""").find(it)?.groupValues?.get(1) }

    // ---------------------------------------------------------------- text helpers

    private fun cleanHtml(raw: String): String {
        val withoutTags = raw.replace(Regex("""<[^>]*>"""), " ")
        val text =
            withoutTags
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&nbsp;", " ")
                .replace("\u2026", "…")
        return text.replace(Regex("""\s+"""), " ").trim()
    }
}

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
