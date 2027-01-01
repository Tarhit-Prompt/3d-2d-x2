package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AxisBlue
import com.example.ui.theme.BgHeader
import com.example.ui.theme.BgMain
import com.example.ui.theme.BtnBorder
import com.example.ui.theme.BtnFillEnd
import com.example.ui.theme.BtnFillStart
import com.example.ui.theme.DividerColor
import com.example.ui.theme.IconActive
import com.example.ui.theme.IconDefault
import com.example.ui.theme.ShadowDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextTitle
import kotlinx.coroutines.launch

private const val FB_PATH =
    "M24 12.073c0-6.627-5.373-12-12-12s-12 5.373-12 12c0 5.99 4.388 10.954 10.125 11.854v-8.385H7.078v-3.47h3.047V9.43c0-3.007 1.792-4.669 4.533-4.669 1.312 0 2.686.235 2.686.235v2.953H15.83c-1.491 0-1.956.925-1.956 1.874v2.25h3.328l-.532 3.47h-2.796v8.385C19.612 23.027 24 18.062 24 12.073z"

private const val IG_PATH =
    "M12 2.163c3.204 0 3.584.012 4.85.07 3.252.148 4.771 1.691 4.919 4.919.058 1.265.069 1.645.069 4.849 0 3.205-.012 3.584-.069 4.849-.149 3.225-1.664 4.771-4.919 4.919-1.266.058-1.644.07-4.85.07-3.204 0-3.584-.012-4.849-.07-3.26-.149-4.771-1.699-4.919-4.92-.058-1.265-.07-1.644-.07-4.849 0-3.204.013-3.583.07-4.849.149-3.227 1.664-4.771 4.919-4.919 1.266-.057 1.645-.069 4.849-.069zm0-2.163c-3.259 0-3.667.014-4.947.072-4.358.2-6.78 2.618-6.98 6.98-.059 1.281-.073 1.689-.073 4.948 0 3.259.014 3.668.072 4.948.2 4.358 2.618 6.78 6.98 6.98 1.281.058 1.689.072 4.948.072 3.259 0 3.668-.014 4.948-.072 4.354-.2 6.782-2.618 6.979-6.98.059-1.28.073-1.689.073-4.948 0-3.259-.014-3.667-.072-4.947-.196-4.354-2.617-6.78-6.979-6.98-1.281-.059-1.69-.073-4.949-.073zm0 5.838c-3.403 0-6.162 2.759-6.162 6.162s2.759 6.163 6.162 6.163 6.162-2.759 6.162-6.163c0-3.403-2.759-6.162-6.162-6.162zm0 10.162c-2.209 0-4-1.79-4-4 0-2.209 1.791-4 4-4s4 1.791 4 4c0 2.21-1.791 4-4 4zm6.406-11.845c-.796 0-1.441.645-1.441 1.44s.645 1.44 1.441 1.44c.795 0 1.439-.645 1.439-1.44s-.644-1.44-1.439-1.44z"

private const val YT_PATH =
    "M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.015 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z"

private const val TG_PATH =
    "M11.944 0A12 12 0 0 0 0 12a12 12 0 0 0 12 12 12 12 0 0 0 12-12A12 12 0 0 0 12 0a12 12 0 0 0-.056 0zm5.262 7.172c.189.04.288.197.234.398l-2.023 9.531c-.057.26-.264.384-.525.268l-3.23-1.423-1.558 1.501c-.173.167-.323.235-.55.235l.23-3.27 5.952-5.378c.26-.233-.057-.362-.404-.132l-7.362 4.636-3.172-.991c-.26-.08-.268-.264 0-.374l12.414-4.783c.175-.067.356-.035.498.022z"

@Composable
fun CreditsDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val popScale = remember { Animatable(0.95f) }
    val popAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { popScale.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
        launch { popAlpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = popScale.value
                        scaleY = popScale.value
                        alpha = popAlpha.value
                    }
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = ShadowDark,
                        spotColor = ShadowDark
                    )
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.verticalGradient(listOf(BgHeader, BgMain))
                    )
                    .border(1.dp, BtnBorder, RoundedCornerShape(26.dp))
                    .testTag("credits_dialog_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Studio Emblem Card (matching reference .logo 70x70 rounded-20)
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.verticalGradient(listOf(BtnFillStart, BtnFillEnd)))
                            .border(1.dp, BtnBorder, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        StudioCubeLogo(size = 38.dp)
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Main Title (matching reference h1)
                    Text(
                        text = "3D & 2D Studio",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 25.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp
                        ),
                        color = TextTitle,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Accent Bar (matching reference .bar)
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(AxisBlue.copy(alpha = 0.85f), IconActive)
                                )
                            )
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Credit Info Rows (matching reference .rows)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CreditInfoRow(
                            icon = Icons.Outlined.Smartphone,
                            text = buildAnnotatedString {
                                append("The APK is ")
                                withStyle(SpanStyle(color = TextTitle, fontWeight = FontWeight.Bold)) {
                                    append("3D & 2D Studio")
                                }
                                append(" mobile edition.")
                            }
                        )
                        CreditInfoRow(
                            icon = Icons.Outlined.Person,
                            text = buildAnnotatedString {
                                append("The APK crafted by ")
                                withStyle(SpanStyle(color = TextTitle, fontWeight = FontWeight.Bold)) {
                                    append("Tzerone - Tarhit")
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // About Section (matching reference .about)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = "About 3D & 2D Studio",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = IconActive
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "3D & 2D Studio is a real-time mobile design and spatial compositing app for staging 3D models, 2D artwork layers, natural sky environments, cinematic camera motion, and optical bokeh effects right from your phone.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            ),
                            color = IconDefault
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Separator Bar (matching reference .bar.sep)
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(BtnBorder, IconDefault.copy(alpha = 0.7f))
                                )
                            )
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Social Icons Row (exact vector SVG paths from reference HTML)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SocialVectorButton(
                            label = "Facebook",
                            pathData = FB_PATH,
                            brandBrush = SolidColor(Color(0xFF1877F2)),
                            onClick = { runCatching { uriHandler.openUri("https://www.facebook.com/share/1JNygDgz3Z/") } }
                        )
                        SocialVectorButton(
                            label = "Instagram",
                            pathData = IG_PATH,
                            brandBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFF58529),
                                    Color(0xFFDD2A7B),
                                    Color(0xFF8134AF),
                                    Color(0xFF515BD4)
                                ),
                                start = Offset(0f, 24f),
                                end = Offset(24f, 0f)
                            ),
                            onClick = { runCatching { uriHandler.openUri("https://www.instagram.com/tzerone01") } }
                        )
                        SocialVectorButton(
                            label = "YouTube",
                            pathData = YT_PATH,
                            brandBrush = SolidColor(Color(0xFFFF0000)),
                            onClick = { runCatching { uriHandler.openUri("https://youtube.com/@tzerone01") } }
                        )
                        SocialVectorButton(
                            label = "Telegram",
                            pathData = TG_PATH,
                            brandBrush = SolidColor(Color(0xFF26A5E4)),
                            onClick = { runCatching { uriHandler.openUri("https://t.me/tzeron01") } }
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Footer Copyright (matching reference .copy)
                    Text(
                        text = "© 3D & 2D Studio - Tzerone",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.3.sp
                        ),
                        color = TextMuted
                    )
                }

                // Compact Close Button with tight circular outline around the X icon
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .testTag("close_credits_dialog"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(BtnFillStart)
                            .border(1.dp, BtnBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Credits",
                            tint = IconDefault,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditInfoRow(
    icon: ImageVector,
    text: androidx.compose.ui.text.AnnotatedString
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BtnFillEnd)
            .border(1.dp, DividerColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(BtnFillStart)
                .border(1.dp, BtnBorder, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = IconActive,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 19.sp
            ),
            color = IconDefault
        )
    }
}

@Composable
private fun SocialVectorButton(
    label: String,
    pathData: String,
    brandBrush: Brush,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val parsedPath = remember(pathData) { PathParser().parsePathString(pathData).toPath() }

    Box(
        modifier = Modifier
            .size(44.dp)
            .minimumInteractiveComponentSize()
            .shadow(6.dp, CircleShape, ambientColor = ShadowDark, spotColor = ShadowDark)
            .clip(CircleShape)
            .background(BtnFillStart)
            .border(1.dp, if (pressed) IconDefault else BtnBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = label }
            .testTag("social_${label.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val scaleFactor = minOf(size.width, size.height) / 24f * (if (pressed) 1.1f else 1f)
            withTransform({
                scale(scaleFactor, scaleFactor, pivot = Offset.Zero)
            }) {
                drawPath(
                    path = parsedPath,
                    brush = brandBrush
                )
            }
        }
    }
}
