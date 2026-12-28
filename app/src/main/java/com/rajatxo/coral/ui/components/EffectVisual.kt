package com.rajatxo.coral.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate as drawRotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rajatxo.coral.R
import com.rajatxo.coral.playback.Effect8DPreset
import com.rajatxo.coral.playback.PlaybackConnection
import com.rajatxo.coral.ui.screens.blendStops
import com.rajatxo.coral.ui.theme.CalSansFamily
import com.rajatxo.coral.ui.theme.LumenPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private val Cream = Color(0xFFF5F0E6)
private const val TWO_PI_F = 6.2831855f

/**
 * Effect tab — Glass Bubble sphere (translucent glass petals around a glowing
 * core) with concentric rings, outward arrows and the 1-25 orbit/ambience
 * numbers. BoxWithConstraints at root, fractional sizing.
 */
@Composable
fun EffectVisual(
    modifier: Modifier = Modifier,
    headRes: Int = R.drawable.effect_head,
) {
    val density = LocalDensity.current
    val effectInsets = WindowInsets(
        top = with(density) {
            WindowInsets.statusBars.getTop(density).toDp()
        } + 56.dp,
        bottom = with(density) {
            maxOf(
                WindowInsets.navigationBars.getBottom(density),
                48.dp.toPx().toInt(),
            ).toDp()
        } + 80.dp,
    )
    // 8D state — slider values are 1..25 Int (matches numbers around the sphere)
    val eightDOn by PlaybackConnection.is8DEnabled.collectAsState()
    val orbitSlider by PlaybackConnection.orbitSlider.collectAsState()
    val ambienceSlider by PlaybackConnection.ambienceSlider.collectAsState()

    // Local UI state
    var expandedView by remember { mutableStateOf(false) }
    var expandedSide by remember { mutableStateOf(0) }  // 0=none, 1=orbit(top), 2=ambience(bottom)
    var topMenuOpen by remember { mutableStateOf(false) }
    // Any touch on the sphere toggles 8D immediately. Holding only lets you
    // watch the colour cross-fade — there is no separate hold behaviour.
    var tapTick by remember { mutableStateOf(0) }
    val tapPulse = remember { androidx.compose.animation.core.Animatable(0f) }

    androidx.compose.runtime.LaunchedEffect(tapTick) {
        if (tapTick > 0) {
            tapPulse.snapTo(1f)
            tapPulse.animateTo(
                0f,
                androidx.compose.animation.core.tween(
                    520,
                    easing = androidx.compose.animation.core.LinearOutSlowInEasing,
                ),
            )
        }
    }
    val glowLevel = (tapPulse.value * 0.55f).coerceIn(0f, 1f)
    // Glass colour mix: 0 = colourless crystal (8D off), 1 = cyan glass with a
    // lime core (8D on). Same 900 ms fade as the old sphere tint.
    val sphereMix = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (eightDOn) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(
            900,
            easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ),
        label = "sphereMix",
    ).value

    // Sphere rotation + Ball rotation toggles (persisted)
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("coral_8d", android.content.Context.MODE_PRIVATE) }
    var sphereRotationOn by remember {
        mutableStateOf(prefs.getBoolean("sphere_rotation", true))
    }
    var ballRotationOn by remember {
        mutableStateOf(prefs.getBoolean("ball_rotation", true))
    }
    val expandProgress = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (expandedView) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 800,
            easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ),
        label = "expandProgress",
    ).value

    Box(modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(effectInsets),
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // ── Sphere composition, anchored to top ──
        // Width = full screen so rings extend edge-to-edge.
        // Height = enough to fit the rings (which are width-driven, diameter ≈ width)
        // plus a small headroom for the UP label above the rings.
        //   headroom = 6.67% of width (24dp ÷ 360dp on reference phone)
        val compositionHeightFrac = 1.0f + 0.0667f
        val compositionHeightDp = with(density) { (widthPx * compositionHeightFrac).toDp() }
        // ── Head image at bottom — sized so DOWN-to-headphones gap ≥ 8% of screen height ──
        // (User originally asked for 130dp = 16.25% of height, but that squeezed
        // the head too small. Relaxed to 8% so the head can grow back closer to
        // its original size while keeping a visible gap to the composition.)
        val headSizeDp = with(density) {
            val edgeGapFrac = 0.08f
            val edgeGapPx = widthPx * edgeGapFrac
            val labelTextSize = widthPx * 0.024f
            val labelHalfWidth = labelTextSize * 4f * 0.55f / 2f
            val downLabelYPx = widthPx * compositionHeightFrac - edgeGapPx - labelHalfWidth
            val gapTargetPx = heightPx * 0.04f
            val maxHeadForGap = heightPx - downLabelYPx - gapTargetPx
            val sideGapPx = widthPx * 0.075f
            minOf(
                widthPx - sideGapPx * 2,
                heightPx * 0.50f,
                maxOf(maxHeadForGap, widthPx * 0.30f),
            ).toDp()
        }
        // Bottom inset shared by the card and the head layer.
        val cardBottomPadDp = with(density) { (heightPx * 0.01f).toDp() }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // ── Rounded card behind the head ──
            val cardSideGapDp = with(density) { (widthPx * 0.01f).toDp() }
            val cardWidthDp = with(density) { (widthPx - widthPx * 0.01f * 2).toDp() }
            val cardPadDp = with(density) { (widthPx * 0.04f).toDp() }
            // Reach up behind the lower third of the sphere, so the dotted grid
            // runs under the sphere and disappears into a black panel.
            val sphereOverlapDp = compositionHeightDp * 0.33f
            val cardHeightDp = headSizeDp + cardPadDp * 2 + sphereOverlapDp
            val cardCornerDp = with(density) { (widthPx * 0.05f).toDp() }
            // Same curvature as the side bars: flare depth = bar height x 0.27,
            // bar height = 46% of the screen width.
            val cardTopCornerDp = with(density) { (widthPx * 0.46f * 0.27f).toDp() }
            Box(
                modifier = Modifier
                    .padding(
                        start = cardSideGapDp,
                        end = cardSideGapDp,
                        bottom = cardBottomPadDp,
                    )
                    .size(cardWidthDp, cardHeightDp)
                    .clip(
                        RoundedCornerShape(
                            topStart = cardTopCornerDp,
                            topEnd = cardTopCornerDp,
                            bottomStart = cardCornerDp,
                            bottomEnd = cardCornerDp,
                        )
                    )
                    .drawWithCache {
                        // Gradient: top 25% grey, next 10% transition, bottom 65% → black.
                        val grey = Color(0xFF1A1A1A)
                        val darkerGrey = Color(0xFF0F0F0F)
                        val black = Color(0xFF000000)
                        val brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to grey,
                                0.25f to grey,
                                0.35f to darkerGrey,
                                1.0f to black,
                            )
                        )
                        onDrawBehind {
                            drawRect(brush)
                            // Dot grid
                            val dotSpacing = size.minDimension * 0.04f
                            val dotRadius = size.minDimension * 0.004f
                            val dotColor = Color.White.copy(alpha = 0.06f)
                            var yPos = dotSpacing
                            while (yPos < size.height) {
                                var xPos = dotSpacing
                                while (xPos < size.width) {
                                    drawCircle(color = dotColor, radius = dotRadius, center = Offset(xPos, yPos))
                                    xPos += dotSpacing
                                }
                                yPos += dotSpacing
                            }
                        }
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
            }
        }
        // ── Solid black plate behind the whole sphere composition ──
        // It sits ON TOP of the gradient/dot card, so the sphere never shows the
        // grid behind it. It never reaches the two edge panels either: the bottom
        // edge stops just above them, and the bottom corners are rounded to the
        // same radius as a panel's width, so the plate slots into the canal the
        // side bars carve out of the card.
        // The bottom edge must sit on the line where the side panels start:
        //   panelHeight = 0.46w, panelCentre = 0.62h  ->  panelTop = 0.62h - 0.23w
        // ★ The bars are laid out against the FULL screen height, but this plate
        //   lives inside the inset-padded box (which starts below the header and
        //   ends above the tabs). Converting the line into this box's coordinates
        //   is what closes the gap that used to be between plate and bars.
        val windowInsets = effectInsets
        val topInsetPx = windowInsets.getTop(density).toFloat()
        val bottomInsetPx = windowInsets.getBottom(density).toFloat()
        val fullHeightPx = heightPx + topInsetPx + bottomInsetPx
        val barTopOnScreenPx = fullHeightPx * 0.62f - (widthPx * 0.46f) / 2f
        // Nudge past the line, so the plate tucks slightly into the canal.
        val plateExtraDrop = widthPx * 0.025f
        val plateBottomPx = barTopOnScreenPx - topInsetPx + plateExtraDrop
        val plateCorner = with(density) { (widthPx * 0.140f).toDp() }
        val plateHeight = with(density) { plateBottomPx.toDp() }
        // The plate starts at the TOP OF THE SCREEN, not below the header inset.
        // Otherwise the 80 dp strip that carries the title is plain black and the
        // rays stop dead under it. Extending the card up means the light starts
        // behind the title and runs unbroken into the sphere backdrop.
        val plateTopExtendDp = with(density) { topInsetPx.toDp() }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = -plateTopExtendDp)
                .fillMaxWidth()
                .height((plateHeight + plateTopExtendDp).coerceAtLeast(0.dp))
                .clip(
                    RoundedCornerShape(
                        bottomStart = plateCorner,
                        bottomEnd = plateCorner,
                    )
                )
                .drawWithCache {
                    onDrawBehind {
                        drawRect(Color.Black)
                        // Dot grid — but it never enters the circle that runs
                        // through the eight compass labels: dots fade out over a
                        // 5.5% band just outside that circle, so the area the
                        // rings/sphere occupy stays clean.
                        val dotSpacing = size.minDimension * 0.04f
                        val dotRadius = size.minDimension * 0.004f
                        val dotAlpha = 0.04f
                        val circleX = size.width * 0.5f
                        // + topInsetPx: the plate now starts at the screen top, so
                        // every point below it sits one header inset lower than
                        // before. Without this the dot-free circle would ride up
                        // with the card and clip the wrong area.
                        val circleY = size.width * 0.5f - 1.10f * COMP_LIFT_FRAC * size.width + topInsetPx
                        val circleR = size.width * 0.4112f
                        val fadeBand = size.width * 0.055f
                        var yPos = dotSpacing
                        while (yPos < size.height) {
                            var xPos = dotSpacing
                            while (xPos < size.width) {
                                val dx = xPos - circleX
                                val dy = yPos - circleY
                                val k = ((sqrt(dx * dx + dy * dy) - circleR) / fadeBand)
                                    .coerceIn(0f, 1f)
                                if (k > 0.01f) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = dotAlpha * k),
                                        radius = dotRadius,
                                        center = Offset(xPos, yPos),
                                    )
                                }
                                xPos += dotSpacing
                            }
                            yPos += dotSpacing
                        }
                    }
                },
        ) {
            // ── The same light rays as the Wheel Advanced page ──
            // Poured from behind the title at the top of the plate, so the rays
            // start inside the card that sits behind "8D : Spatial Audio" and
            // wash across the whole sphere backdrop. The sphere composition is
            // a later sibling, so it still draws on top of the light.
            // ── The light rays ──
            // Same shader as the Wheel Advanced page, but tuned for this card:
            // Ice (#9EF9FF) light, a source 30% of the plate above the frame, and
            // very wide band edges (0.75) so the rays melt into the black instead
            // of reading as separate beams. The haze mix is high for the same
            // reason: the whole card should read as one soft gradient.
            LightRaysBackground(
                modifier = Modifier.fillMaxSize(),
                color = LumenPalette.Ice,
                sourceY = -0.30f,
                reach = 1.5f,
                brightness = 0.58f,
                edge = 0.75f,
                spread = 1.7f,
                fogMix = 0.45f,
            )
        }

        // ── Head image — above the plate, so expanding the plate never hides it ──
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = cardBottomPadDp)
                    .size(headSizeDp, headSizeDp),
            ) {
                Image(
                    painter = painterResource(headRes),
                    contentDescription = "Spatial audio head",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                // ── Glowing 8D ball that orbits the head ──
                if (eightDOn && ballRotationOn) {
                    SpatialOrbBall(
                        headSizePx = with(density) { headSizeDp.toPx() },
                        headRes = headRes,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                // ── Blend-to-black on the head image ──
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val brush = Brush.verticalGradient(*blendStops(Color.Black))
                            onDrawBehind { drawRect(brush) }
                        },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(compositionHeightDp)
                .align(Alignment.TopCenter),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Pass enabled flag — sphere only rotates when 8D is on.
            // Pass expandProgress so the sphere can cross-fade between old (8 labels +
            // LEFT/RIGHT/UP/DOWN text) and new (1-25 top + 2-24 bottom) structures.
            SphereComposition(
                modifier = Modifier.fillMaxSize(),
                arrowsHighlighted = eightDOn,
                expandProgress = expandProgress,
                expandedSide = expandedSide,
                selectedOrbit = orbitSlider,
                selectedAmbience = ambienceSlider,
                onNumberClick = { num, isTop ->
                    if (isTop) PlaybackConnection.setOrbitSpeed(num)
                    else PlaybackConnection.setSpatialAmbience(num)
                },
                glow = glowLevel,
                sphereMix = sphereMix,
                onQuickTap = {
                    tapTick++
                    val next = !eightDOn
                    PlaybackConnection.set8DEnabled(next)
                    if (!next) { expandedView = false; expandedSide = 0 }
                },
            )
        }

    }

        // ── Top bar: title + menu dots on one line ──
        // Outside the window insets, so the sphere, head and card never move.
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val barWidth = maxWidth
            val startPad = 24.dp
            val endPad = 20.dp
            val gap = 8.dp
            val dotsSize = 40.dp
            val titleText = "8D : Spatial Audio"
            val titleStyle = TextStyle(
                fontFamily = CalSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 37.sp,
            )
            // Playlist title size (37sp), shrunk only if it would not fit on one line.
            val measurer = rememberTextMeasurer()
            val titleWidthPx = with(density) { measurer.measure(titleText, titleStyle).size.width.toFloat() }
            val availablePx = with(density) {
                (barWidth - startPad - endPad - dotsSize - gap).toPx()
            }
            val titleSp =
                if (titleWidthPx > 0f && titleWidthPx > availablePx) 37f * (availablePx / titleWidthPx)
                else 37f

            val capsuleTextSize = with(density) { (barWidth.toPx() * 0.023f).toSp() }
            val capsuleCorner = with(density) { (barWidth.toPx() * 0.03f).toDp() }
            val capsulePadH = with(density) { (barWidth.toPx() * 0.014f).toDp() }
            val capsulePadV = with(density) { (barWidth.toPx() * 0.012f).toDp() }

            // ── Edge panels: Orbit Speed (left), Spatial Ambience (right) ──
            val panelW = barWidth * 0.108f
            val panelH = barWidth * 0.46f
            // Vertical centre of the tabs, as a fraction of the screen height.
            val panelTop = maxHeight * 0.62f - panelH / 2f
            val panelText = with(density) { (barWidth.toPx() * 0.021f).toSp() }
            EffectSidePanel(
                label = "Orbit Speed",
                isOn = expandedView && expandedSide == 1,
                onToggle = {
                    if (expandedView && expandedSide == 1) { expandedView = false; expandedSide = 0 }
                    else { expandedView = true; expandedSide = 1 }
                },
                width = panelW,
                height = panelH,
                isLeft = true,
                textSize = panelText,
                modifier = Modifier.align(Alignment.TopStart).offset(y = panelTop),
            )
            EffectSidePanel(
                label = "Spatial Ambience",
                isOn = expandedView && expandedSide == 2,
                onToggle = {
                    if (expandedView && expandedSide == 2) { expandedView = false; expandedSide = 0 }
                    else { expandedView = true; expandedSide = 2 }
                },
                width = panelW,
                height = panelH,
                isLeft = false,
                textSize = panelText,
                modifier = Modifier.align(Alignment.TopEnd).offset(y = panelTop),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = startPad, end = endPad, top = 16.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = titleText,
                        color = Color.White,
                        fontFamily = CalSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = titleSp.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.weight(1f))
                    // Same 4-dot menu button as the playlist page, on the title line.
                    Box(
                        modifier = Modifier
                            .size(dotsSize)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                            ) { topMenuOpen = !topMenuOpen },
                    ) {
                        // Plain 4-dot menu, identical in both 8D states. No colour
                        // fill when 8D is on — the icon stays a simple outline.
                        listOf(9.dp to 9.dp, 24.dp to 9.dp, 9.dp to 24.dp, 24.dp to 24.dp)
                            .forEach { (dx, dy) ->
                                Box(
                                    modifier = Modifier
                                        .offset(dx, dy)
                                        .size(8.dp)
                                        .border(1.5.dp, Color.White, CircleShape),
                                )
                            }
                    }
                }

                // ── Menu: three capsules under the title, fitted to the screen ──
                if (topMenuOpen) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EffectActionCapsule(
                            label = "Sphere Rotation",
                            active = sphereRotationOn,
                            textSize = capsuleTextSize,
                            corner = capsuleCorner,
                            padH = capsulePadH,
                            padV = capsulePadV,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                sphereRotationOn = !sphereRotationOn
                                prefs.edit().putBoolean("sphere_rotation", sphereRotationOn).apply()
                            },
                        )
                        EffectActionCapsule(
                            label = "Ball Rotation",
                            active = ballRotationOn,
                            textSize = capsuleTextSize,
                            corner = capsuleCorner,
                            padH = capsulePadH,
                            padV = capsulePadV,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                ballRotationOn = !ballRotationOn
                                prefs.edit().putBoolean("ball_rotation", ballRotationOn).apply()
                            },
                        )
                        EffectActionCapsule(
                            label = "Reset Value",
                            active = true,
                            textSize = capsuleTextSize,
                            corner = capsuleCorner,
                            padH = capsulePadH,
                            padV = capsulePadV,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                PlaybackConnection.set8DPreset(Effect8DPreset.BALANCED)
                                expandedView = false
                                expandedSide = 0
                            },
                        )
                    }
                }
            }
        }
    }
}


/**
 * Edge-attached pill, like the reference: the screen edge flows into the bar through a smooth
 * S-curve (concave where it leaves the edge, convex where it becomes the body), a straight
 * inner side, then the same S-curve back to the edge. Mirrored for the right side.
 * The shape's box = the full bar including both flares, so size/position stay as before.
 */
private class SideAttachShape(
    private val isLeft: Boolean,
    private val flareFrac: Float = 0.27f,   // flare height as a fraction of the bar height
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val f = h * flareFrac
        val path = Path().apply {
            if (isLeft) {
                moveTo(0f, 0f)
                cubicTo(0f, f * 0.50f, w, f * 0.50f, w, f)
                lineTo(w, h - f)
                cubicTo(w, h - f * 0.50f, 0f, h - f * 0.50f, 0f, h)
                close()
            } else {
                moveTo(w, 0f)
                cubicTo(w, f * 0.50f, 0f, f * 0.50f, 0f, f)
                lineTo(0f, h - f)
                cubicTo(0f, h - f * 0.50f, w, h - f * 0.50f, w, h)
                close()
            }
        }
        return Outline.Generic(path)
    }
}

/** Chevron drawn with two strokes (no icon dependency). */
@Composable
private fun SideChevron(
    up: Boolean,
    enabled: Boolean,
    width: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(width, width * 0.55f)) {
        val sw = size.width * 0.14f
        val path = Path().apply {
            if (up) {
                moveTo(sw, size.height - sw)
                lineTo(size.width / 2f, sw)
                lineTo(size.width - sw, size.height - sw)
            } else {
                moveTo(sw, sw)
                lineTo(size.width / 2f, size.height - sw)
                lineTo(size.width - sw, sw)
            }
        }
        drawPath(
            path = path,
            color = Color.Black.copy(alpha = if (enabled) 0.85f else 0.25f),
            style = Stroke(width = sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
        )
    }
}

/**
 * Side bar attached to the screen edge:
 *   [ chevron up ]
 *   [ white capsule with the label ]
 *   [ chevron down ]
 * Swipe up / down on the bar steps through [labels]. The chevrons sit outside the capsule but
 * inside the bar.
 */
@Composable
private fun EffectSidePanel(
    label: String,
    isOn: Boolean,
    onToggle: () -> Unit,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    isLeft: Boolean,
    textSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    labels: List<String> = listOf(label),
    onStep: (index: Int) -> Unit = {},
) {
    val shape = remember(isLeft) { SideAttachShape(isLeft) }
    var index by remember { mutableStateOf(0) }
    val safeIndex = index.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
    val canUp = safeIndex < labels.size - 1      // swipe up   -> next capsule
    val canDown = safeIndex > 0                  // swipe down -> previous capsule

    var dragSum by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .size(width, height)
            .clip(shape)
            // Y panel, with the black capsule and black chevrons on top.
            .background(LumenPalette.Ice)
            .pointerInput(labels.size, safeIndex) {
                detectVerticalDragGestures(
                    onDragStart = { dragSum = 0f },
                    onVerticalDrag = { _, dy -> dragSum += dy },
                    onDragEnd = {
                        val threshold = 24.dp.toPx()
                        if (dragSum <= -threshold && canUp) { index = safeIndex + 1; onStep(index) }
                        else if (dragSum >= threshold && canDown) { index = safeIndex - 1; onStep(index) }
                        dragSum = 0f
                    },
                    onDragCancel = { dragSum = 0f },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = height * 0.20f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(height * 0.03f),
        ) {
            SideChevron(up = true, enabled = canUp, width = width * 0.34f)

            // White capsule
            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(width * 0.74f)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black)
                    .clickable { onToggle() },
                contentAlignment = Alignment.Center,
            ) {
                // Text runs along the capsule: bottom-to-top on the left, top-to-bottom on the right.
                Box(
                    modifier = Modifier
                        .drawRotate(if (isLeft) -90f else 90f)
                        .requiredWidth(height * 0.44f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labels.getOrElse(safeIndex) { label },
                        color = Color.White.copy(alpha = if (isOn) 1f else 0.75f),
                        fontFamily = CalSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = textSize,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            SideChevron(up = false, enabled = canDown, width = width * 0.34f)
        }
    }
}

@Composable
private fun EffectActionCapsule(
    label: String,
    active: Boolean,
    textSize: androidx.compose.ui.unit.TextUnit,
    corner: androidx.compose.ui.unit.Dp,
    padH: androidx.compose.ui.unit.Dp,
    padV: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable { onClick() }
            .padding(horizontal = padH, vertical = padV),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color.White else Color.White.copy(alpha = 0.45f),
            fontFamily = CalSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = textSize,
            maxLines = 1,
        )
    }
}


private fun jmix(a: Color, b: Color, t: Float): Color =
    androidx.compose.ui.graphics.lerp(a, b, t)


// ─────────────────────────────────────────────────────────────────────────────
// Glowing 8D ball
//
//   PATH — the outline of the REAL head image (headphones included) is traced from
//          its pixels at runtime, and the ball runs along that outline, just outside
//          it, from one ear over the top to the other ear. Swap the head image and
//          the path follows the new shape by itself. (If the image can't be read, a
//          head-shaped curve is used instead.)
//   LOOK — glossy cream → amber → coral orb with a slowly flowing wave, a pale rim
//          and a soft red-orange haze.
// ─────────────────────────────────────────────────────────────────────────────

private const val HEAD_RAYS = 181
private const val ORBIT_LUT = 256
private const val PI_F = 3.1415927f

/** Ball radius as a fraction of the head box side. */
private const val ORB_R_FRAC = 0.062f

/** Distance from the head outline to the ball CENTRE, in ball radii (1.0 = touching). */
private const val ORB_GAP_R = 1.25f

/**
 * Upper outline of the head, as seen from the ear-level centre point.
 * Units are "bitmap heights" (so they stay isotropic): x / bitmapHeight, y / bitmapHeight.
 * r[k] is the outline radius at angle PI + PI·k/(HEAD_RAYS-1): k = 0 is the LEFT ear,
 * the middle is straight up, k = HEAD_RAYS-1 is the RIGHT ear.
 */
private class HeadTrace(val aspect: Float, val cx: Float, val cy: Float, val r: FloatArray)

private val headTraceCache = java.util.concurrent.ConcurrentHashMap<Int, HeadTrace>()

/** Decodes the head drawable at a small size (raster or vector). Runs off the main thread. */
private fun loadHeadBitmap(ctx: Context, resId: Int, maxDim: Int = 200): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(ctx.resources, resId, bounds)
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(ctx.resources, resId, opts)?.let { return it }
    }
    // Vector (or other) drawable: rasterise it.
    val d = ContextCompat.getDrawable(ctx, resId) ?: return null
    val iw = if (d.intrinsicWidth > 0) d.intrinsicWidth else maxDim
    val ih = if (d.intrinsicHeight > 0) d.intrinsicHeight else maxDim
    val k = maxDim.toFloat() / maxOf(iw, ih)
    val w = maxOf(1, (iw * k).toInt())
    val h = maxOf(1, (ih * k).toInt())
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    d.setBounds(0, 0, w, h)
    d.draw(android.graphics.Canvas(bmp))
    return bmp
}

/**
 * Finds the head + headphones silhouette and returns its upper outline.
 *  1. foreground = alpha (transparent background) or colour distance from the border colour
 *  2. keep the largest connected blob
 *  3. ear level = middle of the widest band of rows (the ear cups)
 *  4. cast rays from the ear-level centre over the top; the farthest foreground pixel on
 *     each ray is the outline (so the headphone band, not the skull, is followed)
 *  5. fill tiny dents and smooth
 */
private fun traceHead(bmp: Bitmap): HeadTrace? {
    val w = bmp.width
    val h = bmp.height
    if (w < 16 || h < 16) return null
    val n = w * h
    val px = IntArray(n)
    bmp.getPixels(px, 0, w, 0, 0, w, h)

    // ── 1. foreground mask ──
    val bd = 2
    val cap = 2 * bd * (w + h) + 16
    val br = IntArray(cap)
    val bgc = IntArray(cap)
    val bb = IntArray(cap)
    var bn = 0
    var clear = 0
    for (y in 0 until h) {
        for (x in 0 until w) {
            if (x >= bd && x < w - bd && y >= bd && y < h - bd) continue
            val c = px[y * w + x]
            if (bn < cap) {
                br[bn] = (c shr 16) and 0xFF
                bgc[bn] = (c shr 8) and 0xFF
                bb[bn] = c and 0xFF
                bn++
            }
            if ((c ushr 24) < 40) clear++
        }
    }
    if (bn == 0) return null
    val mask = BooleanArray(n)
    if (clear.toFloat() / bn > 0.5f) {
        for (i in 0 until n) mask[i] = (px[i] ushr 24) >= 40
    } else {
        java.util.Arrays.sort(br, 0, bn)
        java.util.Arrays.sort(bgc, 0, bn)
        java.util.Arrays.sort(bb, 0, bn)
        val mR = br[bn / 2]
        val mG = bgc[bn / 2]
        val mB = bb[bn / 2]
        val dist = FloatArray(n)
        for (i in 0 until n) {
            val c = px[i]
            dist[i] = maxOf(
                abs(((c shr 16) and 0xFF) - mR),
                abs(((c shr 8) and 0xFF) - mG),
                abs((c and 0xFF) - mB),
            ).toFloat()
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0f
                for (dy in -1..1) {
                    val yy = (y + dy).coerceIn(0, h - 1)
                    for (dx in -1..1) sum += dist[yy * w + (x + dx).coerceIn(0, w - 1)]
                }
                mask[y * w + x] = sum / 9f > 6f && (px[y * w + x] ushr 24) >= 40
            }
        }
    }

    // ── 2. largest connected blob ──
    val lab = IntArray(n)
    val stack = IntArray(n)
    var best = 0
    var bestLab = 0
    var cur = 0
    for (start in 0 until n) {
        if (!mask[start] || lab[start] != 0) continue
        cur++
        var sp = 0
        stack[sp++] = start
        lab[start] = cur
        var count = 0
        while (sp > 0) {
            val p = stack[--sp]
            count++
            val x = p % w
            val y = p / w
            if (x > 0) { val q = p - 1; if (mask[q] && lab[q] == 0) { lab[q] = cur; stack[sp++] = q } }
            if (x < w - 1) { val q = p + 1; if (mask[q] && lab[q] == 0) { lab[q] = cur; stack[sp++] = q } }
            if (y > 0) { val q = p - w; if (mask[q] && lab[q] == 0) { lab[q] = cur; stack[sp++] = q } }
            if (y < h - 1) { val q = p + w; if (mask[q] && lab[q] == 0) { lab[q] = cur; stack[sp++] = q } }
        }
        if (count > best) { best = count; bestLab = cur }
    }
    if (bestLab == 0) return null

    // ── 3. silhouette extent + ear level ──
    val left = IntArray(h) { -1 }
    val right = IntArray(h) { -1 }
    var top = -1
    var bot = -1
    var rowsWith = 0
    for (y in 0 until h) {
        var lo = -1
        var hi = -1
        for (x in 0 until w) {
            if (lab[y * w + x] == bestLab) {
                if (lo < 0) lo = x
                hi = x
            }
        }
        left[y] = lo
        right[y] = hi
        if (lo >= 0) {
            rowsWith++
            if (top < 0) top = y
            bot = y
        }
    }
    if (top < 0 || rowsWith < h * 0.3f) return null
    val bh = bot - top + 1

    val wid = FloatArray(h) { if (left[it] >= 0) (right[it] - left[it]).toFloat() else 0f }
    val ws = FloatArray(h) { y ->
        var s = 0f
        for (d in -2..2) {
            val yy = y + d
            if (yy in 0 until h) s += wid[yy]
        }
        s / 5f
    }
    val y0 = (top + 0.18f * bh).toInt().coerceIn(0, h - 1)
    val y1 = (top + 0.62f * bh).toInt().coerceIn(y0, h - 1)
    var widest = 0f
    for (y in y0..y1) widest = maxOf(widest, ws[y])
    var first = y0
    while (first < y1 && ws[first] < 0.96f * widest) first++
    var run = first
    while (run + 1 <= y1 && ws[run + 1] >= 0.96f * widest) run++
    val ye = (first + run) / 2
    if (left[ye] < 0) return null
    val xc = (left[ye] + right[ye]) / 2f

    // ── 4. rays over the top: left ear → top → right ear ──
    val rmax = sqrt((w * w + h * h).toFloat())
    val raw = FloatArray(HEAD_RAYS)
    for (k in 0 until HEAD_RAYS) {
        val th = PI_F + PI_F * k / (HEAD_RAYS - 1)
        val c = cos(th)
        val s = sin(th)
        var last = 0f
        var t = 0f
        while (t < rmax) {
            val x = (xc + c * t).roundToInt()
            val y = (ye + s * t).roundToInt()
            if (x < 0 || x >= w || y < 0 || y >= h) break
            if (lab[y * w + x] == bestLab) last = t
            t += 0.5f
        }
        raw[k] = last
    }

    // ── 5. fill small dents (sliding max), then smooth (gaussian) ──
    val filled = FloatArray(HEAD_RAYS) { i ->
        var m = 0f
        for (d in -5..5) m = maxOf(m, raw[(i + d).coerceIn(0, HEAD_RAYS - 1)])
        m
    }
    val sigma = 4f
    val kk = 12
    val kern = FloatArray(2 * kk + 1) {
        val z = (it - kk) / sigma
        exp(-0.5f * z * z)
    }
    var ksum = 0f
    for (v in kern) ksum += v
    val smooth = FloatArray(HEAD_RAYS) { i ->
        var s = 0f
        for (d in -kk..kk) s += kern[d + kk] * filled[(i + d).coerceIn(0, HEAD_RAYS - 1)]
        s / ksum
    }

    // Sanity: a real head outline is neither tiny nor wider than the picture.
    var rMin = Float.MAX_VALUE
    var rMax = 0f
    for (v in smooth) {
        if (v < rMin) rMin = v
        if (v > rMax) rMax = v
    }
    if (rMin < 0.12f * bh || rMax > 0.98f * maxOf(w, h)) return null

    return HeadTrace(
        aspect = w.toFloat() / h,
        cx = xc / h,
        cy = ye.toFloat() / h,
        r = FloatArray(HEAD_RAYS) { smooth[it] / h },
    )
}

/** Head-shaped curve (rounded box) used only if the real image can't be traced. */
private fun fallbackHeadTrace(): HeadTrace {
    val r = FloatArray(HEAD_RAYS) { k ->
        val th = PI_F + PI_F * k / (HEAD_RAYS - 1)
        val p = 2.6f
        val c = abs(cos(th)) / 0.40f
        val s = abs(sin(th)) / 0.41f
        (c.pow(p) + s.pow(p)).pow(-1f / p)
    }
    return HeadTrace(aspect = 1f, cx = 0.5f, cy = 0.5f, r = r)
}

/**
 * The ball's track in canvas pixels: the traced outline pushed outward by [gapPx],
 * resampled to ORBIT_LUT points that are evenly spaced ALONG the path (so the ball
 * keeps its speed round the headphone cups). Returns x0,y0,x1,y1,…  — index 0 is the
 * left ear, the last point is the right ear.
 */
private fun buildOrbit(trace: HeadTrace, boxW: Float, boxH: Float, gapPx: Float): FloatArray {
    // The head image is drawn with ContentScale.Fit, centred in the box.
    val scale = minOf(boxH, boxW / trace.aspect)           // pixels per "bitmap height"
    val ox = (boxW - trace.aspect * scale) / 2f
    val oy = (boxH - scale) / 2f
    val gap = gapPx / scale

    val xs = FloatArray(HEAD_RAYS)
    val ys = FloatArray(HEAD_RAYS)
    for (k in 0 until HEAD_RAYS) {
        val th = PI_F + PI_F * k / (HEAD_RAYS - 1)
        val rr = trace.r[k] + gap
        xs[k] = ox + (trace.cx + rr * cos(th)) * scale
        ys[k] = oy + (trace.cy + rr * sin(th)) * scale
    }
    val cum = FloatArray(HEAD_RAYS)
    for (k in 1 until HEAD_RAYS) {
        val dx = xs[k] - xs[k - 1]
        val dy = ys[k] - ys[k - 1]
        cum[k] = cum[k - 1] + sqrt(dx * dx + dy * dy)
    }
    val total = cum[HEAD_RAYS - 1]
    val out = FloatArray(ORBIT_LUT * 2)
    var seg = 0
    for (i in 0 until ORBIT_LUT) {
        val target = total * i / (ORBIT_LUT - 1)
        while (seg < HEAD_RAYS - 2 && cum[seg + 1] < target) seg++
        val span = cum[seg + 1] - cum[seg]
        val f = if (span > 1e-6f) ((target - cum[seg]) / span).coerceIn(0f, 1f) else 0f
        out[2 * i] = xs[seg] + (xs[seg + 1] - xs[seg]) * f
        out[2 * i + 1] = ys[seg] + (ys[seg + 1] - ys[seg]) * f
    }
    return out
}

@Composable
private fun SpatialOrbBall(
    headSizePx: Float,
    headRes: Int,
    modifier: Modifier = Modifier,
) {
    var phase by remember { mutableStateOf(0f) }
    // Poll the audio thread's LFO phase every vsync for smooth, jitter-free tracking.
    // withFrameNanos suspends until the next display frame — better than delay(16)
    // which can drift and cause the ball to feel out of sync with the audio.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            phase = com.rajatxo.coral.playback.Spatial8DProcessor.latestPhase
            androidx.compose.runtime.withFrameNanos { }
        }
    }

    // Trace the real head image once (off the main thread, then cached).
    val context = LocalContext.current
    val trace by produceState<HeadTrace?>(initialValue = headTraceCache[headRes], headRes) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                headTraceCache[headRes] ?: run {
                    val traced = runCatching {
                        val bmp = loadHeadBitmap(context, headRes)
                        val t = if (bmp != null) traceHead(bmp) else null
                        bmp?.recycle()
                        t
                    }.getOrNull() ?: fallbackHeadTrace()
                    headTraceCache[headRes] = traced
                    traced
                }
            }
        }
    }

    val ballR = headSizePx * ORB_R_FRAC
    val orbit = remember(trace, headSizePx) {
        trace?.let { buildOrbit(it, headSizePx, headSizePx, ballR * ORB_GAP_R) }
    }

    val orbClip = remember { Path() }
    val bandPath = remember { Path() }

    Canvas(modifier = modifier) {
        val lut = orbit ?: return@Canvas

        // sin(phase) < 0 → sound LEFT → left ear (start of the track)
        // sin(phase) > 0 → sound RIGHT → right ear (end of the track)
        val pos = (sin(phase) + 1f) * 0.5f * (ORBIT_LUT - 1)
        val i0 = pos.toInt().coerceIn(0, ORBIT_LUT - 2)
        val fr = pos - i0
        val ballX = lut[2 * i0] + (lut[2 * i0 + 2] - lut[2 * i0]) * fr
        val ballY = lut[2 * i0 + 1] + (lut[2 * i0 + 3] - lut[2 * i0 + 1]) * fr

        // Wave phase from the wall clock, same 7 s period and same formula as
        // the dot sphere — so the orb's wavy boundary and the sphere's colour
        // movement are phase-locked.
        val wave = ((android.os.SystemClock.elapsedRealtime() % 7000L) / 7000f) *
            (2f * Math.PI).toFloat()
        drawGlowOrb(ballX, ballY, ballR, wave, orbClip, bandPath)
    }
}

/**
 * Glossy orb: cream top → amber → coral-red on the left, a flowing wave boundary,
 * soft peach light along the bottom, a pale rim, and a warm red-orange haze around it.
 */
private fun DrawScope.drawGlowOrb(
    bx: Float,
    by: Float,
    r: Float,
    wave: Float,
    clip: Path,
    band: Path,
) {
    val c = Offset(bx, by)

    // ── haze ──
    val haze = Color(0xFFE23E24)
    val hazeR = r * 3.4f
    drawCircle(
        brush = Brush.radialGradient(
            0f to haze.copy(alpha = 0.50f),
            0.294f to haze.copy(alpha = 0.46f),
            0.441f to haze.copy(alpha = 0.32f),
            0.588f to haze.copy(alpha = 0.15f),
            0.765f to haze.copy(alpha = 0.06f),
            1f to haze.copy(alpha = 0f),
            center = c,
            radius = hazeR,
        ),
        radius = hazeR,
        center = c,
    )

    // ── body, clipped to the disc ──
    clip.reset()
    clip.addOval(Rect(bx - r, by - r, bx + r, by + r))
    clipPath(clip) {
        // base: cream → amber → peach, top to bottom
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFFFFF7BA),
                0.05f to Color(0xFFFFF7BA),
                0.60f to Color(0xFFFFC868),
                1f to Color(0xFFFFBE70),
                startY = by - r,
                endY = by + r,
            ),
            topLeft = Offset(bx - r, by - r),
            size = Size(2f * r, 2f * r),
        )

        // orange below a wavy boundary (feathered: 4 offset copies)
        val orange = Color(0xFFFF9C3A)
        val steps = 16
        for (off in floatArrayOf(-0.12f, -0.04f, 0.04f, 0.12f)) {
            band.reset()
            for (i in 0..steps) {
                val u = -1.05f + 2.1f * i / steps
                val yb = 0.02f + 0.30f * u +
                    0.05f * sin(3.3f * u + wave) +
                    0.03f * sin(7.1f * u - 2f * wave + 1f) + off
                val x = bx + u * r
                val y = by + yb * r
                if (i == 0) band.moveTo(x, y) else band.lineTo(x, y)
            }
            band.lineTo(bx + 1.05f * r, by + 1.4f * r)
            band.lineTo(bx - 1.05f * r, by + 1.4f * r)
            band.close()
            drawPath(path = band, color = orange.copy(alpha = 0.33f))
        }

        // hot coral-red blob on the left
        val red = Color(0xFFFD5834)
        val redC = Offset(bx - 0.78f * r, by + (0.12f + 0.04f * sin(wave)) * r)
        drawCircle(
            brush = Brush.radialGradient(
                0f to red.copy(alpha = 0.92f),
                0.30f to red.copy(alpha = 0.70f),
                0.50f to red.copy(alpha = 0.45f),
                0.70f to red.copy(alpha = 0.28f),
                0.85f to red.copy(alpha = 0.10f),
                1f to red.copy(alpha = 0f),
                center = redC,
                radius = 0.8f * r,
            ),
            radius = 0.8f * r,
            center = redC,
        )

        // soft peach light rising from the bottom rim
        val peach = Color(0xFFFFD6A0)
        val peachC = Offset(bx + 0.10f * r, by + 1.05f * r)
        drawCircle(
            brush = Brush.radialGradient(
                0f to peach.copy(alpha = 0.55f),
                0.30f to peach.copy(alpha = 0.33f),
                0.50f to peach.copy(alpha = 0.21f),
                0.75f to peach.copy(alpha = 0.04f),
                1f to peach.copy(alpha = 0f),
                center = peachC,
                radius = 1.0f * r,
            ),
            radius = 1.0f * r,
            center = peachC,
        )

        // cream gloss, upper right
        val gloss = Color(0xFFFFFCCD)
        val glossC = Offset(bx + 0.28f * r, by - 0.62f * r)
        drawCircle(
            brush = Brush.radialGradient(
                0f to gloss.copy(alpha = 0.75f),
                0.25f to gloss.copy(alpha = 0.52f),
                0.50f to gloss.copy(alpha = 0.33f),
                0.75f to gloss.copy(alpha = 0.14f),
                1f to gloss.copy(alpha = 0f),
                center = glossC,
                radius = 0.95f * r,
            ),
            radius = 0.95f * r,
            center = glossC,
        )

        // pale rim so the sphere reads round
        val rim = Color(0xFFFFEECD)
        drawCircle(
            brush = Brush.radialGradient(
                0f to rim.copy(alpha = 0f),
                0.78f to rim.copy(alpha = 0f),
                0.90f to rim.copy(alpha = 0.10f),
                1f to rim.copy(alpha = 0.32f),
                center = c,
                radius = r,
            ),
            radius = r,
            center = c,
        )
    }
}


// ─────────────────────────────────────────────────────────────────────────────
// Glass orb — iridescent glass petals that assemble, ignite and burst
//
// Twenty curved glass plates (the vertices of a dodecahedron) appear as small
// shards, grow and lock into a tumbling spherical shell. The tumble decelerates
// until a five-petal "flower" faces the viewer, a white-violet core ignites in
// the middle and keeps growing, and at ~7.4 s the shell bursts: plates drift
// apart, shrink and fade, the core flares and then dies, and the loop restarts
// from an empty screen.
//
// Plain Canvas maths (3D rotation + light perspective + layered gradients),
// no GL. `t` is seconds since the tab was opened: one assemble, then a
// slow perpetual tumble.
// ─────────────────────────────────────────────────────────────────────────────

/** Assembly + deceleration ends here; after this the shell just keeps turning. */
private const val GLASS_SETTLE_S = 2.5f
/** Constant tumble speed once the shell has assembled (rad/s, ≈17°/s). */
private const val GLASS_SPIN_RAD_S = 0.30f
private const val GLASS_PLATES = 20
private const val GLASS_EDGE_PTS = 28
private const val GLASS_CAM_DIST = 4.6f

/** Real GPU blur across the whole shell (every plate edge, core, halo): 5 dp. */
private const val GLASS_BLUR_DP = 5f
/** Draw pass: 0 = interior (blurred), 1 = front shell (crisp). */
private const val GLASS_PASS_BACK = 0
private const val GLASS_PASS_FRONT = 1

/** Whole-composition upward nudge, as a fraction of the composition width. */
private const val COMP_LIFT_FRAC = 0.035f

// 8D on → ice-cyan plates (#9EF9FF) with a lime glow ball (#D4FF9C) burning
// inside. The tints below are all pulled around #9EF9FF so every petal reads
// as the same colour while keeping a little depth.
private val GlassCyanDeep = Color(0xFF3FA9BD)     // cyan shadow
private val GlassCyanBlue = Color(0xFF6FD9E8)     // cyan body
private val GlassCyanMain = Color(0xFF9EF9FF)     // ★ requested plate colour
private val GlassCyanViolet = Color(0xFFB6FBFF)   // pale cyan
private val GlassCyanPink = Color(0xFFCBFCFF)     // paler cyan
private val GlassCyanPale = Color(0xFFE4FFFF)     // cyan gloss
private val GlassCyanLavender = Color(0xFFD5FDFF)// cyan rim
private val GlassBall = Color(0xFFD4FF9C)         // ★ inner glow ball

// 8D off → colourless crystal. Same alphas, just milled white glass.
private val GlassWhiteDeep = Color(0xFF46525E)
private val GlassWhiteBlue = Color(0xFFDDE6EF)
private val GlassWhiteCyan = Color(0xFFFFFFFF)
private val GlassWhiteViolet = Color(0xFFC3CCD6)
private val GlassWhitePink = Color(0xFFEEF2F7)
private val GlassWhitePale = Color(0xFFFFFFFF)
private val GlassWhiteLavender = Color(0xFFE8EDF3)

/** One frame's glass palette: white crystal at [mix] = 0, colour at 1. */
private class GlassPalette(
    val deep: Color,
    val blue: Color,
    val cyan: Color,
    val violet: Color,
    val pink: Color,
    val pale: Color,
    val lavender: Color,
    val hot: Color,
    /** The glowing ball inside the shell (lime when 8D is on). */
    val ball: Color,
)

private fun glassPalette(mix: Float): GlassPalette {
    val m = mix.coerceIn(0f, 1f)
    return GlassPalette(
        deep = jmix(GlassWhiteDeep, GlassCyanDeep, m),
        blue = jmix(GlassWhiteBlue, GlassCyanBlue, m),
        cyan = jmix(GlassWhiteCyan, GlassCyanMain, m),
        violet = jmix(GlassWhiteViolet, GlassCyanViolet, m),
        pink = jmix(GlassWhitePink, GlassCyanPink, m),
        pale = jmix(GlassWhitePale, GlassCyanPale, m),
        lavender = jmix(GlassWhiteLavender, GlassCyanLavender, m),
        hot = jmix(jmix(GlassWhitePale, GlassWhiteLavender, 0.35f), GlassBall, m),
        ball = jmix(GlassWhitePale, GlassBall, m),
    )
}

private fun Color.ga(a: Float): Color = copy(alpha = a.coerceIn(0f, 1f))

private fun glassClamp01(x: Float): Float = x.coerceIn(0f, 1f)

private fun glassSmooth(a: Float, b: Float, x: Float): Float {
    val u = glassClamp01((x - a) / (b - a))
    return u * u * (3f - 2f * u)
}

private fun glassEaseOut(x: Float): Float {
    val u = 1f - glassClamp01(x)
    return 1f - u * u * u
}

private fun glassEaseIn(x: Float): Float {
    val u = glassClamp01(x)
    return u * u * u
}

/** Rodrigues rotation matrix (row-major 3x3) about the unit axis (ax, ay, az). */
private fun glassRotation(out: FloatArray, ax: Float, ay: Float, az: Float, angle: Float) {
    val c = cos(angle)
    val s = sin(angle)
    val k = 1f - c
    out[0] = c + ax * ax * k
    out[1] = ax * ay * k - az * s
    out[2] = ax * az * k + ay * s
    out[3] = ay * ax * k + az * s
    out[4] = c + ay * ay * k
    out[5] = ay * az * k - ax * s
    out[6] = az * ax * k - ay * s
    out[7] = az * ay * k + ax * s
    out[8] = c + az * az * k
}

/** out = a * b (row-major 3x3). `out` must not alias `a` or `b`. */
private fun glassMul(out: FloatArray, a: FloatArray, b: FloatArray) {
    for (r in 0 until 3) {
        for (c in 0 until 3) {
            out[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
        }
    }
}

private class GlassField {
    val n = GLASS_PLATES
    val np = GLASS_EDGE_PTS

    // Static plate data (built once).
    val dx = FloatArray(n)                 // unit direction of each plate on the sphere
    val dy = FloatArray(n)
    val dz = FloatArray(n)
    val wv = FloatArray(n * np * 3)        // outline offsets in the tangent plane (unit scale)
    val drx = FloatArray(n)                // tangential drift direction while assembling
    val dry = FloatArray(n)
    val drz = FloatArray(n)
    val startOff = FloatArray(n)           // how far off the surface a plate starts
    val delayIn = FloatArray(n)            // assembly stagger
    val delayOut = FloatArray(n)           // burst stagger
    val burstX = FloatArray(n)             // screen drift on burst
    val burstY = FloatArray(n)
    val seed = FloatArray(n)

    // Pose that puts a pentagon face (5 plates around an opening) toward the viewer.
    val rt = FloatArray(9)

    // Per-frame scratch (no allocation while drawing).
    val rs = FloatArray(9)
    val mat = FloatArray(9)
    val sx = FloatArray(n * np)
    val sy = FloatArray(n * np)
    val pcx = FloatArray(n)
    val pcy = FloatArray(n)
    val prad = FloatArray(n)
    val pz = FloatArray(n)
    val pnx = FloatArray(n)
    val pny = FloatArray(n)
    val pnz = FloatArray(n)
    val pvis = FloatArray(n)
    val order = IntArray(n)
    val path = Path()

    init {
        val phi = (1f + sqrt(5f)) / 2f
        val ip = 1f / phi
        val raw = ArrayList<FloatArray>()
        for (a in intArrayOf(-1, 1)) for (b in intArrayOf(-1, 1)) for (c in intArrayOf(-1, 1)) {
            raw.add(floatArrayOf(a.toFloat(), b.toFloat(), c.toFloat()))
        }
        for (a in floatArrayOf(-1f, 1f)) for (b in floatArrayOf(-1f, 1f)) {
            raw.add(floatArrayOf(0f, a * ip, b * phi))
            raw.add(floatArrayOf(a * ip, b * phi, 0f))
            raw.add(floatArrayOf(a * phi, 0f, b * ip))
        }

        val rnd = Random(29)
        val alpha0 = 0.33f                         // angular radius of a plate (rad)
        for (i in 0 until n) {
            val v = raw[i]
            val len = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
            dx[i] = v[0] / len; dy[i] = v[1] / len; dz[i] = v[2] / len

            // tangent basis (t1, t2) ⟂ d
            val hx = if (abs(dy[i]) < 0.9f) 0f else 1f
            val hy = if (abs(dy[i]) < 0.9f) 1f else 0f
            var t1x = hy * dz[i]
            var t1y = -hx * dz[i]
            var t1z = hx * dy[i] - hy * dx[i]
            val l1 = sqrt(t1x * t1x + t1y * t1y + t1z * t1z)
            t1x /= l1; t1y /= l1; t1z /= l1
            val t2x = dy[i] * t1z - dz[i] * t1y
            val t2y = dz[i] * t1x - dx[i] * t1z
            val t2z = dx[i] * t1y - dy[i] * t1x

            // random roll so the petals don't all point the same way
            val roll = rnd.nextFloat() * TWO_PI_F
            val cr = cos(roll); val sr = sin(roll)
            val a1x = t1x * cr + t2x * sr; val a1y = t1y * cr + t2y * sr; val a1z = t1z * cr + t2z * sr
            val a2x = -t1x * sr + t2x * cr; val a2y = -t1y * sr + t2y * cr; val a2z = -t1z * sr + t2z * cr

            val size = 0.92f + rnd.nextFloat() * 0.16f
            val ex = 1.10f + rnd.nextFloat() * 0.18f     // long axis
            val ey = 0.84f + rnd.nextFloat() * 0.14f     // short axis
            val sa = rnd.nextFloat() * TWO_PI_F
            val sb = rnd.nextFloat() * TWO_PI_F
            for (k in 0 until np) {
                val ph = TWO_PI_F * k / np
                // slightly organic outline instead of a perfect ellipse
                val r = 1f + 0.10f * sin(ph + sa) + 0.06f * sin(2f * ph + sb)
                val ox = alpha0 * size * ex * cos(ph) * r
                val oy = alpha0 * size * ey * sin(ph) * r
                val o = (i * np + k) * 3
                wv[o] = a1x * ox + a2x * oy
                wv[o + 1] = a1y * ox + a2y * oy
                wv[o + 2] = a1z * ox + a2z * oy
            }

            val dd = rnd.nextFloat() * TWO_PI_F
            drx[i] = t1x * cos(dd) + t2x * sin(dd)
            dry[i] = t1y * cos(dd) + t2y * sin(dd)
            drz[i] = t1z * cos(dd) + t2z * sin(dd)

            startOff[i] = 0.12f + rnd.nextFloat() * 0.40f
            delayIn[i] = 0.10f + 0.42f * rnd.nextFloat()
            delayOut[i] = 7.35f + 0.35f * rnd.nextFloat()
            burstX[i] = rnd.nextFloat() * 2f - 1f
            burstY[i] = 0.45f + rnd.nextFloat() * 0.55f
            seed[i] = rnd.nextFloat() * TWO_PI_F
        }

        // Rotate the pentagon-face axis (1, 0, φ) onto +Z (toward the viewer):
        // axis = a × z = (0, -1, 0) after normalising, angle = acos(a·z).
        val azz = phi / sqrt(1f + phi * phi)
        glassRotation(rt, 0f, -1f, 0f, acos(azz))
    }
}

/**
 * @param rad  radius of the assembled shell in px
 * @param t    seconds since the Effect tab was opened (0 = first frame)
 * @param glow 0..0.55 tap burst
 */
private fun DrawScope.drawGlassShell(
    f: GlassField,
    baseX: Float,
    baseY: Float,
    rad: Float,
    t: Float,
    glow: Float,
    mix: Float = 1f,
    pass: Int = GLASS_PASS_FRONT,
) {
    val tt = t.coerceAtLeast(0f)
    val mixK = mix.coerceIn(0f, 1f)
    val pal = glassPalette(mix)
    val c0 = Offset(baseX, baseY)
    val g = 1f + glow * 1.4f
    val d = GLASS_CAM_DIST
    val kScale = rad * 0.977f

    // ── orientation: fast tumble that decelerates onto the "flower" pose and
    //    then keeps turning slowly for as long as the page is open ──
    val buildT = tt.coerceAtMost(GLASS_SETTLE_S)
    val settle = 1f - glassEaseOut(buildT / GLASS_SETTLE_S)
    val theta = 5.2f * settle + GLASS_SPIN_RAD_S * (tt - GLASS_SETTLE_S).coerceAtLeast(0f)
    glassRotation(f.rs, 0.3651f, 0.9129f, 0.1826f, theta)
    glassMul(f.mat, f.rs, f.rt)
    val m = f.mat

    // ── plate poses → screen-space outlines (one-shot assemble: plates fly in
    //    from small shards and lock; nothing ever bursts or re-joins) ──
    var sumVis = 0f
    for (i in 0 until f.n) {
        val a = glassEaseOut((tt - f.delayIn[i]) / 0.75f)
        val vis = a
        f.pvis[i] = vis
        sumVis += vis
        if (vis < 0.004f) continue

        val extra = (1f - a) * f.startOff[i]
        val scl = 0.12f + 0.88f * a
        val drift = (1f - a) * 0.28f
        val ox = f.drx[i] * drift
        val oy = f.dry[i] * drift
        val oz = f.drz[i] * drift

        val ddx = f.dx[i]; val ddy = f.dy[i]; val ddz = f.dz[i]
        val rz = m[6] * (ddx * (1f + extra) + ox) + m[7] * (ddy * (1f + extra) + oy) + m[8] * (ddz * (1f + extra) + oz)
        f.pz[i] = rz
        f.pnx[i] = m[0] * ddx + m[1] * ddy + m[2] * ddz
        f.pny[i] = m[3] * ddx + m[4] * ddy + m[5] * ddz
        f.pnz[i] = m[6] * ddx + m[7] * ddy + m[8] * ddz

        var sumX = 0f
        var sumY = 0f
        val base = i * f.np
        for (k in 0 until f.np) {
            val o = (base + k) * 3
            var ux = ddx + f.wv[o] * scl
            var uy = ddy + f.wv[o + 1] * scl
            var uz = ddz + f.wv[o + 2] * scl
            val il = (1f + extra) / sqrt(ux * ux + uy * uy + uz * uz)
            ux = ux * il + ox; uy = uy * il + oy; uz = uz * il + oz
            val rx = m[0] * ux + m[1] * uy + m[2] * uz
            val ry = m[3] * ux + m[4] * uy + m[5] * uz
            val rzz = m[6] * ux + m[7] * uy + m[8] * uz
            val ps = d / (d - rzz)
            val px = baseX + rx * ps * kScale
            val py = baseY - ry * ps * kScale
            f.sx[base + k] = px
            f.sy[base + k] = py
            sumX += px
            sumY += py
        }
        val cx = sumX / f.np
        val cy = sumY / f.np
        var rmax = 1f
        for (k in 0 until f.np) {
            val ex = f.sx[base + k] - cx
            val ey = f.sy[base + k] - cy
            val dd = sqrt(ex * ex + ey * ey)
            if (dd > rmax) rmax = dd
        }
        f.pcx[i] = cx
        f.pcy[i] = cy
        f.prad[i] = rmax
    }
    val asm = sumVis / f.n

    // ── 1. soft halo around the silhouette + faint body haze (interior) ──
    if (pass == GLASS_PASS_BACK && asm > 0.003f) {
        val haloR = rad * 1.32f
        drawCircle(
            brush = Brush.radialGradient(
                0f to pal.blue.ga(0f),
                0.55f to pal.blue.ga(0.05f * asm * g),
                0.74f to pal.blue.ga(0.20f * asm * g),
                0.86f to pal.deep.ga(0.10f * asm * g),
                1f to pal.deep.ga(0f),
                center = c0,
                radius = haloR,
            ),
            radius = haloR,
            center = c0,
        )
        val bodyR = rad * 0.97f
        drawCircle(
            brush = Brush.radialGradient(
                0f to pal.deep.ga(0.02f * asm),
                0.75f to pal.deep.ga(0.08f * asm * g),
                1f to pal.blue.ga(0.20f * asm * g),
                center = c0,
                radius = bodyR,
            ),
            radius = bodyR,
            center = c0,
        )
    }

    // ── depth order (far → near) ──
    val ord = f.order
    var cnt = 0
    for (i in 0 until f.n) {
        if (f.pvis[i] >= 0.004f) { ord[cnt] = i; cnt++ }
    }
    for (a in 1 until cnt) {
        val key = ord[a]
        val kz = f.pz[key]
        var j = a - 1
        while (j >= 0 && f.pz[ord[j]] > kz) { ord[j + 1] = ord[j]; j-- }
        ord[j + 1] = key
    }

    // ── 2. plates on the far side (interior) ──
    if (pass == GLASS_PASS_BACK) {
        for (q in 0 until cnt) {
            val i = ord[q]
            if (f.pz[i] < 0f) drawGlassPlate(f, i, c0, rad, tt, g, pal)
        }
    }

    // ── 3. core, seen through the front glass ──
    var core = 0.30f * glassSmooth(0.7f, 1.3f, tt) +
        0.50f * glassSmooth(1.3f, 2.5f, tt)
    // gentle breathing once lit — the bubble stays alive without looping
    core *= 1f + 0.05f * sin(tt * 2.2f) * glassSmooth(1.3f, 1.8f, tt)
    if (pass == GLASS_PASS_BACK && core > 0.004f) {
        val kg = core * g
        // vertical streak while the core first ignites (~3.6 s)
        val sd = (tt - 1.4f) / 0.14f
        val streak = 1f + 1.5f * exp(-sd * sd)
        // Wide halo first: the ball now throws light well past its own disc.
        val outR = rad * (0.55f + 0.55f * core) * (1f + glow * 0.6f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to pal.ball.ga(0.20f * kg * mixK),
                0.45f to pal.ball.ga(0.10f * kg * mixK),
                0.78f to pal.ball.ga(0.035f * kg * mixK),
                1f to pal.ball.ga(0f),
                center = c0,
                radius = outR,
            ),
            radius = outR,
            center = c0,
            blendMode = BlendMode.Plus,
        )
        val haloR = rad * (0.16f + 0.62f * core) * (1f + glow * 0.6f)
        scale(scaleX = 1f, scaleY = streak, pivot = c0) {
            drawCircle(
                brush = Brush.radialGradient(
                    0f to pal.hot.ga(0.80f * kg),
                    0.16f to pal.ball.ga(0.64f * kg),
                    0.44f to pal.ball.ga(0.30f * kg),
                    0.74f to pal.ball.ga(0.10f * kg),
                    1f to pal.ball.ga(0f),
                    center = c0,
                    radius = haloR,
                ),
                radius = haloR,
                center = c0,
                blendMode = BlendMode.Plus,
            )
            val discR = rad * (0.016f + 0.034f * core) * (1f + glow * 0.7f)
            drawCircle(
                color = pal.hot.ga(1.1f * core),
                radius = discR,
                center = c0,
            )
        }
    }

    // ── 4. plates on the near side — also inside the blur pass, so every
    //    plate's outline dissolves into the background instead of ending in
    //    a visible edge ──
    if (pass == GLASS_PASS_BACK) {
        for (q in 0 until cnt) {
            val i = ord[q]
            if (f.pz[i] >= 0f) drawGlassPlate(f, i, c0, rad, tt, g, pal)
        }
    }

    // ── 5. the glow ball's light pooling across every petal ──
    //    A soft lime wash over the whole shell: since this layer is blurred,
    //    it reads as the core's colour reflecting through all the glass.
    if (pass == GLASS_PASS_BACK && mixK > 0.01f && core > 0.01f) {
        val washR = rad * 1.18f
        drawCircle(
            brush = Brush.radialGradient(
                0f to pal.ball.ga(0.22f * core * mixK * g),
                0.45f to pal.ball.ga(0.13f * core * mixK * g),
                0.78f to pal.ball.ga(0.05f * core * mixK * g),
                1f to pal.ball.ga(0f),
                center = c0,
                radius = washR,
            ),
            radius = washR,
            center = c0,
            blendMode = BlendMode.Plus,
        )
    }

    // ── 6. the only crisp thing left: a pin-point core highlight on top ──
    if (pass == GLASS_PASS_FRONT && core > 0.05f) {
        val r = rad * (0.014f + 0.020f * core)
        drawCircle(
            brush = Brush.radialGradient(
                0f to pal.hot.ga(0.85f * core),
                0.5f to pal.lavender.ga(0.35f * core),
                1f to pal.lavender.ga(0f),
                center = c0,
                radius = r * 3f,
            ),
            radius = r * 3f,
            center = c0,
            blendMode = BlendMode.Plus,
        )
    }
}

/** One glass petal: edge-lit body, iridescent patches, glowing rim. */
private fun DrawScope.drawGlassPlate(
    f: GlassField,
    i: Int,
    c0: Offset,
    rad: Float,
    tt: Float,
    g: Float,
    pal: GlassPalette,
) {
    val np = f.np
    val base = i * np

    // closed smooth outline (Catmull-Rom → cubic Béziers)
    val p = f.path
    p.reset()
    p.moveTo(f.sx[base], f.sy[base])
    for (k in 0 until np) {
        val k0 = base + (k + np - 1) % np
        val k1 = base + k
        val k2 = base + (k + 1) % np
        val k3 = base + (k + 2) % np
        p.cubicTo(
            f.sx[k1] + (f.sx[k2] - f.sx[k0]) / 6f, f.sy[k1] + (f.sy[k2] - f.sy[k0]) / 6f,
            f.sx[k2] - (f.sx[k3] - f.sx[k1]) / 6f, f.sy[k2] - (f.sy[k3] - f.sy[k1]) / 6f,
            f.sx[k2], f.sy[k2],
        )
    }
    p.close()

    // Near/far crossfade. A plate rotating from the back of the shell to the
    // front now dissolves smoothly instead of snapping 0.55 → 1.0 (and suddenly
    // growing a rim) the instant it crosses z = 0.
    val depth01 = ((f.pz[i] / (rad * 0.34f)) + 1f) * 0.5f
    val depthK = 0.50f + 0.50f * depth01.coerceIn(0f, 1f)
    val v = f.pvis[i] * depthK
    val cx = f.pcx[i]
    val cy = f.pcy[i]
    val r = f.prad[i].coerceAtLeast(1f)
    val nx = f.pnx[i]
    val ny = f.pny[i]
    val nz = f.pnz[i]
    val fr = 1f - abs(nz)                       // 0 face-on … 1 edge-on

    // direction from this plate toward the sphere centre (where the pink pools)
    val tx = c0.x - cx
    val ty = c0.y - cy
    val tl = sqrt(tx * tx + ty * ty) + 0.001f
    val ux = tx / tl
    val uy = ty / tl

    // 1. body: clear in the middle, lit toward the edge
    drawPath(
        path = p,
        brush = Brush.radialGradient(
            0f to pal.deep.ga(0.10f * v),
            0.55f to pal.blue.ga(0.24f * v),
            0.86f to pal.blue.ga(0.40f * v),
            1f to pal.cyan.ga(0.50f * v),
            center = Offset(cx, cy),
            radius = r,
        ),
    )

    // 2. iridescent pink / violet patch on the inner side
    val shimmer = 0.78f + 0.22f * sin(tt * 1.1f + f.seed[i])
    val pinkK = glassClamp01(0.30f + 0.70f * (nx * 0.55f - ny * 0.50f + nz * 0.67f)) * shimmer * v
    drawPath(
        path = p,
        brush = Brush.radialGradient(
            0f to pal.pink.ga(0.40f * pinkK),
            0.55f to pal.violet.ga(0.22f * pinkK),
            1f to pal.violet.ga(0f),
            center = Offset(cx + ux * r * 0.40f, cy + uy * r * 0.40f),
            radius = r * 0.95f,
        ),
    )

    // 3. soft specular sheen from the upper left
    val sheen = glassClamp01(0.25f + 0.75f * (-nx * 0.50f + ny * 0.55f + nz * 0.67f)) * v
    drawPath(
        path = p,
        brush = Brush.radialGradient(
            0f to pal.pale.ga(0.32f * sheen),
            0.5f to pal.cyan.ga(0.12f * sheen),
            1f to pal.cyan.ga(0f),
            center = Offset(cx - r * 0.28f, cy - r * 0.32f),
            radius = r * 0.60f,
        ),
    )

    // 4. edge — no outline at all. The clearest (face-on) plates simply end in
    //    their own gradient; only an edge-on plate gets a wide, low-alpha bloom
    //    where light catches the glass, and the blur pass softens even that.
    val edgeK = ((fr - 0.42f) / 0.58f).coerceIn(0f, 1f)
    if (edgeK > 0.01f) {
        drawPath(
            path = p,
            color = pal.cyan.ga(0.13f * edgeK * v * g),
            style = Stroke(width = rad * 0.026f),
            blendMode = BlendMode.Plus,
        )
    }
}



private data class Direction(
    val angleDeg: Float,
    val label: String,
)

/** Sphere radius for a composition of width [w] — mirrors the layout maths in
 *  SphereComposition's Canvas, so the glass overlay layers land exactly on the
 *  shell the rest of the composition is built around. */
private fun sphereRadiusForWidth(w: Float): Float {
    val edgeGapPx = w * 0.08f
    val labelFontSize = w * 0.028f
    val labelHalfWidth = labelFontSize * 6f * 0.55f / 2f
    val tagSize = w * 0.028f
    val tagToLabelGap = w * 0.012f
    val labelCenterFromCenter = w / 2f - edgeGapPx - labelHalfWidth
    val tagR = labelCenterFromCenter - labelHalfWidth - tagSize / 2f - tagToLabelGap
    val dottedR = tagR - tagSize / 2f - w * 0.008f
    val ringR = dottedR - w * 0.012f
    val arrowBaseR = ringR - w * 0.045f
    return arrowBaseR - w * 0.012f
}


@Composable
private fun SphereComposition(
    modifier: Modifier = Modifier,
    arrowsHighlighted: Boolean = false,
    expandProgress: Float = 0f,
    expandedSide: Int = 0,
    selectedOrbit: Int = 13,
    selectedAmbience: Int = 13,
    onNumberClick: (Int, Boolean) -> Unit = { _, _ -> },
    glow: Float = 0f,
    sphereMix: Float = 0f,
    onQuickTap: () -> Unit = {},
) {
    val glass = remember { GlassField() }

    // Glass orb clock — starts at 0 every time the Effect page is opened, plays
    // the one-shot assemble + ignite, and then keeps ticking so the shell turns
    // slowly for as long as the page stays open. No burst, no loop, no restart.
    // Read inside the Canvas draw lambda, so this only invalidates drawing.
    val glassT = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        var t = 0f
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) t += ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                glassT.floatValue = t
            }
        }
    }

    // Gold arrows sweep to the selected number when the user picks one.
    val orbitArrow by androidx.compose.animation.core.animateFloatAsState(
        targetValue = selectedOrbit.toFloat(),
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 420,
            easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ),
        label = "orbitArrow",
    )
    val ambienceArrow by androidx.compose.animation.core.animateFloatAsState(
        targetValue = selectedAmbience.toFloat(),
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 420,
            easing = androidx.compose.animation.core.FastOutSlowInEasing,
        ),
        label = "ambienceArrow",
    )

    // OLD look: 8 tag icons at compass positions + LEFT/RIGHT/UP/DOWN text labels.
    // Shown when expandProgress = 0 (default). Cross-fades to the new 1-25/2-24
    // structure as expandProgress → 1.
    val oldTagDirs = remember {
        listOf(
            Direction(0f,   "Plate"),
            Direction(45f,  "Hall"),
            Direction(90f,  "None"),
            Direction(135f, "Chamber"),
            Direction(180f, "Spring"),
            Direction(225f, "Room"),
            Direction(270f, "Stadium"),
            Direction(315f, "Cathedral"),
        )
    }

    val tagPainter = painterResource(R.drawable.ic_effect_tag)

    Box(
        modifier = modifier.pointerInput(expandProgress > 0.5f) {
            if (expandProgress > 0.5f) return@pointerInput
            detectTapGestures(
                onPress = { offset ->
                    // Only the sphere body reacts. While the number ring is open
                    // its own tap layer handles the taps instead.
                    val w = size.width.toFloat()
                    val dx = offset.x - w / 2f
                    val dy = offset.y - (w / 2f - w * 0.012f)
                    val sphereR = w * 0.2317f
                    if (dx * dx + dy * dy <= sphereR * sphereR) {
                        // Toggles on touch, not on release — holding makes no
                        // difference, it only lets you watch the colour fade.
                        onQuickTap()
                    }
                    tryAwaitRelease()
                },
            )
        },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
        // Whole-composition transform: everything (sphere, rings, dotted circle,
        // arrows, tags, numbers, labels) draws compK× bigger around the centre,
        // nudged up by compLift. The tap layers below mirror this transform
        // exactly, so taps keep landing on the drawn numbers.
        val compK = 1.10f
        val compLift = size.width * COMP_LIFT_FRAC
        scale(scaleX = compK, scaleY = compK, pivot = Offset(size.width / 2f, size.width / 2f)) {
        translate(left = 0f, top = -compLift) {
        // Universal Layout Law #7: sizes are fractions of screen dimensions.
        // User said "make the whole composition smaller" — so we widen the edge
        // gap from 1.11% (4dp) to 8% of screen width. Everything (rings, arrows,
        // tags, labels) scales inward proportionally.
        val edgeGapFrac = 0.08f
        val edgeGapPx = size.width * edgeGapFrac

        // Text size — measured once to size the composition around it.
        // Increased from 0.024 to 0.028 for better readability.
        val labelFontSize = size.width * 0.028f
        // Approximate width of "Spring"/"Plate" — 5-6 chars × ~0.55 × fontSize.
        val labelHalfWidth = labelFontSize * 6f * 0.55f / 2f

        // Geometry, driven by width so rings fill edge-to-edge:
        //   outermost extent (LEFT/RIGHT label outer edge) = width/2 - edgeGapPx
        //   label center = outer edge - labelHalfWidth
        //   tag center  = label center - tagSize/2 - small gap
        //   dotted ring = tag center - tagSize/2 - gap
        //   thin ring   = dotted ring - gap
        //   sphere      = thin ring - arrow - gap
        val tagSize = size.width * 0.028f
        // For LEFT/RIGHT: outer edge of label sits at edgeGapPx from screen edge.
        // The tag is positioned so its outer edge sits at label_inner_edge - gap,
        // where label_inner_edge = labelCenterFromCenter - labelHalfWidth.
        // Previously I subtracted only tagSize/2 + 0.008w, forgetting the
        // labelHalfWidth subtraction — so the tag landed ON the label, not beside it.
        val tagToLabelGap = size.width * 0.012f
        val labelCenterFromCenter = size.width / 2f - edgeGapPx - labelHalfWidth
        val tagR = labelCenterFromCenter - labelHalfWidth - tagSize / 2f - tagToLabelGap
        val dottedR = tagR - tagSize / 2f - size.width * 0.008f
        val ringR = dottedR - size.width * 0.012f
        val arrowBaseR = ringR - size.width * 0.045f
        val arrowH = size.width * 0.024f
        val arrowW = size.width * 0.030f
        // Sphere sits inside the arrows. Slightly bigger than before, but the
        // rings, arrows, tags, numbers and labels keep their exact positions.
        val sphereR = arrowBaseR - size.width * 0.012f

        val cx = size.width / 2f
        // Vertical center sits at half of width so rings are perfectly circular.
        // Composition is top-anchored in its container, so rings render near the top.
        val cy = size.width / 2f
        // Sphere centre: concentric with the rings — the whole-composition
        // transform handles the size and the upward nudge.
        val sphereCy = cy

        val thinStroke = size.width * 0.0028f
        val thickStroke = size.width * 0.0080f

        // ── Dotted circle (80 dots) ──
        // Only the colour is new: each dot takes its tone from one X -> Y -> X
        // sweep around the ring, so the dotted circle itself is the gradient.
        // Alpha stays at the old 0.55.
        val dotCount = 80
        val dotR = size.width * 0.0035f
        for (i in 0 until dotCount) {
            val a = (2.0 * Math.PI * i / dotCount).toFloat()
            val dx = cx + dottedR * cos(a)
            val dy = cy + dottedR * sin(a)
            val k = i.toFloat() / dotCount
            val wave = if (k <= 0.5f) k * 2f else (1f - k) * 2f
            drawCircle(
                color = androidx.compose.ui.graphics.lerp(
                    LumenPalette.Mint,
                    LumenPalette.Ice,
                    wave,
                ).copy(alpha = 0.55f),
                radius = dotR,
                center = Offset(dx, dy),
            )
        }

        // ── Thin full circle ──
        drawCircle(
            color = Cream.copy(alpha = 0.30f),
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = thinStroke),
        )

        // ── Thick arc segments at the 4 arrow directions ──
        val arcSweepDeg = 50f
        val halfSweep = arcSweepDeg / 2f
        val arcCenterCompass = floatArrayOf(0f, 90f, 180f, 270f)
        val arcSize = Size(ringR * 2, ringR * 2)
        val arcTopLeft = Offset(cx - ringR, cy - ringR)
        for (compass in arcCenterCompass) {
            val canvasAngle = (360f - compass - halfSweep).mod(360f)
            drawArc(
                color = Cream.copy(alpha = 0.90f),
                startAngle = canvasAngle,
                sweepAngle = arcSweepDeg,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = thickStroke, cap = StrokeCap.Round),
            )
        }

        // ── Four arrows ──
        // The two gold arrows (orbit = upper half, ambience = lower half) point
        // at the SELECTED number, not at 13. The two white arrows always sit on
        // the bisectors of the two gaps between the golds: that keeps them
        // exactly 180° apart and makes the gold → white gap identical on both
        // sides of every gold arrow, so the cross stays balanced even when the
        // two golds are not opposite each other.
        val goldColor = Color(0xFFD4A03A)
        val whiteArrowColor = Cream.copy(alpha = 0.95f)
        val topBottomColor = if (arrowsHighlighted) goldColor else whiteArrowColor

        // Number n on the upper arc lives at π + (n−1)·π/24; on the lower arc at
        // π − (n−1)·π/24. Blended by expandProgress so the collapsed (tag) look
        // keeps the classic compass cross.
        val expandK = expandProgress.coerceIn(0f, 1f)
        val orbitN = 13f + (orbitArrow - 13f) * expandK
        val ambienceN = 13f + (ambienceArrow - 13f) * expandK
        val orbitAngle = Math.PI.toFloat() * 1.5f + (orbitN - 13f) * (Math.PI.toFloat() / 24f)
        val ambienceAngle = Math.PI.toFloat() * 0.5f - (ambienceN - 13f) * (Math.PI.toFloat() / 24f)

        // Bisector of the two golds (in the short direction), and its opposite.
        var gap = ambienceAngle - orbitAngle
        while (gap > Math.PI.toFloat()) gap -= 2f * Math.PI.toFloat()
        while (gap < -Math.PI.toFloat()) gap += 2f * Math.PI.toFloat()
        val whiteAngleA = orbitAngle + gap / 2f
        val whiteAngleB = whiteAngleA + Math.PI.toFloat()

        fun outwardArrow(angle: Float, color: Color) {
            val ca = cos(angle)
            val sa = sin(angle)
            val nx = -sa
            val ny = ca
            val bx = cx + ca * arrowBaseR
            val by = cy + sa * arrowBaseR
            drawPath(
                path = Path().apply {
                    moveTo(cx + ca * (arrowBaseR + arrowH), cy + sa * (arrowBaseR + arrowH))
                    lineTo(bx + nx * (arrowW / 2f), by + ny * (arrowW / 2f))
                    lineTo(bx - nx * (arrowW / 2f), by - ny * (arrowW / 2f))
                    close()
                },
                color = color,
            )
        }
        outwardArrow(orbitAngle, topBottomColor)
        outwardArrow(ambienceAngle, topBottomColor)
        outwardArrow(whiteAngleA, whiteArrowColor)
        outwardArrow(whiteAngleB, whiteArrowColor)

        // ── Tags + labels: cross-fade between OLD look (8 tags + LEFT/RIGHT/UP/DOWN)
        // and NEW look (80 small tags + 1-25 top + 2-24 bottom) based on expandProgress.
        // 0 = old look fully visible, 1 = new look fully visible, 0.5 = both at 50% alpha.
        // Cool fade-in rotation transition when user taps Orbit Speed / Spatial Ambience.
        val smallTagSize = size.width * 0.018f
        val numberFontSize = size.width * 0.028f
        val numberDistance = smallTagSize / 2f + size.width * 0.030f
        // Sunset palette: EA6113 (deepest) → F88F22 → FBB931 → FFE3B3 (lightest)
        // 13 = deepest, gradually lighter outward.
        val creamArgb = android.graphics.Color.argb(245, 245, 240, 230)
        val palette = intArrayOf(
            0xFFEA6113.toInt(),  // distance 0 (num=13) — deepest
            0xFFF88F22.toInt(),  // distance 1 (num=12,14)
            0xFFFBB931.toInt(),  // distance 2 (num=11,15)
            0xFFFFE3B3.toInt(),  // distance 3 (num=10,16)
            0xFFFFE3B3.toInt(),  // distance 4+ (lighter, will fade alpha)
        )

        // Returns the ARGB color for a number given which side is active.
        // The SELECTED value (selectedOrbit or selectedAmbience) is the center of the
        // sunset gradient — not always 13. User can click any number to re-center.
        fun numColor(num: Int, isActiveSide: Boolean, alpha: Float, selectedValue: Int): Int {
            if (!isActiveSide) {
                return android.graphics.Color.argb((70 * alpha).toInt(), 245, 240, 230)
            }
            val dist = kotlin.math.abs(num - selectedValue)
            val baseColor = palette[dist.coerceIn(0, palette.lastIndex)]
            val baseAlpha = when {
                dist == 0 -> 255
                dist <= 3 -> 245
                dist <= 6 -> 200
                dist <= 9 -> 150
                else -> 100
            }
            return android.graphics.Color.argb(
                (baseAlpha * alpha).toInt(),
                android.graphics.Color.red(baseColor),
                android.graphics.Color.green(baseColor),
                android.graphics.Color.blue(baseColor),
            )
        }
        val numberPaint = android.graphics.Paint().apply {
            color = creamArgb
            this.textSize = numberFontSize
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
        }

        // ════════════════════════════════════════════════════════════════════
        // OLD LOOK: 8 tag icons + LEFT/RIGHT/UP/DOWN text labels
        // ════════════════════════════════════════════════════════════════════
        // Alpha = (1 - expandProgress). Fades out as the new structure fades in.
        // Sequential cross-fade: old fades out during 0→0.5, new fades in during 0.5→1.
        // This prevents the visual "breaking" where both old+new are visible at the
        // same time during the transition.
        val oldAlpha = ((0.5f - expandProgress) / 0.5f).coerceIn(0f, 1f)
        if (oldAlpha > 0.01f) {
            val oldTagSize = size.width * 0.028f
            val oldTagAlpha = oldAlpha * 0.92f
            for (dir in oldTagDirs) {
                val angleRad = Math.toRadians(dir.angleDeg.toDouble()).toFloat()
                val tx = cx + tagR * cos(angleRad)
                val ty = cy - tagR * sin(angleRad)
                val rotationDeg = -dir.angleDeg
                rotate(degrees = rotationDeg, pivot = Offset(tx, ty)) {
                    translate(left = tx - oldTagSize / 2f, top = ty - oldTagSize / 2f) {
                        with(tagPainter) {
                            draw(size = Size(oldTagSize, oldTagSize), colorFilter = null, alpha = oldTagAlpha)
                        }
                    }
                }
            }

            // Old direction labels (LEFT/RIGHT/UP/DOWN)
            val oldLabelFontSize = size.width * 0.028f
            val oldPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.argb((245 * oldAlpha).toInt(), 245, 240, 230)
                this.textSize = oldLabelFontSize
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                textAlign = android.graphics.Paint.Align.CENTER
            }
            for (dir in oldTagDirs) {
                if (dir.label.isEmpty()) continue
                val angleRad = Math.toRadians(dir.angleDeg.toDouble()).toFloat()
                // Spring/Plate are at compass 180/0 (LEFT/RIGHT). They need to sit
                // outside the tag icons with enough gap for 5-6 char words.
                // Use the same labelCenterFromCenter which accounts for labelHalfWidth.
                val distFromCenter = when (dir.angleDeg) {
                    0f, 180f -> labelCenterFromCenter
                    else -> tagR + oldTagSize / 2f + size.width * 0.020f
                }
                val lx = cx + distFromCenter * cos(angleRad)
                val ly = cy - distFromCenter * sin(angleRad)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(dir.label, lx, ly + oldPaint.textSize / 3f, oldPaint)
                }
            }
        }

        // ════════════════════════════════════════════════════════════════════
        // NEW LOOK: 80 small tag icons + 25 top numbers + 23 bottom numbers
        // ════════════════════════════════════════════════════════════════════
        // Alpha = expandProgress. Fades in as the old look fades out.
        val newAlpha = ((expandProgress - 0.5f) / 0.5f).coerceIn(0f, 1f)
        if (newAlpha > 0.01f) {
            val newTagAlpha = newAlpha * 0.85f
            // 80 small tag icons — one per dot
            for (i in 0 until dotCount) {
                val screenAngleRad = (2.0 * Math.PI * i / dotCount).toFloat()
                val compassDeg = (-Math.toDegrees(screenAngleRad.toDouble())).toFloat().mod(360f)
                val tx = cx + dottedR * cos(screenAngleRad)
                val ty = cy + dottedR * sin(screenAngleRad)
                rotate(degrees = -compassDeg, pivot = Offset(tx, ty)) {
                    translate(left = tx - smallTagSize / 2f, top = ty - smallTagSize / 2f) {
                        with(tagPainter) {
                            draw(size = Size(smallTagSize, smallTagSize), colorFilter = null, alpha = newTagAlpha)
                        }
                    }
                }
            }

            // Top: 25 numbers from LEFT (π) through UP (3π/2) to RIGHT (2π)
            val topCount = 25
            val topIsActive = expandedSide == 1
            for (k in 0 until topCount) {
                val num = (k + 1)
                val angleRad = Math.PI.toFloat() + (k.toFloat() * Math.PI.toFloat() / (topCount - 1).toFloat())
                val labelR = dottedR + numberDistance
                val lx = cx + labelR * cos(angleRad)
                val ly = cy + labelR * sin(angleRad)
                numberPaint.color = numColor(num, topIsActive, newAlpha, selectedOrbit)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(num.toString(), lx, ly + numberPaint.textSize / 3f, numberPaint)
                }
            }

            // Bottom: 23 numbers (2 to 24)
            val bottomCount = 23
            val bottomIsActive = expandedSide == 2
            for (k in 0 until bottomCount) {
                val num = (k + 2)
                val angleRad = Math.PI.toFloat() - ((k + 1).toFloat() * Math.PI.toFloat() / 24f)
                val labelR = dottedR + numberDistance
                val lx = cx + labelR * cos(angleRad)
                val ly = cy + labelR * sin(angleRad)
                numberPaint.color = numColor(num, bottomIsActive, newAlpha, selectedAmbience)
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(num.toString(), lx, ly + numberPaint.textSize / 3f, numberPaint)
                }
            }
        }

        }
        }
        }

        // ── Glass Bubble layers ─────────────────────────────────────────────
        // Drawn as two stacked layers so the glass is actually blurred instead
        // of faked with gradients:
        //   • interior — far plates + igniting core, softened by a real GPU
        //                RenderEffect blur (API 31+; sharp below that)
        //   • front    — near plates + rim highlights, crisp, on top
        // Both passes run the same maths, so every outline lands exactly where
        // the single-canvas version drew it.
        run {
            val density = LocalDensity.current
            val glassBlur = remember(density) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val px = with(density) { GLASS_BLUR_DP.dp.toPx() }
                    BlurEffect(px, px, TileMode.Decal)
                } else null
            }
            // The blurred layer only covers the orb (0.64 × the composition
            // width), not the whole page — a full-screen RenderEffect blur every
            // frame is far too expensive for a phone.
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val wDp = maxWidth
                val orbSide = wDp * 0.64f
                Box(
                    modifier = Modifier
                        .offset(x = wDp * 0.18f, y = wDp * 0.168f)
                        .size(orbSide)
                        .graphicsLayer { renderEffect = glassBlur },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Composition width, recovered from the sub-layer size.
                        val w = size.width / 0.64f
                        val compK = 1.10f
                        val compLift = w * COMP_LIFT_FRAC
                        translate(left = -w * 0.18f, top = -w * 0.168f) {
                            scale(scaleX = compK, scaleY = compK, pivot = Offset(w / 2f, w / 2f)) {
                                translate(left = 0f, top = -compLift) {
                                    drawGlassShell(
                                        f = glass,
                                        baseX = w / 2f,
                                        baseY = w / 2f,
                                        rad = sphereRadiusForWidth(w) * 0.93f,
                                        t = glassT.floatValue,
                                        glow = glow,
                                        mix = sphereMix,
                                        pass = GLASS_PASS_BACK,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val compK = 1.10f
                val compLift = w * COMP_LIFT_FRAC
                scale(scaleX = compK, scaleY = compK, pivot = Offset(w / 2f, w / 2f)) {
                    translate(left = 0f, top = -compLift) {
                        drawGlassShell(
                            f = glass,
                            baseX = w / 2f,
                            baseY = w / 2f,
                            rad = sphereRadiusForWidth(w) * 0.93f,
                            t = glassT.floatValue,
                            glow = glow,
                            mix = sphereMix,
                            pass = GLASS_PASS_FRONT,
                        )
                    }
                }
            }
        }

        // Tap overlay for clicking on numbers
        if (expandProgress > 0.5f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(expandedSide) {
                        detectTapGestures { offset: Offset ->
                            val w = size.width.toFloat()
                            val edgeGapPx = w * 0.08f
                            val labelFontSize = w * 0.028f
                            val labelHalfWidth = labelFontSize * 6f * 0.55f / 2f
                            val tagToLabelGap = w * 0.012f
                            val labelCenterFromCenter = w / 2f - edgeGapPx - labelHalfWidth
                            val tagSize = w * 0.028f
                            val tagR = labelCenterFromCenter - labelHalfWidth - tagSize / 2f - tagToLabelGap
                            val dottedR = tagR - tagSize / 2f - w * 0.008f
                            val smallTagSize = w * 0.018f
                            val numberDistance = smallTagSize / 2f + w * 0.030f
                            val cx = w / 2f
                            val cy = w / 2f
                            val labelR = dottedR + numberDistance
                            val tapR = w * 0.044f
                            for (k in 0 until 25) {
                                val num = k + 1
                                val angleRad = Math.PI.toFloat() + (k.toFloat() * Math.PI.toFloat() / 24f)
                                val bx = cx + labelR * cos(angleRad)
                                val by = cy + labelR * sin(angleRad)
                                // Mirror the canvas transform (scale 1.10 about
                                // the centre, lifted 0.012w).
                                val lx = cx + (bx - cx) * 1.10f
                                val ly = cy + (by - cy) * 1.10f - w * COMP_LIFT_FRAC
                                if ((offset.x - lx) * (offset.x - lx) + (offset.y - ly) * (offset.y - ly) < tapR * tapR) {
                                    onNumberClick(num, true)
                                    return@detectTapGestures
                                }
                            }
                            for (k in 0 until 23) {
                                val num = k + 2
                                val angleRad = Math.PI.toFloat() - ((k + 1).toFloat() * Math.PI.toFloat() / 24f)
                                val bx = cx + labelR * cos(angleRad)
                                val by = cy + labelR * sin(angleRad)
                                // Mirror the canvas transform (scale 1.10 about
                                // the centre, lifted 0.012w).
                                val lx = cx + (bx - cx) * 1.10f
                                val ly = cy + (by - cy) * 1.10f - w * COMP_LIFT_FRAC
                                if ((offset.x - lx) * (offset.x - lx) + (offset.y - ly) * (offset.y - ly) < tapR * tapR) {
                                    onNumberClick(num, false)
                                    return@detectTapGestures
                                }
                            }
                        }
                    },
            )
        }
    }
}
