package com.boveda.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boveda.app.data.Item
import com.boveda.app.data.ItemType
import com.boveda.app.data.ServiceCatalog
import com.boveda.app.data.ServiceKind
import java.io.ByteArrayOutputStream
import kotlin.math.min

/** Lo necesario para dibujar el ícono de una cuenta. */
data class IconSpec(
    val image: ByteArray? = null,
    val serviceId: String = "",
    val emoji: String = "",
    val color: Int = 0,
    val fallbackText: String = "",
    val kind: ServiceKind? = null,
    val type: ItemType = ItemType.PASSWORD,
)

fun Item.iconSpec() = IconSpec(
    image = iconImage, serviceId = serviceId, emoji = iconEmoji, color = iconColor,
    fallbackText = title, kind = ServiceKind.entries.firstOrNull { it.name == serviceKind }, type = type,
)

/**
 * Ícono de un servicio, en este orden de prioridad:
 *  1. Tu imagen (de la galería).
 *  2. Un emoji que elegiste.
 *  3. La réplica del catálogo (color de la marca + símbolo).
 *  4. Un monograma: la inicial del nombre sobre un color.
 */
@Composable
fun ServiceIcon(spec: IconSpec, size: Dp = 48.dp) {
    val shape = RoundedCornerShape(size * 0.28f)
    val image = remember(spec.image) {
        spec.image?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
    }
    if (image != null) {
        Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(shape))
        return
    }
    val service = ServiceCatalog.byId(spec.serviceId)
    val custom = spec.color.takeIf { it != 0 }?.let { Color(it) }

    when {
        spec.emoji.isNotEmpty() -> {
            val c = custom ?: service?.let { Color(it.color) } ?: monogramColor(spec.fallbackText)
            Box(Modifier.size(size).background(c.copy(alpha = 0.2f), shape), contentAlignment = Alignment.Center) {
                Text(spec.emoji, fontSize = (size.value * 0.48f).sp)
            }
        }
        service != null -> {
            // Borde fino: así un logo oscuro (GitHub, X) se distingue sobre tarjetas oscuras.
            Box(
                Modifier.size(size).background(custom ?: Color(service.color), shape)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    service.glyph.ifEmpty { service.name.take(1) },
                    color = Color(service.glyphColor),
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * if (service.glyph.length >= 3) 0.28f else if (service.glyph.length == 2) 0.36f else 0.46f).sp,
                )
            }
        }
        spec.type != ItemType.PASSWORD && spec.fallbackText.isBlank() -> {
            Box(Modifier.size(size).background(monogramColor("x").copy(alpha = 0.2f), shape), contentAlignment = Alignment.Center) {
                Text(spec.type.emoji, fontSize = (size.value * 0.45f).sp)
            }
        }
        else -> {
            val c = custom ?: monogramColor(spec.fallbackText)
            Box(Modifier.size(size).background(c, shape), contentAlignment = Alignment.Center) {
                Text(
                    spec.fallbackText.trim().take(1).uppercase().ifEmpty { spec.kind?.emoji ?: spec.type.emoji },
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.44f).sp,
                )
            }
        }
    }
}

private val MONOGRAM = listOf(0xFF4C8DFF, 0xFF9B7BFF, 0xFFFF6B9D, 0xFFFF5A5F, 0xFFFF9F43, 0xFF46C46E, 0xFF2EC4B6, 0xFF8FA8C8, 0xFFB08968)

/** El mismo nombre siempre da el mismo color. */
fun monogramColor(name: String): Color = Color(MONOGRAM[Math.floorMod(name.trim().lowercase().hashCode(), MONOGRAM.size)])

/**
 * Lee una imagen de la galería, la recorta al centro en cuadrado y la reduce
 * a 160 x 160 px. Así ocupa pocos KB dentro de la base de datos cifrada.
 */
fun loadIconFromUri(context: Context, uri: Uri, sizePx: Int = 160): ByteArray? = runCatching {
    val bmp: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, _, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }
    }
    val side = min(bmp.width, bmp.height)
    val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
    val scaled = Bitmap.createScaledBitmap(square, sizePx, sizePx, true)
    ByteArrayOutputStream().use { out ->
        scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
    }
}.getOrNull()
