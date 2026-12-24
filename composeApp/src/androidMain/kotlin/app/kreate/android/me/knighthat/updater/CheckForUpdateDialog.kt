package app.kreate.android.me.knighthat.updater

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.enums.CheckUpdateState
import app.it.fast4x.rimusic.typography
import app.it.fast4x.rimusic.utils.bold
import app.it.fast4x.rimusic.utils.checkBetaUpdatesKey
import app.it.fast4x.rimusic.utils.checkUpdateStateKey
import app.it.fast4x.rimusic.utils.rememberPreference
import app.it.fast4x.rimusic.utils.semiBold
import app.kreate.android.BuildConfig
import app.kreate.android.R
import kotlinx.coroutines.launch

object CheckForUpdateDialog {

    var isActive: Boolean by mutableStateOf(false)
    private var isChecking: Boolean by mutableStateOf(false)

    fun onDismiss() {
        isActive = false
        isChecking = false
    }

    @Composable
    fun Render() {
        if (!isActive) return

        var checkUpdateState by rememberPreference(checkUpdateStateKey, CheckUpdateState.Enabled)
        var checkBetaUpdates by rememberPreference(
            checkBetaUpdatesKey,
            BuildConfig.VERSION_NAME.endsWith("-b")
        )
        val scope = rememberCoroutineScope()

        Dialog(
            onDismissRequest = { if (!isChecking) onDismiss() },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.44f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp),
                    colors = CardDefaults.cardColors(containerColor = colorPalette().background1),
                    shape = RoundedCornerShape(30.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(42.dp)
                                .size(width = 42.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(colorPalette().textSecondary.copy(alpha = 0.22f))
                        )

                        Spacer(Modifier.size(16.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(colorPalette().accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.update),
                                    contentDescription = null,
                                    tint = colorPalette().accent,
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                BasicText(
                                    text = "Check for updates",
                                    style = typography().m.bold.copy(color = colorPalette().text)
                                )
                                Spacer(Modifier.size(3.dp))
                                BasicText(
                                    text = "Cubic Music ${BuildConfig.VERSION_NAME.removePrefix("v")}",
                                    style = typography().xxs.copy(color = colorPalette().textSecondary)
                                )
                            }
                        }

                        Spacer(Modifier.size(18.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = colorPalette().background2),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                BasicText(
                                    text = "Find the latest build",
                                    style = typography().s.semiBold.copy(color = colorPalette().text)
                                )
                                Spacer(Modifier.size(6.dp))
                                BasicText(
                                    text = "The updater compares your installed version with the available release and only offers a newer compatible APK.",
                                    style = typography().xs.copy(color = colorPalette().textSecondary)
                                )
                                Spacer(Modifier.size(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    InfoChip("Installed", BuildConfig.VERSION_NAME.removePrefix("v"), Modifier.weight(1f))
                                    InfoChip(
                                        "Channel",
                                        if (checkBetaUpdates) "Beta + stable" else "Stable",
                                        Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.size(14.dp))

                        AnimatedVisibility(
                            visible = isChecking,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = colorPalette().accent.copy(alpha = 0.10f)
                                ),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.update),
                                        contentDescription = null,
                                        tint = colorPalette().accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        BasicText(
                                            text = "Checking latest version…",
                                            style = typography().xs.semiBold.copy(color = colorPalette().text)
                                        )
                                        Spacer(Modifier.size(2.dp))
                                        BasicText(
                                            text = "Comparing the available releases with this device.",
                                            style = typography().xxs.copy(color = colorPalette().textSecondary)
                                        )
                                    }
                                }
                            }
                        }

                        if (isChecking) Spacer(Modifier.size(9.dp))

                        ActionButton(
                            text = if (isChecking) "Checking…" else "Check latest version",
                            iconRes = R.drawable.update,
                            primary = true,
                            enabled = !isChecking,
                            onClick = {
                                if (!isChecking) {
                                    isChecking = true
                                    val checkJob = Updater.checkForUpdate(
                                        isForced = true,
                                        checkBetaUpdates = checkBetaUpdates
                                    )
                                    scope.launch {
                                        checkJob.join()
                                        isChecking = false
                                        onDismiss()
                                    }
                                }
                            }
                        )

                        Spacer(Modifier.size(9.dp))

                        ActionButton(
                            text = "Not now",
                            iconRes = R.drawable.arrow_left,
                            primary = false,
                            enabled = !isChecking,
                            onClick = { onDismiss() }
                        )

                        if (checkUpdateState != CheckUpdateState.Disabled) {
                            Spacer(Modifier.size(9.dp))
                            ActionButton(
                                text = "Turn off automatic checks",
                                iconRes = R.drawable.close,
                                primary = false,
                                danger = true,
                                enabled = !isChecking,
                                onClick = {
                                    checkUpdateState = CheckUpdateState.Disabled
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun InfoChip(label: String, value: String, modifier: Modifier = Modifier) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(colorPalette().background1)
                .padding(horizontal = 11.dp, vertical = 9.dp)
        ) {
            BasicText(
                text = label,
                style = typography().xxs.copy(color = colorPalette().textSecondary)
            )
            Spacer(Modifier.size(3.dp))
            BasicText(
                text = value,
                style = typography().xxs.semiBold.copy(color = colorPalette().text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    @Composable
    private fun ActionButton(
        text: String,
        iconRes: Int,
        primary: Boolean,
        danger: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit
    ) {
        val background = when {
            !enabled -> colorPalette().background2
            danger -> Color(0xFFFF5E68).copy(alpha = 0.12f)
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
            modifier = Modifier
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
                    style = typography().xs.semiBold.copy(color = foreground)
                )
            }
        }
    }
}
