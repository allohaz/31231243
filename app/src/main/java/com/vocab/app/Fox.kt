package com.vocab.app

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private const val FOX_N = 93
/** Лис: крутится пальцем и по нажатию, дышит, подпрыгивает при bounceKey. */
@Composable
fun FoxMascot(modifier: Modifier = Modifier, height: Dp = 200.dp, interactive: Boolean = true, bounceKey: Int = 0) {
    val scope = rememberCoroutineScope()
    val angle = remember { Animatable(0f) }
    val jump = remember { Animatable(0f) }
    val inf = rememberInfiniteTransition(label = "fox")
    val breath by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "b"
    )
    LaunchedEffect(bounceKey) {
        if (bounceKey > 0) {
            jump.snapTo(0f)
            jump.animateTo(1f, tween(170))
            jump.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ids = remember { IntArray(FOX_N) { ctx.resources.getIdentifier("fox_r" + it.toString().padStart(2, '0'), "drawable", ctx.packageName) } }
    val ang = ((angle.value % 360f) + 360f) % 360f
    val pos = ang / 360f * FOX_N
    val i0 = pos.toInt() % FOX_N
    val i1 = (i0 + 1) % FOX_N
    val frac = pos - pos.toInt()
    var idleHop by remember { mutableStateOf(0) }
    LaunchedEffect(interactive) {
        if (!interactive) return@LaunchedEffect
        kotlinx.coroutines.delay(4000)
        while (true) {
            if (!angle.isRunning && kotlin.math.abs(angle.value) < 1f) { jump.animateTo(0.4f, tween(180)); jump.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
            kotlinx.coroutines.delay(9000L + (idleHop++ % 3) * 1500L)
        }
    }
    val w = height * 0.73f
    Box(
        modifier.size(w, height)
            .then(
                if (interactive) Modifier
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dx ->
                            scope.launch { angle.snapTo(angle.value - dx * 0.5f) }
                        }
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        scope.launch {
                            // возвращаем лиса лицом к зрителю, докручивая вперёд до целого оборота
                            val cur = angle.value
                            val target = (Math.floor((cur - 0.01f) / 360.0) + 1).toFloat() * 360f
                            val dist = (target - cur).coerceAtLeast(40f)
                            angle.animateTo(cur + dist, tween((500 + dist / 360f * 900).toInt(), easing = androidx.compose.animation.core.FastOutSlowInEasing))
                            angle.snapTo(0f)
                        }
                    }
                else Modifier
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        val lay: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val b = sin(breath * Math.PI).toFloat()
            scaleY = 1f + 0.025f * b + 0.12f * jump.value
            scaleX = 1f - 0.012f * b - 0.05f * jump.value
            translationY = -size.height * 0.18f * jump.value
        }
        Image(
            painterResource(ids[i0]), null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer { lay() }
        )
        if (frac > 0.05f) Image(
            painterResource(ids[i1]), null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer { lay(); alpha = frac }
        )
    }
}

object FoxTalk {
    /** Поза (0 обычный, 1 тревога, 2 сон, 3 радость) и фраза под ситуацию. */
    fun pick(): Pair<Int, String> {
        val n = Store.name.trim().ifBlank { "друг" }
        val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val done = Store.today() > 0
        val st = Store.streak()
        val left = 24 - h
        val r = java.util.Random()
        fun <T> List<T>.one() = this[r.nextInt(size)]
        val w = try { Data.wordOfDay() } catch (e: Exception) { null }
        return when {
            h >= 23 || h < 6 -> 2 to listOf("Zzz... Слова подождут до утра", "Пора спать, $n. Завтра повторим!").one()
            !done && st > 0 && left <= 6 -> 1 to listOf(
                "$n, до конца дня ~$left ч. Спасём серию?",
                "Огонёк гаснет! Один урок, и всё цело",
                "Серия $st — не дай ей сгореть!"
            ).one()
            done -> 3 to listOf(
                "Отличная работа, $n!", "Серия $st — так держать!", "На сегодня ты молодец!",
                "Хочешь ещё? Блиц всегда ждёт"
            ).one()
            w != null && r.nextInt(3) == 0 -> 0 to "Слово дня: «${w.s}». Знаешь, что это?"
            else -> 0 to listOf(
                "Привет, $n! Давай урок?", "Пять минут, и серия растёт", "Повторим слова, пока помнишь?",
                "Я тут. Начнём, когда готов", "Маленький шаг каждый день — и слов станет больше"
            ).one()
        }
    }
}

/** Лис вылезает из-за нижней панели, стоит рядом со сменяющимися репликами. */
@Composable
fun FoxPeekOverlay(key: Any, modifier: Modifier = Modifier, bottomPad: androidx.compose.ui.unit.Dp = 0.dp) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ids = remember { listOf("fox_s_calm", "fox_s_worry", "fox_s_sleep", "fox_s_cheer").map { ctx.resources.getIdentifier(it, "drawable", ctx.packageName) } }
    val slide = remember { Animatable(0f) }
    var pose by remember { mutableStateOf(0) }
    var side by remember { mutableStateOf(2) }
    var phrase by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(key) {
        slide.snapTo(0f)
        kotlinx.coroutines.delay(8000L)
        while (true) {
            val t = FoxTalk.pick()
            pose = t.first; phrase = t.second; side = java.util.Random().nextInt(3)
            slide.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 180f))
            kotlinx.coroutines.delay(6000L)
            slide.animateTo(0f, tween(420))
            kotlinx.coroutines.delay(30000L + java.util.Random().nextInt(25000))
        }
    }
    val id = ids[pose]
    if (id == 0 || slide.value <= 0.001f) return
    val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cs = MaterialTheme.colorScheme
    val align = when (side) { 0 -> Alignment.BottomStart; 1 -> Alignment.BottomCenter; else -> Alignment.BottomEnd }
    val ha = when (side) { 0 -> Alignment.Start; 1 -> Alignment.CenterHorizontally; else -> Alignment.End }
    Box(modifier.fillMaxSize().padding(bottom = bottomPad + inset).padding(horizontal = 14.dp), contentAlignment = align) {
        Box(Modifier.clipToBounds()) {
            val inf = rememberInfiniteTransition(label = "fox")
            val tilt by inf.animateFloat(-2.5f, 2.5f, infiniteRepeatable(tween(1300, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse), label = "t")
            Column(
                Modifier
                    .graphicsLayer { translationY = (1f - slide.value) * size.height }
                    .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                        scope.launch { slide.animateTo(0f, tween(300)) }
                    },
                horizontalAlignment = ha
            ) {
                Box(
                    Modifier.widthIn(max = 230.dp).clip(RoundedCornerShape(18.dp)).background(cs.surface)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(phrase, color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
                }
                Image(
                    painterResource(id), null,
                    modifier = Modifier.padding(top = 4.dp).height(if (pose == 2) 84.dp else 132.dp)
                        .graphicsLayer { rotationZ = tilt; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) },
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}
