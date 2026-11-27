package com.boveda.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animación de bienvenida.
 *
 * Línea de tiempo (aprox.):
 *   0.0 s  aparece el candado con un "rebote" y un brillo de fondo
 *   0.6 s  el candado se ABRE
 *   0.8 s  aparece "Bienvenido,"
 *   1.1 s  el nombre se escribe letra por letra (efecto máquina de escribir)
 *   ...    crece una línea debajo del nombre y aparece "Tu bóveda personal"
 *   +0.9s  todo se desvanece y entra la app
 *
 * Cada valor animado es un Animatable. Dentro de LaunchedEffect usamos
 * corrutinas: "launch" corre animaciones EN PARALELO y "delay" espera.
 * Tocar la pantalla la salta.
 */
@Composable
fun WelcomeScreen(name: String, greeting: String, onFinished: () -> Unit) {
    val displayName = name.trim()
    val finish by rememberUpdatedState(onFinished)

    val lockScale = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val ringSweep = remember { Animatable(0f) }
    val greetingAlpha = remember { Animatable(0f) }
    val greetingOffset = remember { Animatable(24f) }
    val underline = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val screenAlpha = remember { Animatable(1f) }
    val wiggle = remember { Animatable(0f) }
    var unlocked by remember { mutableStateOf(false) }
    var typed by remember { mutableIntStateOf(0) }
    var typing by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    fun end() { if (!done) { done = true; finish() } }

    LaunchedEffect(Unit) {
        // 1) Candado + brillo + anillo, en paralelo
        launch { lockScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        launch { glow.animateTo(1f, tween(900)) }
        launch { ringSweep.animateTo(360f, tween(1100, easing = LinearEasing)) }

        // 2) Se abre el candado con un pequeño movimiento
        delay(600)
        unlocked = true
        launch {
            wiggle.animateTo(-12f, tween(90))
            wiggle.animateTo(8f, tween(110))
            wiggle.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }

        // 3) "Bienvenido,"
        delay(200)
        launch { greetingAlpha.animateTo(1f, tween(450)) }
        launch { greetingOffset.animateTo(0f, tween(450)) }

        // 4) El nombre, letra por letra
        delay(300)
        typing = true
        for (i in 1..displayName.length) {
            typed = i
            delay(if (displayName[i - 1] == ' ') 110 else 55)
        }
        typing = false

        // 5) Línea y subtítulo
        launch { underline.animateTo(1f, tween(450)) }
        subtitleAlpha.animateTo(1f, tween(450))

        // 6) Pausa y salida
        delay(900)
        screenAlpha.animateTo(0f, tween(350))
        end()
    }

    WelcomeContent(
        name = displayName,
        greeting = greeting,
        frame = WelcomeFrame(
            lockScale = lockScale.value, glow = glow.value, ringSweep = ringSweep.value,
            unlocked = unlocked, wiggle = wiggle.value,
            greetingAlpha = greetingAlpha.value, greetingOffset = greetingOffset.value,
            typed = typed, typing = typing,
            underline = underline.value, subtitleAlpha = subtitleAlpha.value, screenAlpha = screenAlpha.value,
        ),
        onTap = ::end,
    )
}

/**
 * Un "cuadro" de la animación: todos los valores que cambian con el tiempo.
 * Separar el ESTADO (cuándo cambia cada valor) del DIBUJO (cómo se ve con
 * esos valores) hace que WelcomeContent sea fácil de previsualizar y probar.
 */
data class WelcomeFrame(
    val lockScale: Float = 1f,
    val glow: Float = 1f,
    val ringSweep: Float = 360f,
    val unlocked: Boolean = true,
    val wiggle: Float = 0f,
    val greetingAlpha: Float = 1f,
    val greetingOffset: Float = 0f,
    val typed: Int = Int.MAX_VALUE,
    val typing: Boolean = false,
    val underline: Float = 1f,
    val subtitleAlpha: Float = 1f,
    val screenAlpha: Float = 1f,
)

/** Dibuja la bienvenida para un cuadro dado. No tiene estado propio. */
@Composable
fun WelcomeContent(name: String, greeting: String, frame: WelcomeFrame, onTap: () -> Unit = {}) {
    val accent = MaterialTheme.colorScheme.primary
    val displayName = name.trim()
    val f = frame
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .alpha(f.screenAlpha)
            // Tocar en cualquier parte salta la animación (sin el efecto visual de toque).
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap() },
        contentAlignment = Alignment.Center,
    ) {
        // Brillo de fondo con el color de acento
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.28f * f.glow), Color.Transparent),
                        radius = 900f,
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            // ---- Candado con anillo
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp).scale(f.lockScale)) {
                Canvas(Modifier.size(150.dp)) {
                    drawCircle(accent.copy(alpha = 0.12f), radius = size.minDimension / 2)
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Color.Transparent, accent, accent)),
                        startAngle = -90f,
                        sweepAngle = f.ringSweep,
                        useCenter = false,
                        topLeft = Offset(6f, 6f),
                        size = androidx.compose.ui.geometry.Size(size.width - 12f, size.height - 12f),
                        style = Stroke(width = 6f, cap = StrokeCap.Round),
                    )
                }
                AnimatedContent(
                    targetState = f.unlocked,
                    transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = 0.8f)) togetherWith fadeOut(tween(150)) },
                    label = "candado",
                ) { open ->
                    Icon(
                        if (open) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(68.dp).rotate(f.wiggle),
                    )
                }
            }

            Gap(36)

            // ---- "Bienvenido,"
            Text(
                if (displayName.isEmpty()) "$greeting 👋" else "$greeting,",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer {
                    alpha = f.greetingAlpha
                    translationY = f.greetingOffset
                },
            )
            Gap(6)

            // ---- Nombre (máquina de escribir) con cursor parpadeante mientras escribe
            if (displayName.isNotEmpty()) {
                Text(
                    displayName.take(f.typed) + if (f.typing) "▌" else "",
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Gap(10)

            // ---- Línea de acento que crece desde el centro
            Box(
                Modifier
                    .width(160.dp * f.underline)
                    .height(4.dp)
                    .background(accent, RoundedCornerShape(2.dp))
            )
            Gap(14)

            Text(
                "Tu bóveda personal 🔐",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alpha(f.subtitleAlpha),
            )
        }

        Text(
            "Toca para continuar",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp),
        )
    }
}
