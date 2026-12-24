package app.it.fast4x.rimusic.extensions.games.pacman

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.it.fast4x.rimusic.ui.styling.LocalAppearance
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

private enum class BalloonDifficulty(
    val label: String,
    val durationSeconds: Int,
    val spawnSeconds: Float,
    val balloonSpeed: Float,
    val bulletSpeed: Float,
) {
    EASY("Easy", 75, 0.86f, 145f, 840f),
    NORMAL("Normal", 60, 0.66f, 190f, 930f),
    HARD("Hard", 50, 0.48f, 245f, 1040f),
}

private data class Balloon(
    val id: Long,
    val x: Float,
    val y: Float,
    val radius: Float,
    val color: Color,
    val speed: Float,
    val wobble: Float,
)

private data class Bullet(
    val id: Long,
    val x: Float,
    val y: Float,
    val speed: Float,
)

private data class Bird(
    val id: Long,
    val x: Float,
    val y: Float,
    val direction: Float,
    val speed: Float,
    val wing: Float,
)

private data class FallingTank(
    val id: Long,
    val x: Float,
    val y: Float,
    val speed: Float,
    val width: Float,
    val height: Float,
    val hitPoints: Int,
    val maxHitPoints: Int,
)

@Composable
fun Pacman() {
    val appearance = LocalAppearance.current
    val colors = appearance.colorPalette
    val typography = appearance.typography

    var difficulty by remember { mutableStateOf(BalloonDifficulty.NORMAL) }
    var playing by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var timeLeftMs by remember { mutableLongStateOf(difficulty.durationSeconds * 1000L) }
    var balloons by remember { mutableStateOf<List<Balloon>>(emptyList()) }
    var bullets by remember { mutableStateOf<List<Bullet>>(emptyList()) }
    var birds by remember { mutableStateOf<List<Bird>>(emptyList()) }
    var tanks by remember { mutableStateOf<List<FallingTank>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var cannonX by remember { mutableFloatStateOf(0f) }
    var nextId by remember { mutableLongStateOf(1L) }
    var lastShotAt by remember { mutableLongStateOf(0L) }
    var cannonHitUntilMs by remember { mutableLongStateOf(0L) }

    fun resetGame(start: Boolean) {
        score = 0
        lives = 3
        timeLeftMs = difficulty.durationSeconds * 1000L
        balloons = emptyList()
        bullets = emptyList()
        birds = emptyList()
        tanks = emptyList()
        gameOver = false
        playing = start
        lastShotAt = 0L
        cannonHitUntilMs = 0L
    }

    fun shoot(height: Float, now: Long = System.currentTimeMillis(), force: Boolean = false) {
        if (!playing || height <= 0f) return
        if (!force && now - lastShotAt < 130L) return
        lastShotAt = now
        bullets = bullets + Bullet(
            id = nextId++,
            x = cannonX,
            y = height - 94f,
            speed = difficulty.bulletSpeed,
        )
    }

    LaunchedEffect(cannonHitUntilMs) {
        val remainingMs = cannonHitUntilMs - System.currentTimeMillis()
        if (remainingMs > 0L) {
            delay(remainingMs)
            cannonHitUntilMs = 0L
        }
    }

    fun spawnBalloon(width: Float, height: Float, pressure: Float): Balloon {
        val radius = Random.nextFloat() * 15f + 27f
        val palette = listOf(
            Color(0xFFFF4F77),
            Color(0xFF39B5FF),
            Color(0xFFFFCB45),
            Color(0xFF55D77A),
            Color(0xFFAA62FF),
            Color(0xFFFF884D),
        )
        return Balloon(
            id = nextId++,
            x = radius + Random.nextFloat() * max(1f, width - radius * 2f),
            y = height + radius + Random.nextFloat() * 70f,
            radius = radius,
            color = palette.random(),
            speed = difficulty.balloonSpeed + pressure * 78f + Random.nextFloat() * 44f,
            wobble = Random.nextFloat() * 64f + 22f,
        )
    }

    fun spawnBird(width: Float, height: Float, pressure: Float): Bird {
        val fromLeft = Random.nextBoolean()
        val y = 82f + Random.nextFloat() * max(80f, height * 0.34f)
        return Bird(
            id = nextId++,
            x = if (fromLeft) -48f else width + 48f,
            y = y,
            direction = if (fromLeft) 1f else -1f,
            speed = 180f + difficulty.ordinal * 42f + pressure * 35f,
            wing = Random.nextFloat() * 100f,
        )
    }

    fun spawnTank(width: Float, pressure: Float): FallingTank {
        val tankWidth = 42f + difficulty.ordinal * 4f
        val armor = (2 + difficulty.ordinal + (pressure / 1.4f).toInt())
            .coerceIn(2, 6)
        return FallingTank(
            id = nextId++,
            x = tankWidth + Random.nextFloat() * max(1f, width - tankWidth * 2f),
            y = -58f,
            speed = 155f + difficulty.ordinal * 40f + pressure * 46f,
            width = tankWidth,
            height = 30f,
            hitPoints = armor,
            maxHitPoints = armor,
        )
    }

    LaunchedEffect(playing, difficulty, canvasSize) {
        if (!playing || canvasSize == IntSize.Zero) return@LaunchedEffect
        if (cannonX == 0f) cannonX = canvasSize.width / 2f

        var lastFrame = System.nanoTime()
        var spawnTimer = 0f
        var birdTimer = 0f
        var tankTimer = 0f
        while (playing) {
            val now = System.nanoTime()
            val dt = ((now - lastFrame) / 1_000_000_000f).coerceIn(0.008f, 0.04f)
            lastFrame = now

            val width = canvasSize.width.toFloat()
            val height = canvasSize.height.toFloat()
            val elapsed = difficulty.durationSeconds - (timeLeftMs / 1000f)
            val pressure = ((score / 34f) + (elapsed / 18f)).coerceIn(0f, 3.1f)
            timeLeftMs = (timeLeftMs - (dt * 1000f).toLong()).coerceAtLeast(0L)
            if (timeLeftMs <= 0L) {
                playing = false
                gameOver = true
                break
            }

            spawnTimer += dt
            birdTimer += dt
            tankTimer += dt
            val spawnEvery = (difficulty.spawnSeconds - pressure * 0.07f).coerceAtLeast(0.22f)
            if (spawnTimer >= spawnEvery) {
                spawnTimer = 0f
                balloons = balloons + spawnBalloon(width, height, pressure)
            }
            val birdEvery = (3.3f - difficulty.ordinal * 0.45f - pressure * 0.16f).coerceAtLeast(1.45f)
            if (elapsed > 7f && birdTimer >= birdEvery) {
                birdTimer = 0f
                birds = birds + spawnBird(width, height, pressure)
            }
            val tankEvery = (6.1f - difficulty.ordinal * 0.72f - pressure * 0.2f).coerceAtLeast(2.45f)
            if (elapsed > 10f && tankTimer >= tankEvery) {
                tankTimer = 0f
                tanks = tanks + spawnTank(width, pressure)
            }

            val movedBullets = bullets
                .map { it.copy(y = it.y - it.speed * dt) }
                .filter { it.y > -42f }
                .toMutableList()
            val movedBalloons = balloons
                .mapIndexed { index, balloon ->
                    val drift = kotlin.math.sin((now / 1_000_000_000.0 + index) * 2.15).toFloat() * balloon.wobble * dt
                    balloon.copy(
                        x = (balloon.x + drift).coerceIn(balloon.radius, width - balloon.radius),
                        y = balloon.y - balloon.speed * dt,
                    )
                }
                .filter { it.y + it.radius > -36f }
                .toMutableList()
            val movedBirds = birds
                .map { bird -> bird.copy(x = bird.x + bird.direction * bird.speed * dt, wing = bird.wing + dt * 9f) }
                .filter { it.x in -80f..(width + 80f) }
                .toMutableList()
            val movedTanks = tanks
                .map { tank -> tank.copy(y = tank.y + tank.speed * dt) }
                .filter { it.y < height + 90f }
                .toMutableList()

            val poppedBalloons = mutableSetOf<Long>()
            val poppedBirds = mutableSetOf<Long>()
            val clearedTanks = mutableSetOf<Long>()
            val tankDamage = mutableMapOf<Long, Int>()
            val spentBullets = mutableSetOf<Long>()
            movedBullets.forEach { bullet ->
                movedBalloons.forEach { balloon ->
                    if (balloon.id !in poppedBalloons && bullet.id !in spentBullets) {
                        if (hypot((bullet.x - balloon.x).toDouble(), (bullet.y - balloon.y).toDouble()) < balloon.radius) {
                            poppedBalloons += balloon.id
                            spentBullets += bullet.id
                            score += 10 + difficulty.ordinal * 4
                        }
                    }
                }
                movedBirds.forEach { bird ->
                    if (bird.id !in poppedBirds && bullet.id !in spentBullets) {
                        val hit = abs(bullet.x - bird.x) < 28f && abs(bullet.y - bird.y) < 18f
                        if (hit) {
                            poppedBirds += bird.id
                            spentBullets += bullet.id
                            score += 28 + difficulty.ordinal * 8
                        }
                    }
                }
                movedTanks.forEach { tank ->
                    if (tank.id !in clearedTanks && bullet.id !in spentBullets) {
                        val hit = bullet.x in (tank.x - tank.width / 2f)..(tank.x + tank.width / 2f) &&
                            bullet.y in tank.y..(tank.y + tank.height + 18f)
                        if (hit) {
                            spentBullets += bullet.id
                            tankDamage[tank.id] = (tankDamage[tank.id] ?: 0) + 1
                        }
                    }
                }
            }

            val damagedTanks = movedTanks.mapNotNull { tank ->
                val remaining = tank.hitPoints - (tankDamage[tank.id] ?: 0)
                if (remaining <= 0) {
                    clearedTanks += tank.id
                    score += 8 + tank.maxHitPoints * 2
                    null
                } else {
                    tank.copy(hitPoints = remaining)
                }
            }

            val baseY = height - 64f
            damagedTanks.forEach { tank ->
                val hitCannon = tank.y + tank.height >= baseY - 8f && abs(tank.x - cannonX) < tank.width / 2f + 44f
                if (hitCannon && tank.id !in clearedTanks) {
                    clearedTanks += tank.id
                    lives = (lives - 1).coerceAtLeast(0)
                    score = (score - 10).coerceAtLeast(0)
                    timeLeftMs = (timeLeftMs - 2500L).coerceAtLeast(0L)
                    cannonHitUntilMs = System.currentTimeMillis() + 650L
                    if (lives == 0) {
                        playing = false
                        gameOver = true
                    }
                }
            }

            bullets = movedBullets.filterNot { it.id in spentBullets }.takeLast(12)
            balloons = movedBalloons.filterNot { it.id in poppedBalloons }.takeLast(20)
            birds = movedBirds.filterNot { it.id in poppedBirds }.takeLast(6)
            tanks = damagedTanks.filterNot { it.id in clearedTanks }.takeLast(5)
            delay(16L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background0)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    canvasSize = size
                    if (cannonX == 0f && size.width > 0) cannonX = size.width / 2f
                }
                .pointerInput(playing) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            cannonX = offset.x.coerceIn(42f, size.width.toFloat() - 42f)
                            shoot(size.height.toFloat())
                        },
                        onDrag = { change, _ ->
                            cannonX = change.position.x.coerceIn(42f, size.width.toFloat() - 42f)
                            shoot(size.height.toFloat())
                        },
                    )
                }
                .pointerInput(playing, gameOver) {
                    detectTapGestures { offset ->
                        cannonX = offset.x.coerceIn(42f, size.width.toFloat() - 42f)
                        if (!playing && !gameOver) {
                            resetGame(start = true)
                        } else if (playing) {
                            shoot(size.height.toFloat(), force = true)
                        }
                    }
                }
        ) {
            val cannonWasHit = System.currentTimeMillis() < cannonHitUntilMs
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFF69B7FF), Color(0xFFDDF8FF), Color(0xFFFFCFE2)),
                    startY = 0f,
                    endY = size.height,
                )
            )

            repeat(9) { index ->
                val cloudX = ((index * 157) % (size.width.toInt().coerceAtLeast(1))).toFloat()
                val cloudY = 64f + index * 42f
                drawCircle(Color.White.copy(alpha = 0.22f), 34f, Offset(cloudX, cloudY))
                drawCircle(Color.White.copy(alpha = 0.14f), 48f, Offset(cloudX + 38f, cloudY + 8f))
            }

            birds.forEach { bird ->
                val body = Offset(bird.x, bird.y)
                val wingLift = kotlin.math.sin(bird.wing).toFloat() * 8f
                drawCircle(Color(0xFF232B37), 8f, body)
                drawLine(Color(0xFF232B37), body, Offset(bird.x - 22f * bird.direction, bird.y - 10f - wingLift), 4f, StrokeCap.Round)
                drawLine(Color(0xFF232B37), body, Offset(bird.x + 22f * bird.direction, bird.y - 10f + wingLift), 4f, StrokeCap.Round)
                drawCircle(Color(0xFFFFD166), 3f, Offset(bird.x + 8f * bird.direction, bird.y - 1f))
            }

            balloons.forEach { balloon ->
                val center = Offset(balloon.x, balloon.y)
                drawCircle(balloon.color.copy(alpha = 0.24f), balloon.radius * 1.24f, center)
                drawCircle(balloon.color, balloon.radius, center)
                drawCircle(Color.White.copy(alpha = 0.42f), balloon.radius * 0.24f, Offset(balloon.x - balloon.radius * 0.28f, balloon.y - balloon.radius * 0.34f))
                val knot = Path().apply {
                    moveTo(balloon.x - 7f, balloon.y + balloon.radius - 2f)
                    lineTo(balloon.x + 7f, balloon.y + balloon.radius - 2f)
                    lineTo(balloon.x, balloon.y + balloon.radius + 12f)
                    close()
                }
                drawPath(knot, balloon.color.copy(alpha = 0.9f))
                drawLine(
                    color = Color(0xFF5F4B32).copy(alpha = 0.8f),
                    start = Offset(balloon.x, balloon.y + balloon.radius + 12f),
                    end = Offset(balloon.x + kotlin.math.sin(balloon.y * 0.02f) * 14f, balloon.y + balloon.radius + 54f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
            }

            tanks.forEach { tank ->
                val topLeft = Offset(tank.x - tank.width / 2f, tank.y)
                drawRoundRect(Color(0xFF3F4754), topLeft, Size(tank.width, tank.height), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF111827), topLeft + Offset(6f, 8f), Size(tank.width - 12f, 8f), CornerRadius(4f, 4f))
                drawLine(Color(0xFF111827), Offset(tank.x, tank.y + tank.height), Offset(tank.x, tank.y + tank.height + 16f), 4f, StrokeCap.Round)
                val armorFraction = tank.hitPoints.toFloat() / tank.maxHitPoints.toFloat()
                drawRoundRect(
                    color = Color(0x66000000),
                    topLeft = Offset(tank.x - tank.width / 2f, tank.y - 8f),
                    size = Size(tank.width, 4f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
                drawRoundRect(
                    color = if (armorFraction > 0.5f) Color(0xFF66E08A) else Color(0xFFFFB84D),
                    topLeft = Offset(tank.x - tank.width / 2f, tank.y - 8f),
                    size = Size(tank.width * armorFraction, 4f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }

            bullets.forEach { bullet ->
                drawCircle(Color(0xFF10131A), 7f, Offset(bullet.x, bullet.y))
                drawCircle(Color.White.copy(alpha = 0.38f), 3f, Offset(bullet.x - 2f, bullet.y - 2f))
            }

            val baseY = size.height - 64f
            if (cannonWasHit) {
                drawCircle(
                    color = Color(0xFFFF3B30).copy(alpha = 0.26f),
                    radius = 82f,
                    center = Offset(cannonX, baseY + 16f),
                )
            }
            drawRoundRect(
                color = if (cannonWasHit) Color(0xFFFF3B30) else Color(0xFF202735),
                topLeft = Offset(cannonX - 50f, baseY + 2f),
                size = Size(100f, 38f),
                cornerRadius = CornerRadius(18f, 18f),
            )
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(cannonX - 13f, baseY - 58f),
                size = Size(26f, 70f),
                cornerRadius = CornerRadius(10f, 10f),
            )
            drawRoundRect(
                color = colors.accent.copy(alpha = 0.92f),
                topLeft = Offset(cannonX - 34f, baseY + 10f),
                size = Size(68f, 22f),
                cornerRadius = CornerRadius(12f, 12f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = 31f,
                center = Offset(cannonX, baseY + 20f),
                style = Stroke(width = 5f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC07111F), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Balloon Pop", style = typography.l.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    Text("Score $score   Lives $lives", style = typography.s, color = Color.White.copy(alpha = 0.9f))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${(timeLeftMs / 1000L).coerceAtLeast(0L)}s",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                    Text("Birds bonus, tanks hurt", style = typography.xxs, color = Color.White.copy(alpha = 0.78f))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BalloonDifficulty.entries.forEach { option ->
                    Button(
                        onClick = {
                            difficulty = option
                            resetGame(start = false)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (difficulty == option) colors.accent else Color(0xCC07111F),
                            contentColor = if (difficulty == option) colors.onAccent else Color.White,
                        ),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(option.label)
                    }
                }
                Button(
                    onClick = { showManual = !showManual },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC07111F), contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Manual")
                }
            }
        }

        if (showManual) {
            Dialog(onDismissRequest = { showManual = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF07111F), RoundedCornerShape(8.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        "Balloon Pop manual",
                        style = typography.l.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text("@cyberghost2026", style = typography.xs, color = colors.accent)
                    ManualSection(
                        title = "Aim and fire",
                        body = "Move your finger to steer the cannon. Tap once for a precise shot, or drag to keep firing.",
                    )
                    ManualSection(
                        title = "Build your score",
                        body = "Pop balloons for steady points. Birds fly faster and award a larger bonus.",
                    )
                    ManualSection(
                        title = "Protect the cannon",
                        body = "Tanks are armored and need several hits. Destroy them early or move out of their path; a collision removes one life and time from the clock.",
                    )
                    ManualSection(
                        title = "Difficulty",
                        body = "Higher difficulty shortens the round and increases target speed and spawn pressure.",
                    )
                    Button(
                        onClick = { showManual = false },
                        modifier = Modifier.align(Alignment.End),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent,
                        ),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Got it")
                    }
                }
            }
        }

        if (!playing) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .background(Color(0xD907111F), RoundedCornerShape(8.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (gameOver) "Time up" else "Tap to start",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                )
                if (gameOver) {
                    Text("Final score $score", style = typography.m, color = Color.White.copy(alpha = 0.9f))
                }
                Button(
                    onClick = { resetGame(start = true) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(if (gameOver) "Play again" else "Start")
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Drag to aim. Tap to shoot. Hit birds for bonus points.",
                    style = typography.s,
                    color = Color.White.copy(alpha = 0.82f),
                )
            }
        }
    }
}

@Composable
private fun ManualSection(title: String, body: String) {
    val typography = LocalAppearance.current.typography
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = typography.s.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
        )
        Text(
            text = body,
            style = typography.xs,
            color = Color.White.copy(alpha = 0.78f),
        )
    }
}
