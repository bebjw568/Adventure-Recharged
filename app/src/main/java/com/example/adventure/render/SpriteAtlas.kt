package com.example.adventure.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.adventure.types.BatEntity
import com.example.adventure.types.DecoyCubeEntity
import com.example.adventure.types.EnemyEntity
import com.example.adventure.types.EnemyState
import com.example.adventure.types.EnemyType
import com.example.adventure.types.PlayerState
import com.example.adventure.types.PowerUpEntity
import com.example.adventure.types.PowerUpType
import com.example.adventure.types.RelicEntity
import com.example.adventure.types.RelicType
import com.example.adventure.types.Vec2
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Richly illustrated, bold-lined 2D arcade-fantasy procedural vector sprite atlas
 * inspired by Berzerk: Recharged and Gravitar: Recharged — plus authentic blocky
 * 1980 Atari 2600 sprite variants when the Classic CRT Filter is toggled on.
 */
object SpriteAtlas {
    private val InkOutline = Color(0xFF090B10)
    private val GoldBright = Color(0xFFFFDF73)
    private val GoldMid = Color(0xFFF6B73C)
    private val GoldShadow = Color(0xFFA86A14)
    private val SteelLight = Color(0xFF8EA1B8)
    private val SteelDark = Color(0xFF394659)
    private val CrimsonCape = Color(0xFFD62839)
    private val CrimsonCapeDark = Color(0xFF8A1222)
    private val NeonCyan = Color(0xFF3CE8FF)
    private val NeonViolet = Color(0xFFB46BFF)

    // -------------------------------------------------------------------------
    // THE HERO: Stylized armored knight with beveled gold square-visored helmet,
    // flowing crimson cape with trail physics, and animated walk/dash lean.
    // -------------------------------------------------------------------------
    fun DrawScope.drawHero(
        player: PlayerState,
        capeTrail: List<Vec2>,
        hasChalice: Boolean,
        dualHoldActive: Boolean,
        animTime: Float,
        classic2600Mode: Boolean,
        isPlayerTwoCyan: Boolean = false,
    ) {
        val center = Offset(player.pos.x, player.pos.y)
        val blink = if (player.invulnTimer > 0f && ((animTime * 22f).toInt() % 2 == 0)) 0.45f else 1f
        val helmBright = if (isPlayerTwoCyan) Color(0xFF8BF5FF) else GoldBright
        val helmMid = if (isPlayerTwoCyan) Color(0xFF1EC8F5) else GoldMid
        val helmShadow = if (isPlayerTwoCyan) Color(0xFF0A6699) else GoldShadow
        val visorGlow = if (isPlayerTwoCyan) GoldBright else NeonCyan

        if (classic2600Mode) {
            // Iconic 1980 Atari 2600 blocky square Hero (Gold for P1, Cyan for P2)!
            if (hasChalice) {
                val rainbow = rainbowColor(animTime)
                drawRect(
                    color = rainbow.copy(alpha = 0.45f),
                    topLeft = Offset(center.x - 16f, center.y - 16f),
                    size = Size(32f, 32f),
                )
            }
            drawRect(
                color = helmBright.copy(alpha = blink),
                topLeft = Offset(center.x - 11f, center.y - 11f),
                size = Size(22f, 22f),
            )
            return
        }

        // Enchanted Chalice pulsing rainbow aura
        if (hasChalice) {
            val rainbow = rainbowColor(animTime)
            val pulseR = player.radius + 16f + sin(animTime * 7f) * 5f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(rainbow.copy(alpha = 0.38f), Color.Transparent),
                    center = center,
                    radius = pulseR + 16f,
                ),
                radius = pulseR + 16f,
                center = center,
            )
            drawCircle(
                color = rainbow.copy(alpha = 0.78f),
                radius = pulseR,
                center = center,
                style = Stroke(width = 3.2f),
            )
        }

        // Dual-Hold luminous orbit ring
        if (dualHoldActive) {
            drawCircle(
                color = helmBright.copy(alpha = 0.48f),
                radius = player.radius + 12f,
                center = center,
                style = Stroke(width = 2.2f),
            )
        }

        // Dash & Parry Dash glowing afterimages
        for (ghost in player.dashGhosts) {
            drawRoundRect(
                color = (if (isPlayerTwoCyan) Color(0xFF8BF5FF) else NeonCyan).copy(alpha = ghost.alpha * 0.42f),
                topLeft = Offset(ghost.pos.x - 13f, ghost.pos.y - 13f),
                size = Size(26f, 26f),
                cornerRadius = CornerRadius(5f, 5f),
            )
        }

        // Parry / Sword Parry Dash arc burst
        if (player.parryTimer > 0f || player.parryDashTimer > 0f) {
            val angleDeg = (atan2(player.facing.y, player.facing.x) * 180f / PI.toFloat())
            val isSwordDash = player.parryDashTimer > 0f
            val arcAlpha = if (isSwordDash) 0.96f else (player.parryTimer / 0.24f).coerceIn(0f, 1f)
            val arcR = if (isSwordDash) 54f else 44f
            drawArc(
                color = (if (isSwordDash) Color.White else NeonCyan).copy(alpha = arcAlpha),
                startAngle = angleDeg - 60f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(player.pos.x - arcR, player.pos.y - arcR),
                size = Size(arcR * 2f, arcR * 2f),
                style = Stroke(width = if (isSwordDash) 9f else 6f, cap = StrokeCap.Round),
            )
        }

        // Ground shadow
        drawOval(
            color = Color(0x88000000),
            topLeft = Offset(center.x - 17f, center.y + 8f),
            size = Size(34f, 13f),
        )

        // Flowing Cape with trail physics (Crimson for P1, Sapphire for P2)
        drawCrimsonCapeTrail(player, capeTrail, animTime, blink, isPlayerTwoCyan)

        val speed = player.vel.length()
        val walkBob = if (speed > 20f) sin(animTime * 15f) * 2.4f else sin(animTime * 3.2f) * 0.9f
        val dashStretch = if (player.dashTimer > 0f || player.parryDashTimer > 0f) 1.24f else 1f
        val dashSquash = if (player.dashTimer > 0f || player.parryDashTimer > 0f) 0.84f else 1f
        val facingDeg = (atan2(player.facing.y, player.facing.x) * 180f / PI.toFloat()) + 90f

        withTransform({
            translate(0f, walkBob)
            rotate(degrees = facingDeg, pivot = center)
            scale(scaleX = dashSquash, scaleY = dashStretch, pivot = center)
        }) {
            val cx = center.x
            val cy = center.y

            // Armored steel pauldrons (left & right shoulders) with bold dark ink outlines
            drawCircle(color = SteelDark.copy(alpha = blink), radius = 8.5f, center = Offset(cx - 12f, cy + 3f))
            drawCircle(color = SteelLight.copy(alpha = blink), radius = 5.5f, center = Offset(cx - 13f, cy + 1f))
            drawCircle(color = InkOutline, radius = 8.5f, center = Offset(cx - 12f, cy + 3f), style = Stroke(width = 2.8f))

            drawCircle(color = SteelDark.copy(alpha = blink), radius = 8.5f, center = Offset(cx + 12f, cy + 3f))
            drawCircle(color = SteelLight.copy(alpha = blink), radius = 5.5f, center = Offset(cx + 13f, cy + 1f))
            drawCircle(color = InkOutline, radius = 8.5f, center = Offset(cx + 12f, cy + 3f), style = Stroke(width = 2.8f))

            // Armored torso chestplate
            drawRoundRect(
                color = SteelDark.copy(alpha = blink),
                topLeft = Offset(cx - 11f, cy - 4f),
                size = Size(22f, 16f),
                cornerRadius = CornerRadius(5f, 5f),
            )
            drawRoundRect(
                color = InkOutline,
                topLeft = Offset(cx - 11f, cy - 4f),
                size = Size(22f, 16f),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(width = 2.8f),
            )

            // Iconic Recharged Beveled Square-Visored Helmet (Gold P1 / Cyan P2)
            val helmSize = 21f
            val helmLeft = cx - helmSize * 0.5f
            val helmTop = cy - helmSize * 0.5f - 2f

            // Subtle helmet aura glow
            drawRoundRect(
                color = helmBright.copy(alpha = 0.28f * blink),
                topLeft = Offset(helmLeft - 3f, helmTop - 3f),
                size = Size(helmSize + 6f, helmSize + 6f),
                cornerRadius = CornerRadius(6f, 6f),
            )
            // Helmet base bevel
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(helmBright.copy(alpha = blink), helmMid.copy(alpha = blink), helmShadow.copy(alpha = blink)),
                    start = Offset(helmLeft, helmTop),
                    end = Offset(helmLeft + helmSize, helmTop + helmSize),
                ),
                topLeft = Offset(helmLeft, helmTop),
                size = Size(helmSize, helmSize),
                cornerRadius = CornerRadius(4f, 4f),
            )
            // Top-left bright specular bevel edge
            drawLine(
                color = Color.White.copy(alpha = 0.85f * blink),
                start = Offset(helmLeft + 3f, helmTop + 2.5f),
                end = Offset(helmLeft + helmSize - 3f, helmTop + 2.5f),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round,
            )
            // Bold dark ink helmet outline
            drawRoundRect(
                color = InkOutline,
                topLeft = Offset(helmLeft, helmTop),
                size = Size(helmSize, helmSize),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 3.2f),
            )

            // Luminous square-knight visor slit facing forward
            drawRoundRect(
                color = InkOutline,
                topLeft = Offset(cx - 7.5f, helmTop + 3.5f),
                size = Size(15f, 5.5f),
                cornerRadius = CornerRadius(2f, 2f),
            )
            drawLine(
                color = visorGlow.copy(alpha = blink),
                start = Offset(cx - 5.5f, helmTop + 6.2f),
                end = Offset(cx + 5.5f, helmTop + 6.2f),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round,
            )
        }
    }

    private fun DrawScope.drawCrimsonCapeTrail(
        player: PlayerState,
        capeTrail: List<Vec2>,
        animTime: Float,
        alpha: Float,
        isPlayerTwoCyan: Boolean = false,
    ) {
        val anchor = player.pos - player.facing.normalized() * 6f
        val tailEnd = if (capeTrail.size >= 2) {
            capeTrail.last()
        } else {
            player.pos - player.facing.normalized() * 24f
        }
        val mid = if (capeTrail.size >= 2) capeTrail[capeTrail.size / 2] else (anchor + tailEnd) * 0.5f

        val dir = (tailEnd - anchor).let { if (it.length() > 1f) it.normalized() else player.facing.normalized() * -1f }
        val perp = Vec2(-dir.y, dir.x)
        val flutter = sin(animTime * 11f) * 4.5f

        val shoulderL = anchor + perp * 9.5f
        val shoulderR = anchor - perp * 9.5f
        val tipL = tailEnd + perp * (13.5f + flutter)
        val tipR = tailEnd - perp * (13.5f - flutter)
        val tipCenter = tailEnd + dir * 5f + perp * (flutter * 0.6f)

        val capePath = Path().apply {
            moveTo(shoulderL.x, shoulderL.y)
            quadraticTo(mid.x + perp.x * 11f, mid.y + perp.y * 11f, tipL.x, tipL.y)
            lineTo(tipCenter.x, tipCenter.y)
            lineTo(tipR.x, tipR.y)
            quadraticTo(mid.x - perp.x * 11f, mid.y - perp.y * 11f, shoulderR.x, shoulderR.y)
            close()
        }

        val capeLight = if (isPlayerTwoCyan) Color(0xFF1A8FE3) else CrimsonCape
        val capeDark = if (isPlayerTwoCyan) Color(0xFF0C3C78) else CrimsonCapeDark

        drawPath(
            path = capePath,
            brush = Brush.linearGradient(
                colors = listOf(capeLight.copy(alpha = alpha), capeDark.copy(alpha = alpha)),
                start = Offset(anchor.x, anchor.y),
                end = Offset(tipCenter.x, tipCenter.y),
            ),
        )
        drawPath(
            path = capePath,
            color = InkOutline.copy(alpha = alpha),
            style = Stroke(width = 2.6f, join = StrokeJoin.Round),
        )
    }

    // -------------------------------------------------------------------------
    // THE DRAGONS (Yorgle, Grundle, Rhindle): Articulated winged 2D dragons
    // with bold-lined scales, flapping wings, smoking nostrils, & white WINDUP jaw flash.
    // -------------------------------------------------------------------------
    fun DrawScope.drawDragon(
        enemy: EnemyEntity,
        animTime: Float,
        classic2600Mode: Boolean,
    ) {
        val (primary, highlight, wingMembrane, eyeColor) = when (enemy.type) {
            EnemyType.YORGLE_DRAGON -> listOf(Color(0xFFF4B942), Color(0xFFFFE58A), Color(0xFFB86B11), Color(0xFFFFF8D6))
            EnemyType.GRUNDLE_DRAGON -> listOf(Color(0xFF32D583), Color(0xFF9DF7C8), Color(0xFF156E44), Color(0xFFE0FFF0))
            EnemyType.RHINDLE_DRAGON -> listOf(Color(0xFFFF4668), Color(0xFFFF9EB0), Color(0xFF8F122F), Color(0xFFFFF0F3))
        }

        if (classic2600Mode) {
            val cx = enemy.pos.x
            val cy = enemy.pos.y
            val c = if (enemy.state == EnemyState.WINDUP) Color.White else primary
            if (enemy.state == EnemyState.DEFEATED) {
                drawRect(c.copy(alpha = 0.5f), Offset(cx - 20f, cy - 8f), Size(40f, 16f))
            } else {
                // Iconic blocky Atari duck-dragon pixel silhouette
                drawRect(c, Offset(cx - 10f, cy - 22f), Size(20f, 12f)) // Head
                drawRect(c, Offset(cx - 6f, cy - 10f), Size(12f, 12f))  // Neck
                drawRect(c, Offset(cx - 16f, cy + 2f), Size(32f, 16f))  // Body
                drawRect(c, Offset(cx - 14f, cy + 18f), Size(8f, 6f))   // Foot L
                drawRect(c, Offset(cx + 6f, cy + 18f), Size(8f, 6f))    // Foot R
            }
            return
        }

        if (enemy.state == EnemyState.DEFEATED) {
            // Slain bold-lined curled dragon husk
            val center = Offset(enemy.pos.x, enemy.pos.y)
            drawCircle(color = primary.copy(alpha = 0.22f), radius = enemy.radius * 0.78f, center = center)
            drawCircle(color = InkOutline.copy(alpha = 0.65f), radius = enemy.radius * 0.78f, center = center, style = Stroke(width = 3f))
            drawLine(Color(0x88FFFFFF), Offset(center.x - 9f, center.y - 9f), Offset(center.x + 9f, center.y + 9f), 3f, StrokeCap.Round)
            drawLine(Color(0x88FFFFFF), Offset(center.x + 9f, center.y - 9f), Offset(center.x - 9f, center.y + 9f), 3f, StrokeCap.Round)
            return
        }

        val isWindup = enemy.state == EnemyState.WINDUP
        val isChomp = enemy.state == EnemyState.CHOMP
        val stunnedFlash = enemy.state == EnemyState.STUNNED && ((animTime * 20f).toInt() % 2 == 0)
        val bodyFill = if (stunnedFlash) Color.White else primary
        val angleDeg = (atan2(enemy.facing.y, enemy.facing.x) * 180f / PI.toFloat()) + 90f
        val wingFlap = sin(enemy.wingPhase) * 12f
        val tailWag = sin(animTime * 7f + enemy.pos.x * 0.02f) * 8f
        val cx = enemy.pos.x
        val cy = enemy.pos.y
        val r = enemy.radius

        // Stark white telegraph ring during 0.35s WINDUP
        if (isWindup) {
            val pulse = 0.7f + 0.3f * sin(animTime * 32f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.45f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r + 24f,
                ),
                radius = r + 24f,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f * pulse),
                radius = r + 14f,
                center = Offset(cx, cy),
                style = Stroke(width = 3.5f),
            )
        }

        // Ground shadow
        drawOval(
            color = Color(0x70000000),
            topLeft = Offset(cx - r * 1.15f, cy + r * 0.45f),
            size = Size(r * 2.3f, r * 0.72f),
        )

        withTransform({
            rotate(degrees = angleDeg, pivot = Offset(cx, cy))
        }) {
            // Articulated curling dragon tail with arrow spade tip
            val tailPath = Path().apply {
                moveTo(cx - 5f, cy + r * 0.55f)
                quadraticTo(cx + tailWag, cy + r * 1.15f, cx + tailWag * 1.4f, cy + r * 1.65f)
                quadraticTo(cx + tailWag - 4f, cy + r * 1.15f, cx + 5f, cy + r * 0.55f)
                close()
            }
            drawPath(tailPath, color = wingMembrane)
            drawPath(tailPath, color = InkOutline, style = Stroke(width = 2.8f, join = StrokeJoin.Round))

            // Sweeping ribbed flapping wings with bold ink outlines
            val leftWing = Path().apply {
                moveTo(cx - 7f, cy - 2f)
                lineTo(cx - r * 1.85f, cy - 12f + wingFlap)
                lineTo(cx - r * 1.50f, cy + 4f + wingFlap * 0.7f)
                lineTo(cx - r * 1.15f, cy + 16f + wingFlap * 0.4f)
                lineTo(cx - 8f, cy + 10f)
                close()
            }
            val rightWing = Path().apply {
                moveTo(cx + 7f, cy - 2f)
                lineTo(cx + r * 1.85f, cy - 12f + wingFlap)
                lineTo(cx + r * 1.50f, cy + 4f + wingFlap * 0.7f)
                lineTo(cx + r * 1.15f, cy + 16f + wingFlap * 0.4f)
                lineTo(cx + 8f, cy + 10f)
                close()
            }
            drawPath(leftWing, color = wingMembrane)
            drawPath(rightWing, color = wingMembrane)
            // Wing bone ribs
            drawLine(highlight.copy(alpha = 0.75f), Offset(cx - 8f, cy), Offset(cx - r * 1.75f, cy - 10f + wingFlap), 2.5f)
            drawLine(highlight.copy(alpha = 0.75f), Offset(cx + 8f, cy), Offset(cx + r * 1.75f, cy - 10f + wingFlap), 2.5f)
            drawPath(leftWing, color = InkOutline, style = Stroke(width = 3.2f, join = StrokeJoin.Round))
            drawPath(rightWing, color = InkOutline, style = Stroke(width = 3.2f, join = StrokeJoin.Round))

            // Segmented scaled dragon torso
            val torso = Path().apply {
                moveTo(cx, cy - r * 0.85f)
                lineTo(cx + r * 0.62f, cy - r * 0.1f)
                lineTo(cx + r * 0.48f, cy + r * 0.78f)
                lineTo(cx, cy + r * 0.96f)
                lineTo(cx - r * 0.48f, cy + r * 0.78f)
                lineTo(cx - r * 0.62f, cy - r * 0.1f)
                close()
            }
            drawPath(torso, color = bodyFill)
            // Layered dorsal scale chevrons
            for (s in -1..1) {
                val sy = cy + s * 8f
                drawLine(highlight.copy(alpha = 0.75f), Offset(cx - 6f, sy + 2f), Offset(cx, sy - 3f), 2.2f, StrokeCap.Round)
                drawLine(highlight.copy(alpha = 0.75f), Offset(cx + 6f, sy + 2f), Offset(cx, sy - 3f), 2.2f, StrokeCap.Round)
            }
            drawPath(torso, color = InkOutline, style = Stroke(width = 3.2f, join = StrokeJoin.Round))

            // Swept-back dragon horns
            drawLine(InkOutline, Offset(cx - 7f, cy - r * 0.6f), Offset(cx - 14f, cy - r * 0.15f), 5.5f, StrokeCap.Round)
            drawLine(highlight, Offset(cx - 7f, cy - r * 0.6f), Offset(cx - 14f, cy - r * 0.15f), 2.5f, StrokeCap.Round)
            drawLine(InkOutline, Offset(cx + 7f, cy - r * 0.6f), Offset(cx + 14f, cy - r * 0.15f), 5.5f, StrokeCap.Round)
            drawLine(highlight, Offset(cx + 7f, cy - r * 0.6f), Offset(cx + 14f, cy - r * 0.15f), 2.5f, StrokeCap.Round)

            // Articulated dragon head + snout
            val head = Path().apply {
                moveTo(cx, cy - r * 1.48f)
                lineTo(cx + 9f, cy - r * 0.85f)
                lineTo(cx + 7f, cy - r * 0.45f)
                lineTo(cx - 7f, cy - r * 0.45f)
                lineTo(cx - 9f, cy - r * 0.85f)
                close()
            }
            drawPath(head, color = if (isWindup) Color.White else bodyFill)
            drawPath(head, color = InkOutline, style = Stroke(width = 3f, join = StrokeJoin.Round))

            // Smoking nostrils (animated drifting wisps)
            val puffPhase = (animTime * 2.4f) % 1f
            val puffAlpha = (1f - puffPhase) * 0.55f
            val puffLift = puffPhase * 12f
            drawCircle(Color(0xFFDCE4F0).copy(alpha = puffAlpha), 3f + puffPhase * 3f, Offset(cx - 5f - puffPhase * 5f, cy - r * 1.32f - puffLift))
            drawCircle(Color(0xFFDCE4F0).copy(alpha = puffAlpha), 3f + puffPhase * 3f, Offset(cx + 5f + puffPhase * 5f, cy - r * 1.32f - puffLift))

            // Stark white glowing jaw flash during WINDUP & snapping fangs during CHOMP!
            if (isWindup || isChomp) {
                val jawSpread = if (isChomp) 14f else 10f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.95f), Color.Transparent),
                        center = Offset(cx, cy - r * 1.35f),
                        radius = 24f,
                    ),
                    radius = 24f,
                    center = Offset(cx, cy - r * 1.35f),
                )
                drawLine(Color.White, Offset(cx - 4f, cy - r * 0.98f), Offset(cx - jawSpread, cy - r * 1.62f), 5f, StrokeCap.Round)
                drawLine(Color.White, Offset(cx + 4f, cy - r * 0.98f), Offset(cx + jawSpread, cy - r * 1.62f), 5f, StrokeCap.Round)
            }

            // Fierce glowing eyes
            drawCircle(color = if (isWindup) Color.White else eyeColor, radius = 3.2f, center = Offset(cx - 5f, cy - r * 0.78f))
            drawCircle(color = if (isWindup) Color.White else eyeColor, radius = 3.2f, center = Offset(cx + 5f, cy - r * 0.78f))
        }
    }

    // -------------------------------------------------------------------------
    // THE BLACK BAT: Illustrated neon-violet bat with tattered flapping wings
    // and curved motion-trail ribbon.
    // -------------------------------------------------------------------------
    fun DrawScope.drawBlackBat(
        bat: BatEntity,
        batTrail: List<Vec2>,
        carriedRelic: RelicEntity?,
        animTime: Float,
        classic2600Mode: Boolean,
    ) {
        val center = Offset(bat.pos.x, bat.pos.y)
        val flap = sin(bat.wingPhase) * 14f

        if (classic2600Mode) {
            val wingsUp = sin(bat.wingPhase) > 0f
            drawRect(Color(0xFF1A1A26), Offset(center.x - 7f, center.y - 7f), Size(14f, 14f))
            if (wingsUp) {
                drawRect(NeonViolet, Offset(center.x - 22f, center.y - 14f), Size(15f, 8f))
                drawRect(NeonViolet, Offset(center.x + 7f, center.y - 14f), Size(15f, 8f))
            } else {
                drawRect(NeonViolet, Offset(center.x - 22f, center.y + 4f), Size(15f, 8f))
                drawRect(NeonViolet, Offset(center.x + 7f, center.y + 4f), Size(15f, 8f))
            }
            if (carriedRelic != null) {
                drawRelicIcon(carriedRelic.type, Offset(center.x, center.y + 18f), 0.85f, animTime, classic2600Mode = true)
            }
            return
        }

        // Curved neon-violet motion-trail ribbon
        if (batTrail.size >= 2) {
            for (i in 1 until batTrail.size) {
                val p0 = batTrail[i - 1]
                val p1 = batTrail[i]
                val frac = i.toFloat() / batTrail.size.toFloat()
                drawLine(
                    color = NeonViolet.copy(alpha = frac * 0.45f),
                    start = Offset(p0.x, p0.y),
                    end = Offset(p1.x, p1.y),
                    strokeWidth = 2f + frac * 7f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Room entry chime shockwave ring
        if (bat.chimeTimer > 0f) {
            val prog = 1f - (bat.chimeTimer / 0.9f).coerceIn(0f, 1f)
            drawCircle(
                color = Color(0xFFE6C2FF).copy(alpha = (1f - prog) * 0.82f),
                radius = 22f + prog * 82f,
                center = center,
                style = Stroke(width = 3.5f),
            )
        }

        val stunnedBlink = bat.stunTimer > 0f && ((animTime * 22f).toInt() % 2 == 0)
        val wingFill = if (stunnedBlink) NeonCyan else Color(0xFF28173F)
        val rimGlow = if (stunnedBlink) Color.White else NeonViolet

        // Tattered scalloped wings with bold ink outlines & neon violet edge highlight
        val leftWing = Path().apply {
            moveTo(center.x - 4f, center.y - 2f)
            lineTo(center.x - 32f, center.y - 14f + flap)
            lineTo(center.x - 27f, center.y + 7f + flap * 0.7f)
            lineTo(center.x - 20f, center.y + 3f + flap * 0.5f)
            lineTo(center.x - 15f, center.y + 11f + flap * 0.35f)
            lineTo(center.x - 9f, center.y + 5f)
            close()
        }
        val rightWing = Path().apply {
            moveTo(center.x + 4f, center.y - 2f)
            lineTo(center.x + 32f, center.y - 14f + flap)
            lineTo(center.x + 27f, center.y + 7f + flap * 0.7f)
            lineTo(center.x + 20f, center.y + 3f + flap * 0.5f)
            lineTo(center.x + 15f, center.y + 11f + flap * 0.35f)
            lineTo(center.x + 9f, center.y + 5f)
            close()
        }
        drawPath(leftWing, color = wingFill)
        drawPath(rightWing, color = wingFill)
        drawPath(leftWing, color = InkOutline, style = Stroke(width = 3.2f, join = StrokeJoin.Round))
        drawPath(rightWing, color = InkOutline, style = Stroke(width = 3.2f, join = StrokeJoin.Round))
        drawLine(rimGlow.copy(alpha = 0.85f), Offset(center.x - 6f, center.y - 2f), Offset(center.x - 30f, center.y - 13f + flap), 2.2f, StrokeCap.Round)
        drawLine(rimGlow.copy(alpha = 0.85f), Offset(center.x + 6f, center.y - 2f), Offset(center.x + 30f, center.y - 13f + flap), 2.2f, StrokeCap.Round)

        // Pointed bat ears + body
        val ears = Path().apply {
            moveTo(center.x - 8f, center.y - 5f)
            lineTo(center.x - 11f, center.y - 15f)
            lineTo(center.x - 2f, center.y - 9f)
            lineTo(center.x + 2f, center.y - 9f)
            lineTo(center.x + 11f, center.y - 15f)
            lineTo(center.x + 8f, center.y - 5f)
            close()
        }
        drawPath(ears, color = Color(0xFF170D26))
        drawPath(ears, color = InkOutline, style = Stroke(width = 2.5f))

        drawCircle(color = Color(0xFF1A0F2B), radius = 10.5f, center = center)
        drawCircle(color = rimGlow, radius = 10.5f, center = center, style = Stroke(width = 2.2f))
        drawCircle(color = InkOutline, radius = 12f, center = center, style = Stroke(width = 2f))

        // Glowing neon-crimson eyes
        drawCircle(color = Color(0xFFFF4D6D), radius = 2.6f, center = Offset(center.x - 3.6f, center.y - 2f))
        drawCircle(color = Color(0xFFFF4D6D), radius = 2.6f, center = Offset(center.x + 3.6f, center.y - 2f))

        if (carriedRelic != null) {
            drawRelicIcon(
                type = carriedRelic.type,
                center = Offset(center.x, center.y + 19f),
                scale = 0.9f,
                animTime = animTime,
                classic2600Mode = false,
            )
        }
    }

    // -------------------------------------------------------------------------
    // RELICS & POWER-UPS: Bold dark ink outlines + glowing layered highlights
    // -------------------------------------------------------------------------
    fun DrawScope.drawRelicEntity(
        relic: RelicEntity,
        animTime: Float,
        isHeld: Boolean,
        facingAngleDeg: Float,
        classic2600Mode: Boolean,
    ) {
        val bobY = if (isHeld || classic2600Mode) 0f else sin(animTime * 3.8f + relic.pos.x * 0.02f) * 3.5f
        val center = Offset(relic.pos.x, relic.pos.y + bobY)

        if (!classic2600Mode) {
            // Soft pulsing halo when key is within 2 rooms of its matching castle
            if (relic.proximityPulse) {
                val pulseWave = (animTime * 1.4f) % 1f
                val keyColor = when (relic.type) {
                    RelicType.GOLD_KEY -> GoldBright
                    RelicType.WHITE_KEY -> Color(0xFFEFF6FF)
                    else -> Color(0xFFFF4D6D)
                }
                drawCircle(
                    color = keyColor.copy(alpha = (1f - pulseWave) * 0.7f),
                    radius = 16f + pulseWave * 26f,
                    center = center,
                    style = Stroke(width = 2.6f),
                )
            }

            if (relic.type == RelicType.CHALICE && !isHeld) {
                val rainbow = rainbowColor(animTime)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(rainbow.copy(alpha = 0.52f), Color.Transparent),
                        center = center,
                        radius = 42f,
                    ),
                    radius = 42f,
                    center = center,
                )
            } else if (!isHeld) {
                val glow = when (relic.type) {
                    RelicType.GOLD_KEY -> GoldBright
                    RelicType.SWORD -> NeonCyan
                    RelicType.BRIDGE -> NeonCyan
                    RelicType.BLACK_KEY -> Color(0xFFFF4D6D)
                    RelicType.MAGNET -> Color(0xFFFF5C77)
                    else -> Color(0xFFE6EDF7)
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = 0.36f), Color.Transparent),
                        center = center,
                        radius = 30f,
                    ),
                    radius = 30f,
                    center = center,
                )
            }
        }

        if (isHeld && relic.type == RelicType.SWORD) {
            withTransform({
                rotate(degrees = facingAngleDeg, pivot = center)
            }) {
                drawRelicIcon(relic.type, center, 1.18f, animTime, classic2600Mode)
            }
        } else {
            drawRelicIcon(relic.type, center, if (isHeld) 1.04f else 1.22f, animTime, classic2600Mode)
        }
    }

    fun DrawScope.drawRelicIcon(
        type: RelicType,
        center: Offset,
        scale: Float,
        animTime: Float,
        classic2600Mode: Boolean = false,
    ) {
        withTransform({
            translate(center.x, center.y)
            scale(scale, scale, Offset.Zero)
        }) {
            if (classic2600Mode) {
                when (type) {
                    RelicType.SWORD -> {
                        drawRect(GoldBright, Offset(-3f, -15f), Size(6f, 26f))
                        drawRect(GoldBright, Offset(-9f, 3f), Size(18f, 4f))
                    }
                    RelicType.GOLD_KEY, RelicType.WHITE_KEY, RelicType.BLACK_KEY -> {
                        val kc = when (type) {
                            RelicType.GOLD_KEY -> GoldBright
                            RelicType.WHITE_KEY -> Color.White
                            else -> Color(0xFF9999B0)
                        }
                        drawRect(kc, Offset(-12f, -5f), Size(10f, 10f))
                        drawRect(kc, Offset(-2f, -2f), Size(16f, 4f))
                        drawRect(kc, Offset(9f, 2f), Size(4f, 6f))
                    }
                    RelicType.CHALICE -> {
                        val c = rainbowColor(animTime)
                        drawRect(c, Offset(-10f, -12f), Size(20f, 12f))
                        drawRect(c, Offset(-3f, 0f), Size(6f, 10f))
                        drawRect(c, Offset(-8f, 10f), Size(16f, 4f))
                    }
                    RelicType.BRIDGE -> {
                        drawRect(NeonViolet, Offset(-12f, -12f), Size(5f, 24f))
                        drawRect(NeonViolet, Offset(7f, -12f), Size(5f, 24f))
                    }
                    RelicType.MAGNET -> {
                        drawRect(Color.White, Offset(-10f, -10f), Size(20f, 5f))
                        drawRect(Color.White, Offset(-10f, -5f), Size(5f, 14f))
                        drawRect(Color.White, Offset(5f, -5f), Size(5f, 14f))
                    }
                    RelicType.SECRET_DOT -> {
                        drawRect(Color.White, Offset(-3f, -3f), Size(6f, 6f))
                    }
                }
                return
            }

            when (type) {
                RelicType.SWORD -> {
                    // Ornate glowing broadsword with dark ink outline
                    val blade = Path().apply {
                        moveTo(0f, -20f)
                        lineTo(5f, -12f)
                        lineTo(4f, 5f)
                        lineTo(-4f, 5f)
                        lineTo(-5f, -12f)
                        close()
                    }
                    drawPath(blade, color = NeonCyan)
                    drawPath(blade, color = InkOutline, style = Stroke(width = 2.4f, join = StrokeJoin.Round))
                    drawLine(Color.White, Offset(0f, -16f), Offset(0f, 3f), 2f, StrokeCap.Round)
                    // Ornate crossguard & jeweled pommel
                    drawLine(InkOutline, Offset(-11f, 6f), Offset(11f, 6f), 7.5f, StrokeCap.Round)
                    drawLine(GoldBright, Offset(-10f, 6f), Offset(10f, 6f), 4.2f, StrokeCap.Round)
                    drawLine(InkOutline, Offset(0f, 6f), Offset(0f, 15f), 5.5f, StrokeCap.Round)
                    drawLine(GoldMid, Offset(0f, 6f), Offset(0f, 14f), 3f, StrokeCap.Round)
                    drawCircle(InkOutline, 4.6f, Offset(0f, 15f))
                    drawCircle(Color(0xFFFF4D6D), 2.8f, Offset(0f, 15f))
                }

                RelicType.GOLD_KEY, RelicType.WHITE_KEY, RelicType.BLACK_KEY -> {
                    val (metal, gem) = when (type) {
                        RelicType.GOLD_KEY -> GoldBright to Color(0xFF3CE8FF)
                        RelicType.WHITE_KEY -> Color(0xFFF0F6FF) to Color(0xFF3CE8FF)
                        else -> Color(0xFF6B778F) to Color(0xFFFF4D6D)
                    }
                    // Bold ink silhouette under key
                    drawCircle(InkOutline, 9.5f, Offset(-8f, 0f))
                    drawLine(InkOutline, Offset(0f, 0f), Offset(16f, 0f), 7.5f, StrokeCap.Round)
                    drawLine(InkOutline, Offset(8f, 0f), Offset(8f, 8f), 6.5f, StrokeCap.Round)
                    drawLine(InkOutline, Offset(13.5f, 0f), Offset(13.5f, 9f), 6.5f, StrokeCap.Round)
                    // Jeweled metal overlay
                    drawCircle(metal, 7.2f, Offset(-8f, 0f), style = Stroke(width = 3.4f))
                    drawCircle(gem, 3.2f, Offset(-8f, 0f))
                    drawLine(metal, Offset(-1f, 0f), Offset(15f, 0f), 4f, StrokeCap.Round)
                    drawLine(metal, Offset(8f, 0f), Offset(8f, 7f), 3.4f, StrokeCap.Round)
                    drawLine(metal, Offset(13.5f, 0f), Offset(13.5f, 8f), 3.4f, StrokeCap.Round)
                }

                RelicType.CHALICE -> {
                    val shimmer = rainbowColor(animTime)
                    val cup = Path().apply {
                        moveTo(-12f, -13f)
                        lineTo(12f, -13f)
                        lineTo(8f, 1f)
                        lineTo(-8f, 1f)
                        close()
                    }
                    // Bold ink goblet silhouette
                    drawLine(InkOutline, Offset(0f, 0f), Offset(0f, 12f), 7.5f)
                    drawLine(InkOutline, Offset(-10f, 12f), Offset(10f, 12f), 7.5f, StrokeCap.Round)
                    drawPath(cup, color = shimmer)
                    drawPath(cup, color = InkOutline, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
                    drawLine(Color.White.copy(alpha = 0.85f), Offset(-7f, -10f), Offset(-4f, -2f), 2.2f, StrokeCap.Round)
                    drawLine(shimmer, Offset(0f, 1f), Offset(0f, 12f), 4f)
                    drawLine(shimmer, Offset(-8.5f, 12f), Offset(8.5f, 12f), 4f, StrokeCap.Round)
                }

                RelicType.BRIDGE -> {
                    // Radiant cyan magical bridge rails
                    drawLine(InkOutline, Offset(-11f, -13f), Offset(-11f, 13f), 7.5f, StrokeCap.Round)
                    drawLine(InkOutline, Offset(11f, -13f), Offset(11f, 13f), 7.5f, StrokeCap.Round)
                    drawLine(NeonCyan, Offset(-11f, -12f), Offset(-11f, 12f), 4.2f, StrokeCap.Round)
                    drawLine(NeonCyan, Offset(11f, -12f), Offset(11f, 12f), 4.2f, StrokeCap.Round)
                    drawLine(Color.White.copy(alpha = 0.85f), Offset(-10f, -6f), Offset(10f, -6f), 2.5f)
                    drawLine(NeonViolet, Offset(-10f, 0f), Offset(10f, 0f), 2.8f)
                    drawLine(Color.White.copy(alpha = 0.85f), Offset(-10f, 6f), Offset(10f, 6f), 2.5f)
                }

                RelicType.MAGNET -> {
                    // Glowing red-and-silver horseshoe magnet with mini magnetic arcs
                    drawArc(
                        color = InkOutline,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(-11f, -12f),
                        size = Size(22f, 22f),
                        style = Stroke(width = 8.5f, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = Color(0xFFFF3B5C),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(-11f, -12f),
                        size = Size(22f, 22f),
                        style = Stroke(width = 5f, cap = StrokeCap.Round),
                    )
                    // Silver glowing pole tips
                    drawLine(InkOutline, Offset(-11f, 0f), Offset(-11f, 11f), 8.2f, StrokeCap.Round)
                    drawLine(InkOutline, Offset(11f, 0f), Offset(11f, 11f), 8.2f, StrokeCap.Round)
                    drawLine(Color(0xFFEFF6FF), Offset(-11f, 1f), Offset(-11f, 10f), 4.8f, StrokeCap.Round)
                    drawLine(Color(0xFFEFF6FF), Offset(11f, 1f), Offset(11f, 10f), 4.8f, StrokeCap.Round)
                    // Animated mini tractor-beam arc
                    val wave = 0.5f + 0.5f * sin(animTime * 8f)
                    drawArc(
                        color = NeonCyan.copy(alpha = 0.45f + 0.45f * wave),
                        startAngle = 25f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(-9f, 5f),
                        size = Size(18f, 12f),
                        style = Stroke(width = 2f, cap = StrokeCap.Round),
                    )
                }

                RelicType.SECRET_DOT -> {
                    val pulse = 0.65f + 0.35f * sin(animTime * 6.5f)
                    // Microscopic glowing 1-pixel homage to Atari 2600 Adventure's secret dot!
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(GoldBright.copy(alpha = 0.48f * pulse), Color.Transparent),
                            center = Offset.Zero,
                            radius = 10f,
                        ),
                        radius = 10f,
                        center = Offset.Zero,
                    )
                    drawRect(color = Color.White, topLeft = Offset(-1.5f, -1.5f), size = Size(3f, 3f))
                }
            }
        }
    }

    fun DrawScope.drawPowerUp(pu: PowerUpEntity, animTime: Float, classic2600Mode: Boolean) {
        val bobY = if (classic2600Mode) 0f else sin(animTime * 4.2f + pu.pos.x * 0.03f) * 4f
        val center = Offset(pu.pos.x, pu.pos.y + bobY)
        val accent = when (pu.type) {
            PowerUpType.DUAL_HOLD -> GoldBright
            PowerUpType.SONAR_PULSE -> NeonCyan
            PowerUpType.DECOY_CUBE -> NeonViolet
        }

        if (classic2600Mode) {
            drawRect(accent, Offset(center.x - 8f, center.y - 8f), Size(16f, 16f))
            return
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.45f), Color.Transparent),
                center = center,
                radius = 30f,
            ),
            radius = 30f,
            center = center,
        )
        val diamond = Path().apply {
            moveTo(center.x, center.y - 15f)
            lineTo(center.x + 14f, center.y)
            lineTo(center.x, center.y + 15f)
            lineTo(center.x - 14f, center.y)
            close()
        }
        drawPath(diamond, color = accent)
        drawPath(diamond, color = InkOutline, style = Stroke(width = 3f, join = StrokeJoin.Round))
        drawPath(diamond, color = Color.White.copy(alpha = 0.55f), style = Stroke(width = 1.2f))

        when (pu.type) {
            PowerUpType.DUAL_HOLD -> {
                drawCircle(InkOutline, 3.2f, Offset(center.x - 4.2f, center.y))
                drawCircle(InkOutline, 3.2f, Offset(center.x + 4.2f, center.y))
            }
            PowerUpType.SONAR_PULSE -> {
                drawCircle(InkOutline, 5.5f, center, style = Stroke(width = 2.2f))
                drawCircle(InkOutline, 2.2f, center)
            }
            PowerUpType.DECOY_CUBE -> {
                drawRect(InkOutline, Offset(center.x - 4.2f, center.y - 4.2f), Size(8.4f, 8.4f))
            }
        }
    }

    fun DrawScope.drawDecoyCube(decoy: DecoyCubeEntity, animTime: Float, classic2600Mode: Boolean) {
        val center = Offset(decoy.pos.x, decoy.pos.y)
        val fraction = (decoy.remainingTimer / decoy.maxDuration).coerceIn(0f, 1f)

        if (classic2600Mode) {
            drawRect(NeonViolet, Offset(center.x - 10f, center.y - 10f), Size(20f, 20f))
            return
        }

        val pulse = 0.65f + 0.35f * sin(animTime * 9f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonViolet.copy(alpha = 0.45f * pulse), Color.Transparent),
                center = center,
                radius = 52f,
            ),
            radius = 52f,
            center = center,
        )
        withTransform({
            rotate(degrees = animTime * 65f, pivot = center)
        }) {
            drawRoundRect(
                color = NeonCyan.copy(alpha = 0.42f),
                topLeft = Offset(center.x - 15f, center.y - 15f),
                size = Size(30f, 30f),
                cornerRadius = CornerRadius(4f, 4f),
            )
            drawRoundRect(
                color = InkOutline,
                topLeft = Offset(center.x - 15f, center.y - 15f),
                size = Size(30f, 30f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 4.2f),
            )
            drawRoundRect(
                color = Color(0xFFE6C2FF),
                topLeft = Offset(center.x - 15f, center.y - 15f),
                size = Size(30f, 30f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 2.2f),
            )
        }
        drawArc(
            color = NeonCyan,
            startAngle = -90f,
            sweepAngle = 360f * fraction,
            useCenter = false,
            topLeft = Offset(center.x - 27f, center.y - 27f),
            size = Size(54f, 54f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
        )
    }

    fun rainbowColor(animTime: Float): Color = Color(
        red = 0.55f + 0.45f * sin(animTime * 4.8f),
        green = 0.55f + 0.45f * sin(animTime * 4.8f + 2.09f),
        blue = 0.55f + 0.45f * sin(animTime * 4.8f + 4.18f),
        alpha = 1f,
    )
}
