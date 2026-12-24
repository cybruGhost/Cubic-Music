@file:Suppress("DEPRECATION")

package app.kreate.android.me.knighthat.updater

import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.it.fast4x.rimusic.appContext
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.typography
import app.it.fast4x.rimusic.utils.bold
import app.it.fast4x.rimusic.utils.semiBold
import app.it.fast4x.rimusic.utils.updateCancelledKey
import app.kreate.android.BuildConfig
import app.kreate.android.R
import app.kreate.android.me.knighthat.updater.worker.ApkInstallWorker
import app.kreate.android.me.knighthat.utils.Repository
import dev.jeziellago.compose.markdowntext.MarkdownText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun DialogText(
    text: String,
    style: TextStyle,
    spacerHeight: Dp = 10.dp
) {
    BasicText(text = text, style = style)
    Spacer(Modifier.height(spacerHeight))
}

private data class RemoteChangelogSection(
    val title: String,
    val body: String
)

private enum class UpdaterPage {
    Overview,
    Changelog,
    DeleteConfirm
}

private fun splitRemoteChangelog(markdown: String): List<RemoteChangelogSection> {
    val lines = markdown.ifBlank { return emptyList() }.lines()
    val sections = mutableListOf<RemoteChangelogSection>()
    var currentTitle = "Highlights"
    val currentBody = mutableListOf<String>()

    fun flush() {
        val body = currentBody.joinToString("\n").trim()
        if (body.isNotBlank()) sections += RemoteChangelogSection(currentTitle, body)
        currentBody.clear()
    }

    lines.forEach { line ->
        val trimmed = line.trim()
        val markdownHeading = trimmed.takeIf { it.startsWith("#") }?.trimStart('#')?.trim()
        val colonHeading = trimmed.takeIf {
            it.endsWith(":") && it.length <= 48 && !it.startsWith("-")
        }?.removeSuffix(":")?.trim()

        if (!markdownHeading.isNullOrBlank() || !colonHeading.isNullOrBlank()) {
            flush()
            currentTitle = markdownHeading ?: colonHeading ?: currentTitle
        } else {
            currentBody += line
        }
    }
    flush()

    return sections.ifEmpty {
        markdown.lines()
            .chunked(8)
            .mapIndexed { index, chunk ->
                RemoteChangelogSection("Part ${index + 1}", chunk.joinToString("\n").trim())
            }
            .filter { it.body.isNotBlank() }
    }
}

@Composable
private fun CollapsibleRemoteChangelogSection(
    section: RemoteChangelogSection,
    expandedByDefault: Boolean
) {
    var expanded by remember(section.title) { mutableStateOf(expandedByDefault) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .animateContentSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                BasicText(
                    text = section.title,
                    style = typography().xs.semiBold.copy(color = colorPalette().text),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colorPalette().accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = if (expanded) "−" else "+",
                        style = typography().s.bold.copy(color = colorPalette().accent)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(120))
            ) {
                MarkdownText(
                    modifier = Modifier.padding(top = 12.dp),
                    markdown = section.body,
                    maxLines = 120,
                    style = typography().xs.copy(color = colorPalette().textSecondary)
                )
            }
        }
    }
}

object NewUpdateAvailableDialog {

    var isCancelled: Boolean by mutableStateOf(!BuildConfig.IS_AUTOUPDATE)
    var isActive: Boolean by mutableStateOf(false)

    private var page by mutableStateOf(UpdaterPage.Overview)
    private var changelogText by mutableStateOf("")
    private var isDownloading by mutableStateOf(false)
    private var downloadProgress by mutableStateOf(0f)
    private var downloadedBytes by mutableStateOf(0L)
    private var totalBytes by mutableStateOf(0L)
    private var bytesPerSecond by mutableStateOf(0L)
    private var isDownloaded by mutableStateOf(false)
    private var isInstalling by mutableStateOf(false)
    private var installationStep by mutableStateOf("")
    private var parserFailed by mutableStateOf(false)
    private var downloadFolderHasFiles by mutableStateOf(false)
    private var downloadFolderHasStaleUpdate by mutableStateOf(false)
    private var lastDownloadError by mutableStateOf<String?>(null)

    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun currentBuildOrNull(): GithubRelease.Build? =
        runCatching { Updater.build }.getOrNull()

    private fun refreshDownloadFolderState() {
        val build = currentBuildOrNull()
        downloadFolderHasFiles = ApkInstallWorker.hasDownloadedArtifacts()
        downloadFolderHasStaleUpdate = if (build != null) {
            ApkInstallWorker.hasStaleDownloadedApk(build.name, Updater.latestVersionName)
        } else {
            false
        }
    }

    private fun checkIfAlreadyDownloaded() {
        val build = currentBuildOrNull()
        refreshDownloadFolderState()
        isDownloaded = build != null && ApkInstallWorker.isApkDownloaded(
            build.name,
            Updater.latestVersionName
        )

        if (isDownloaded && build != null) {
            val size = ApkInstallWorker.getDownloadedApkSizeBytes(
                build.name,
                Updater.latestVersionName
            )
            downloadedBytes = size
            totalBytes = size.coerceAtLeast(build.size.toLong())
            downloadProgress = 1f
        }
    }

    fun onDismiss() {
        isCancelled = true
        isActive = false
        page = UpdaterPage.Overview
        isDownloading = false
        isDownloaded = false
        isInstalling = false
        installationStep = ""
        downloadProgress = 0f
        downloadedBytes = 0L
        totalBytes = 0L
        bytesPerSecond = 0L
        parserFailed = false
        downloadFolderHasStaleUpdate = false
        lastDownloadError = null

        appContext().getSharedPreferences("settings", 0)
            .edit()
            .putBoolean(updateCancelledKey, true)
            .apply()
    }

    private fun updateProgress(details: ApkInstallWorker.Companion.DownloadProgress) {
        downloadProgress = details.fraction.coerceIn(0f, 1f)
        downloadedBytes = details.bytesDownloaded.coerceAtLeast(0L)
        totalBytes = details.bytesTotal.coerceAtLeast(0L)
        bytesPerSecond = details.bytesPerSecond.coerceAtLeast(0L)
    }

    private fun startAutoInstall() {
        val build = currentBuildOrNull()
        if (build == null || build.downloadUrl.isBlank()) {
            parserFailed = true
            lastDownloadError = "The updater could not resolve a download package."
            return
        }

        checkIfAlreadyDownloaded()
        if (isDownloaded) {
            startInstallation()
            return
        }

        isDownloading = true
        isInstalling = false
        lastDownloadError = null
        downloadProgress = 0f
        downloadedBytes = 0L
        totalBytes = build.size.toLong()
        bytesPerSecond = 0L

        ApkInstallWorker.startDownloadAndInstall(
            context = appContext(),
            downloadUrl = build.downloadUrl,
            fileName = build.name,
            expectedVersionName = Updater.latestVersionName,
            onProgress = { progress -> downloadProgress = progress.coerceIn(0f, 1f) },
            onComplete = {
                isDownloading = false
                bytesPerSecond = 0L
                checkIfAlreadyDownloaded()
                if (!isDownloaded) {
                    lastDownloadError = "The downloaded APK does not match the expected update."
                }
            },
            onError = { error ->
                isDownloading = false
                isDownloaded = false
                bytesPerSecond = 0L
                lastDownloadError = error
                refreshDownloadFolderState()
            },
            onProgressDetails = ::updateProgress,
            openFallbackOnError = false
        )
    }

    private fun reDownloadApk() {
        val build = currentBuildOrNull()
        if (build == null || build.downloadUrl.isBlank()) {
            parserFailed = true
            return
        }

        isDownloaded = false
        isDownloading = true
        isInstalling = false
        lastDownloadError = null
        downloadProgress = 0f
        downloadedBytes = 0L
        totalBytes = build.size.toLong()
        bytesPerSecond = 0L

        ApkInstallWorker.reDownloadApk(
            context = appContext(),
            downloadUrl = build.downloadUrl,
            fileName = build.name,
            expectedVersionName = Updater.latestVersionName,
            onProgress = { progress -> downloadProgress = progress.coerceIn(0f, 1f) },
            onComplete = {
                isDownloading = false
                bytesPerSecond = 0L
                checkIfAlreadyDownloaded()
                if (!isDownloaded) {
                    lastDownloadError = "The downloaded APK is not valid for this release."
                }
            },
            onError = { error ->
                isDownloading = false
                isDownloaded = false
                bytesPerSecond = 0L
                lastDownloadError = error
                refreshDownloadFolderState()
            },
            onProgressDetails = ::updateProgress,
            openFallbackOnError = false
        )
    }

    private fun cancelDownload() {
        ApkInstallWorker.cancelDownload()
        isDownloading = false
        downloadProgress = 0f
        downloadedBytes = 0L
        totalBytes = currentBuildOrNull()?.size?.toLong() ?: 0L
        bytesPerSecond = 0L
        refreshDownloadFolderState()
        Toast.makeText(appContext(), "Download cancelled", Toast.LENGTH_SHORT).show()
    }

    private fun deleteDownloadedApk() {
        val build = currentBuildOrNull() ?: return
        val deleted = ApkInstallWorker.deleteDownloadedApk(build.name)
        if (deleted) {
            isDownloaded = false
            isDownloading = false
            downloadProgress = 0f
            downloadedBytes = 0L
            totalBytes = build.size.toLong()
            bytesPerSecond = 0L
            lastDownloadError = null
            refreshDownloadFolderState()
        }
    }

    private fun startInstallation() {
        val build = currentBuildOrNull() ?: return
        if (isInstalling) return

        isInstalling = true
        installationStep = "Verifying update package…"
        lastDownloadError = null

        uiScope.launch {
            delay(220)
            val valid = withContext(Dispatchers.IO) {
                ApkInstallWorker.isApkDownloaded(build.name, Updater.latestVersionName)
            }

            if (!valid) {
                isInstalling = false
                isDownloaded = false
                installationStep = ""
                lastDownloadError = "The update file is missing or no longer valid."
                refreshDownloadFolderState()
                return@launch
            }

            installationStep = "Opening Android installer…"
            delay(160)

            val success = ApkInstallWorker.installDownloadedApk(
                appContext(),
                build.name,
                Updater.latestVersionName,
                openFallbackOnError = false
            )

            if (success) {
                installationStep = "Installer opened"
                delay(450)
                isActive = false
                page = UpdaterPage.Overview
            } else {
                installationStep = ""
                isInstalling = false
                lastDownloadError = "Android could not open the installer."
            }
        }
    }

    @Composable
    fun Render() {
        if (isCancelled || !isActive) return

        val uriHandler = LocalUriHandler.current
        val build = currentBuildOrNull()
        val latestVersion = Updater.latestVersionName.ifBlank {
            Updater.githubRelease?.tagName.orEmpty()
        }.ifBlank { "Unknown" }

        LaunchedEffect(isActive, latestVersion) {
            if (!isActive) return@LaunchedEffect
            page = UpdaterPage.Overview
            parserFailed = build == null || build.downloadUrl.isBlank() || Updater.githubRelease == null
            if (!parserFailed) checkIfAlreadyDownloaded()
            changelogText = Updater.githubRelease?.body.orEmpty()
            lastDownloadError = null
        }

        Dialog(
            onDismissRequest = {
                when {
                    page != UpdaterPage.Overview -> page = UpdaterPage.Overview
                    isDownloading || isInstalling -> Unit
                    else -> onDismiss()
                }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.46f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .fillMaxHeight(0.94f),
                    colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
                    shape = RoundedCornerShape(30.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
                ) {
                    when (page) {
                        UpdaterPage.Overview -> OverviewPage(
                            currentVersion = BuildConfig.VERSION_NAME,
                            latestVersion = latestVersion,
                            build = build,
                            onOpenChangelog = {
                                changelogText = Updater.githubRelease?.body.orEmpty()
                                page = UpdaterPage.Changelog
                            },
                            onDelete = { page = UpdaterPage.DeleteConfirm },
                            onOpenFallback = {
                                val fallback = "${Repository.GITHUB}/${Repository.LATEST_TAG_URL}"
                                runCatching { uriHandler.openUri(fallback) }
                            }
                        )

                        UpdaterPage.Changelog -> ChangelogPage(
                            version = latestVersion,
                            changelog = changelogText,
                            onBack = { page = UpdaterPage.Overview }
                        )

                        UpdaterPage.DeleteConfirm -> DeleteConfirmPage(
                            onBack = { page = UpdaterPage.Overview },
                            onDelete = {
                                deleteDownloadedApk()
                                page = UpdaterPage.Overview
                            }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun OverviewPage(
        currentVersion: String,
        latestVersion: String,
        build: GithubRelease.Build?,
        onOpenChangelog: () -> Unit,
        onDelete: () -> Unit,
        onOpenFallback: () -> Unit
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            UpdaterTopBar(
                title = "Cubic Music updater",
                subtitle = when {
                    parserFailed -> "Update service needs your attention"
                    isInstalling -> "Handing off to Android"
                    isDownloaded -> "Ready to install"
                    isDownloading -> "Downloading the latest version"
                    else -> "A fresher build is ready"
                },
                iconRes = when {
                    parserFailed -> R.drawable.alert
                    isInstalling || isDownloaded -> R.drawable.install
                    isDownloading -> R.drawable.download
                    else -> R.drawable.update
                },
                showBack = false,
                closeEnabled = !isDownloading && !isInstalling,
                onBack = {},
                onClose = { onDismiss() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
            ) {
                Spacer(Modifier.height(6.dp))

                VersionHero(
                    currentVersion = currentVersion,
                    latestVersion = latestVersion,
                    build = build
                )

                Spacer(Modifier.height(14.dp))

                StatusSteps()

                Spacer(Modifier.height(14.dp))

                when {
                    parserFailed -> ParserFailedCard(onOpenFallback)
                    isInstalling -> InstallingCard()
                    isDownloading -> DownloadingCard()
                    isDownloaded -> ReadyCard(build)
                    else -> UpdateReadyCard(build)
                }

                if (downloadFolderHasStaleUpdate && !isDownloading && !isDownloaded) {
                    Spacer(Modifier.height(12.dp))
                    StaleUpdateCard(onDelete)
                }

                lastDownloadError?.takeIf { it.isNotBlank() }?.let { error ->
                    Spacer(Modifier.height(12.dp))
                    MessageCard(
                        iconRes = R.drawable.alert,
                        title = "Download problem",
                        body = error,
                        tint = Color(0xFFFF6B6B)
                    )
                }

                if (!parserFailed && changelogText.isNotBlank() && !isDownloading && !isInstalling) {
                    Spacer(Modifier.height(12.dp))
                    ChangelogPreview(changelogText, onOpenChangelog)
                }

                Spacer(Modifier.height(18.dp))
            }

            BottomActions(
                build = build,
                onOpenChangelog = onOpenChangelog,
                onDelete = onDelete,
                onOpenFallback = onOpenFallback
            )
        }
    }

    @Composable
    private fun UpdaterTopBar(
        title: String,
        subtitle: String,
        iconRes: Int,
        showBack: Boolean,
        closeEnabled: Boolean,
        onBack: () -> Unit,
        onClose: () -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                RoundIconButton(
                    iconRes = R.drawable.arrow_left,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(colorPalette().accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = colorPalette().accent,
                        modifier = Modifier.size(23.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
            }

            Column(Modifier.weight(1f)) {
                BasicText(
                    text = title,
                    style = typography().s.bold.copy(color = colorPalette().text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                BasicText(
                    text = subtitle,
                    style = typography().xxs.copy(color = colorPalette().textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!showBack) {
                Spacer(Modifier.width(8.dp))
                RoundIconButton(
                    iconRes = R.drawable.close,
                    contentDescription = "Close",
                    enabled = closeEnabled,
                    onClick = onClose
                )
            }
        }
    }

    @Composable
    private fun RoundIconButton(
        iconRes: Int,
        contentDescription: String,
        enabled: Boolean = true,
        onClick: () -> Unit
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(colorPalette().background2)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = if (enabled) colorPalette().text else colorPalette().textSecondary.copy(alpha = 0.35f),
                modifier = Modifier.size(19.dp)
            )
        }
    }

    @Composable
    private fun VersionHero(
        currentVersion: String,
        latestVersion: String,
        build: GithubRelease.Build?
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(19.dp))
                            .background(colorPalette().accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.update),
                            contentDescription = null,
                            tint = colorPalette().accent,
                            modifier = Modifier.size(29.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        BasicText(
                            text = "Keep the music fresh",
                            style = typography().m.bold.copy(color = colorPalette().text)
                        )
                        Spacer(Modifier.height(4.dp))
                        BasicText(
                            text = "Update Cubic Music without leaving the app.",
                            style = typography().xs.copy(color = colorPalette().textSecondary)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VersionPill("Installed", currentVersion, Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 9.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colorPalette().background2),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = "→",
                            style = typography().xs.bold.copy(color = colorPalette().accent)
                        )
                    }
                    VersionPill("Latest", latestVersion, Modifier.weight(1f))
                }

                val releaseSize = when {
                    totalBytes > 0L -> totalBytes
                    build != null && build.size > 0u -> build.size.toLong()
                    else -> 0L
                }
                if (releaseSize > 0L) {
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        text = "Package size  •  ${formatBytes(releaseSize)}",
                        style = typography().xxs.copy(color = colorPalette().textSecondary)
                    )
                }
            }
        }
    }

    @Composable
    private fun VersionPill(label: String, version: String, modifier: Modifier = Modifier) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(colorPalette().background2)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            BasicText(
                text = label,
                style = typography().xxs.copy(color = colorPalette().textSecondary)
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = version.removePrefix("v"),
                style = typography().xs.semiBold.copy(color = colorPalette().text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    @Composable
    private fun StatusSteps() {
        val activeIndex = when {
            isInstalling -> 3
            isDownloaded -> 2
            isDownloading -> 1
            else -> 0
        }
        val labels = listOf("Found", "Download", "Ready", "Install")

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEachIndexed { index, label ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(if (index == activeIndex) 28.dp else 24.dp)
                            .clip(CircleShape)
                            .background(
                                if (index <= activeIndex) colorPalette().accent
                                else colorPalette().background2
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = if (index < activeIndex) "✓" else (index + 1).toString(),
                            style = typography().xxs.bold.copy(
                                color = if (index <= activeIndex) Color.White else colorPalette().textSecondary
                            )
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    BasicText(
                        text = label,
                        style = typography().xxs.copy(
                            color = if (index <= activeIndex) colorPalette().text else colorPalette().textSecondary
                        )
                    )
                }
                if (index != labels.lastIndex) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 7.dp)
                            .height(2.dp)
                            .background(
                                if (index < activeIndex) colorPalette().accent.copy(alpha = 0.8f)
                                else colorPalette().background2
                            )
                    )
                }
            }
        }
    }

    @Composable
    private fun UpdateReadyCard(build: GithubRelease.Build?) {
        MessageCard(
            iconRes = R.drawable.download,
            title = "Update available",
            body = build?.let {
                if (it.size > 0u) "Ready to download ${formatBytes(it.size.toLong())}."
                else "The latest Cubic Music package is ready to download."
            } ?: "The latest Cubic Music package is ready to download.",
            tint = colorPalette().accent
        )
    }

    @Composable
    private fun DownloadingCard() {
        val animatedProgress by animateFloatAsState(
            targetValue = downloadProgress.coerceIn(0f, 1f),
            animationSpec = tween(220)
        )
        val percent = (animatedProgress * 100f).roundToInt().coerceIn(0, 100)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(17.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colorPalette().accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.download),
                            contentDescription = null,
                            tint = colorPalette().accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        BasicText(
                            text = "Downloading update",
                            style = typography().s.semiBold.copy(color = colorPalette().text)
                        )
                        Spacer(Modifier.height(3.dp))
                        BasicText(
                            text = when {
                                downloadedBytes > 0L && totalBytes > 0L ->
                                    "${formatBytes(downloadedBytes)} of ${formatBytes(totalBytes)}"
                                totalBytes > 0L -> "Preparing ${formatBytes(totalBytes)}"
                                else -> "Preparing download…"
                            },
                            style = typography().xxs.copy(color = colorPalette().textSecondary)
                        )
                    }
                    BasicText(
                        text = "$percent%",
                        style = typography().m.bold.copy(color = colorPalette().accent)
                    )
                }

                Spacer(Modifier.height(15.dp))
                SmoothProgressBar(animatedProgress)
                Spacer(Modifier.height(9.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    BasicText(
                        text = if (bytesPerSecond > 0L) "${formatBytes(bytesPerSecond)}/s" else "Starting…",
                        style = typography().xxs.semiBold.copy(color = colorPalette().text)
                    )
                    Spacer(Modifier.weight(1f))
                    BasicText(
                        text = "You can cancel before installation",
                        style = typography().xxs.copy(color = colorPalette().textSecondary)
                    )
                }
            }
        }
    }

    @Composable
    private fun ReadyCard(build: GithubRelease.Build?) {
        val size = when {
            downloadedBytes > 0L -> downloadedBytes
            build != null && build.size > 0u -> build.size.toLong()
            else -> 0L
        }
        MessageCard(
            iconRes = R.drawable.install,
            title = "Ready to install",
            body = if (size > 0L) {
                "${formatBytes(size)} downloaded and verified. Android will confirm before replacing the current app."
            } else {
                "The update was downloaded and verified. Android will confirm before replacing the current app."
            },
            tint = Color(0xFF52C77B)
        )
    }

    @Composable
    private fun InstallingCard() {
        MessageCard(
            iconRes = R.drawable.install,
            title = "Opening installer",
            body = installationStep.ifBlank { "Preparing Android's package installer…" },
            tint = Color(0xFF6EA8FE)
        )
    }

    @Composable
    private fun ParserFailedCard(onOpenFallback: () -> Unit) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(17.dp)) {
                MessageHeader(
                    iconRes = R.drawable.alert,
                    title = "Couldn’t prepare in-app update",
                    tint = Color(0xFFFFB454)
                )
                Spacer(Modifier.height(9.dp))
                BasicText(
                    text = "The version check did not return a usable APK. You can still open the official release page.",
                    style = typography().xs.copy(color = colorPalette().textSecondary)
                )
                Spacer(Modifier.height(14.dp))
                InlineAction(text = "Open official release", onClick = onOpenFallback)
            }
        }
    }

    @Composable
    private fun StaleUpdateCard(onDelete: () -> Unit) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFFFB454).copy(alpha = 0.28f), RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFB454).copy(alpha = 0.07f)),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.alert),
                    contentDescription = null,
                    tint = Color(0xFFFFB454),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(
                        text = "Old updater file found",
                        style = typography().xs.semiBold.copy(color = colorPalette().text)
                    )
                    Spacer(Modifier.height(3.dp))
                    BasicText(
                        text = "Remove it before downloading this version.",
                        style = typography().xxs.copy(color = colorPalette().textSecondary)
                    )
                }
                Spacer(Modifier.width(10.dp))
                InlineAction("Remove", onDelete)
            }
        }
    }

    @Composable
    private fun MessageCard(iconRes: Int, title: String, body: String, tint: Color) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(17.dp)) {
                MessageHeader(iconRes, title, tint)
                Spacer(Modifier.height(9.dp))
                BasicText(
                    text = body,
                    style = typography().xs.copy(color = colorPalette().textSecondary)
                )
            }
        }
    }

    @Composable
    private fun MessageHeader(iconRes: Int, title: String, tint: Color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(11.dp))
            BasicText(
                text = title,
                style = typography().s.semiBold.copy(color = colorPalette().text)
            )
        }
    }

    @Composable
    private fun SmoothProgressBar(progress: Float) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(colorPalette().background2)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colorPalette().accent)
            )
        }
    }

    @Composable
    private fun ChangelogPreview(markdown: String, onOpenChangelog: () -> Unit) {
        val preview = remember(markdown) {
            markdown
                .lines()
                .map { it.trim().removePrefix("-").removePrefix("*").trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                .orEmpty()
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenChangelog),
            colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
            shape = RoundedCornerShape(22.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colorPalette().background2),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.changelog_list),
                        contentDescription = null,
                        tint = colorPalette().accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(
                        text = "What’s new",
                        style = typography().xs.semiBold.copy(color = colorPalette().text)
                    )
                    Spacer(Modifier.height(3.dp))
                    BasicText(
                        text = preview.ifBlank { "See the release notes for this version." },
                        style = typography().xxs.copy(color = colorPalette().textSecondary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                BasicText(
                    text = "View",
                    style = typography().xxs.semiBold.copy(color = colorPalette().accent)
                )
            }
        }
    }

    @Composable
    private fun BottomActions(
        build: GithubRelease.Build?,
        onOpenChangelog: () -> Unit,
        onDelete: () -> Unit,
        onOpenFallback: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorPalette().background1)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            when {
                parserFailed -> {
                    UpdaterButton(
                        text = "Open official release",
                        iconRes = R.drawable.globe,
                        primary = true,
                        onClick = onOpenFallback
                    )
                }

                isInstalling -> {
                    UpdaterButton(
                        text = "Opening Android installer…",
                        iconRes = R.drawable.install,
                        primary = true,
                        enabled = false,
                        onClick = {}
                    )
                }

                isDownloading -> {
                    UpdaterButton(
                        text = "Cancel download",
                        iconRes = R.drawable.close,
                        primary = false,
                        danger = true,
                        onClick = { cancelDownload() }
                    )
                }

                isDownloaded -> {
                    UpdaterButton(
                        text = "Install update",
                        iconRes = R.drawable.install,
                        primary = true,
                        onClick = { startInstallation() }
                    )
                    Spacer(Modifier.height(9.dp))
                    Row(Modifier.fillMaxWidth()) {
                        UpdaterButton(
                            text = "Re-download",
                            iconRes = R.drawable.download,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = { reDownloadApk() }
                        )
                        Spacer(Modifier.width(9.dp))
                        UpdaterButton(
                            text = "Delete",
                            iconRes = R.drawable.trash,
                            primary = false,
                            danger = true,
                            modifier = Modifier.weight(1f),
                            onClick = onDelete
                        )
                    }
                }

                else -> {
                    UpdaterButton(
                        text = if (build == null) "Open release" else "Download update",
                        iconRes = if (build == null) R.drawable.globe else R.drawable.download,
                        primary = true,
                        onClick = if (build == null) onOpenFallback else ({ startAutoInstall() })
                    )
                    if (changelogText.isNotBlank()) {
                        Spacer(Modifier.height(9.dp))
                        UpdaterButton(
                            text = "View what’s new",
                            iconRes = R.drawable.changelog_list,
                            primary = false,
                            onClick = onOpenChangelog
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun UpdaterButton(
        text: String,
        iconRes: Int,
        primary: Boolean,
        modifier: Modifier = Modifier,
        danger: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit
    ) {
        val background = when {
            !enabled -> colorPalette().background2
            danger -> Color(0xFFFF5E68).copy(alpha = 0.13f)
            primary -> colorPalette().accent
            else -> colorPalette().background2
        }
        val foreground = when {
            !enabled -> colorPalette().textSecondary.copy(alpha = 0.45f)
            danger -> Color(0xFFFF6B73)
            primary -> Color.White
            else -> colorPalette().text
        }

        Card(
            modifier = modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick),
            colors = CardDefaults.cardColors(containerColor = background),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(9.dp))
                BasicText(
                    text = text,
                    style = typography().xs.semiBold.copy(color = foreground),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    @Composable
    private fun InlineAction(text: String, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(colorPalette().accent.copy(alpha = 0.12f))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicText(
                text = text,
                style = typography().xxs.semiBold.copy(color = colorPalette().accent),
                maxLines = 1
            )
        }
    }

    @Composable
    private fun ChangelogPage(version: String, changelog: String, onBack: () -> Unit) {
        Column(Modifier.fillMaxSize()) {
            UpdaterTopBar(
                title = "What’s new",
                subtitle = "Version ${version.removePrefix("v")}",
                iconRes = R.drawable.changelog_list,
                showBack = true,
                closeEnabled = true,
                onBack = onBack,
                onClose = {}
            )

            val sections = remember(changelog) { splitRemoteChangelog(changelog) }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
                if (sections.isEmpty()) {
                    MessageCard(
                        iconRes = R.drawable.changelog_list,
                        title = "No release notes",
                        body = "There are no written changes for this version.",
                        tint = colorPalette().accent
                    )
                } else {
                    sections.forEachIndexed { index, section ->
                        CollapsibleRemoteChangelogSection(
                            section = section,
                            expandedByDefault = index == 0
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                UpdaterButton(
                    text = "Back to update",
                    iconRes = R.drawable.arrow_left,
                    primary = true,
                    onClick = onBack
                )
            }
        }
    }

    @Composable
    private fun DeleteConfirmPage(onBack: () -> Unit, onDelete: () -> Unit) {
        Column(Modifier.fillMaxSize()) {
            UpdaterTopBar(
                title = "Remove update file?",
                subtitle = "This only deletes the downloaded APK",
                iconRes = R.drawable.trash,
                showBack = true,
                closeEnabled = true,
                onBack = onBack,
                onClose = {}
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF5E68).copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.trash),
                        contentDescription = null,
                        tint = Color(0xFFFF6670),
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(Modifier.height(20.dp))
                BasicText(
                    text = "Delete downloaded update?",
                    style = typography().m.bold.copy(color = colorPalette().text),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                BasicText(
                    text = "Cubic Music itself will not be removed. You’ll simply need to download this update again before installing it.",
                    style = typography().xs.copy(color = colorPalette().textSecondary),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                UpdaterButton(
                    text = "Delete file",
                    iconRes = R.drawable.trash,
                    primary = false,
                    danger = true,
                    onClick = onDelete
                )
                Spacer(Modifier.height(9.dp))
                UpdaterButton(
                    text = "Keep it",
                    iconRes = R.drawable.arrow_left,
                    primary = true,
                    onClick = onBack
                )
            }
        }
    }

    @Composable
    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        return Formatter.formatShortFileSize(LocalContext.current, bytes)
    }
}
