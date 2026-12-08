package ru.skvozveka

import android.graphics.Paint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import kotlin.math.*

/** At most one damage label and twelve particles, only animating after an actual hit. */
data class HitPulse(val serial: Long = 0, val damage: String = "", val critical: Boolean = false, val killed: Boolean = false)

@Composable
fun SceneCanvas(stage: Int, endless: Boolean, foeArt: String, held: WeaponContent, pulse: HitPulse,
    settings: PlayerSettings, onStrike: () -> Unit, modifier: Modifier = Modifier,
    showActors: Boolean = true) {
    val context = LocalContext.current
    val heldArt = held.artId
    val fired = held.weaponClass == WeaponClass.FIREARM || held.weaponClass == WeaponClass.ENERGY
    val thrown = held.weaponClass == WeaponClass.PROJECTILE
    val bow = thrown && "bow" in held.id && "crossbow" !in held.id
    val foeResource = remember(foeArt) { context.resources.getIdentifier("art_$foeArt","drawable",context.packageName)
        .takeIf { it != 0 } ?: R.drawable.enemy_wolf }
    val weaponResource = remember(heldArt, bow) {
        if (bow) R.drawable.fp_bow_pose
        else context.resources.getIdentifier("art_$heldArt", "drawable", context.packageName)
            .takeIf { it != 0 } ?: R.drawable.item_stick
    }
    val foe = painterResource(foeResource)
    val weapon = painterResource(weaponResource)
    val arm = painterResource(R.drawable.fp_arm_stone)
    val fingers = painterResource(R.drawable.fp_fingers_stone)
    val progress = remember(held.id) { Animatable(0f) }
    val initialPulse = remember(held.id) { pulse.serial }
    LaunchedEffect(pulse.serial, progress) {
        if (pulse.serial > initialPulse) {
            progress.snapTo(1f)
            progress.animateTo(0f, tween(300, easing = LinearEasing))
        }
    }
    val latestStrike by rememberUpdatedState(onStrike)
    val targetPalette = remember(stage,endless) { stagePalette(stage,endless) }
    val accentColor=animateColorAsState(targetPalette.accent,tween(1600),label="accent")
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign=Paint.Align.CENTER; isFakeBoldText=true } }
    Box(modifier.fillMaxSize().clipToBounds()
        .semantics { contentDescription = settings.text("Атаковать противника", "Attack opponent"); onClick { latestStrike(); true } }
        .pointerInput(Unit) { awaitEachGesture { val down=awaitFirstDown(); down.consume(); latestStrike() } }) {
        // Kept in its own retained offscreen layer; hits do not invalidate the landscape.
        when ((stage - 1) / 10) {
            0 -> {
                Image(painterResource(R.drawable.style_stone), null, Modifier.fillMaxSize(),
                    alignment = BiasAbsoluteAlignment(CampfireScene.STONE.cropBias, 1f), contentScale = ContentScale.Crop)
                Campfire(CampfireScene.STONE, settings.effects, Modifier.matchParentSize())
            }
            9 -> Image(painterResource(R.drawable.style_space), null, Modifier.fillMaxSize(),
                alignment = Alignment.BottomCenter, contentScale = ContentScale.Crop)
            else -> {
                SceneBackdrop(stage, endless, Modifier.fillMaxSize())
                if (stage <= 70) Campfire(CampfireScene.FORTIFICATION, settings.effects, Modifier.matchParentSize())
            }
        }
        if (showActors) Canvas(Modifier.fillMaxSize().graphicsLayer().drawWithCache {
            val palette=targetPalette.copy(accent=accentColor.value)
            val w=size.width; val h=size.height
            // Keep the historic 390 px-wide stone composition legible even where the
            // arsenal covers the bottom of the canvas. Later eras keep their framing.
            val stoneEra = stage in 1..10
            val unit=min(w/390f,h/590f)
            val stoneWidthUnit = min(w / 390f, h / 420f)
            val maxFoeWidth = if (stoneEra) min(300f * stoneWidthUnit, w * .80f) else min(310f * unit, w * .76f)
            val maxFoeHeight = if (stoneEra) maxFoeWidth * 131f / 230f else 175f * unit
            val foeRatio = foe.intrinsicSize.width / foe.intrinsicSize.height
            val foeWidth = min(maxFoeWidth, maxFoeHeight * foeRatio)
            val foeHeight = foeWidth / foeRatio
            val fx = if (stoneEra) w * .49f else w / 2f
            val fy = h * if (stoneEra || stage > 90) .60f else .62f
            val feet = fy + maxFoeHeight * .35f
            val target = Offset(fx, feet - foeHeight * .55f)
            val handScale = unit * .86f
            val grip = Offset(64f, 200f) * handScale
            val home = Offset(w - 160f * handScale, h - (if (bow) 315f else 270f) * handScale)
            val direction = target - home - grip
            val aim = atan2(direction.y, direction.x)
            val forward = Offset(cos(aim), sin(aim))
            val aimDegrees = aim * (180f / PI.toFloat())
            val square = heldArt.startsWith("copper_weapon_") || heldArt.startsWith("weapon_")
            val muzzleDistance = when {
                "pistol" in held.id || "revolver" in held.id -> 102f
                else -> 132f
            } * handScale
            onDrawBehind {
                val p=progress.value
                val shotTime = 1f - p
                val travel = if (thrown) .42f else .16f
                val feedback = if (fired || thrown) {
                    if (shotTime >= travel) (p / (1f - travel)).coerceAtMost(1f) else 0f
                } else p
                val recoil=if(settings.effects>0) sin(feedback*PI.toFloat())*5*unit else 0f
                drawOval(Color.Black.copy(alpha=.35f),Offset(fx-foeWidth*.4f,feet-4*unit),Size(foeWidth*.8f,18*unit))
                withTransform({translate(fx-foeWidth/2+recoil,feet-foeHeight)}) {
                    with(foe) { draw(Size(foeWidth,foeHeight)) }
                }
                val kick = if (settings.effects > 0) when {
                    fired -> -12f * p * p * handScale
                    thrown -> -8f * sin(p * PI.toFloat()) * handScale
                    else -> 0f
                } else 0f
                val hand = home + forward * kick
                val swingAngle = if (settings.effects > 0 && !fired && !thrown) -sin(p * PI.toFloat()) * 28f else 0f
                val weaponAngle = if (stoneEra) -26f + swingAngle else swingAngle
                if (bow) {
                    val bowScale = handScale * if (held.id == "longbow") 1.15f else 1f
                    withTransform({
                        translate(hand.x + grip.x - 58f * bowScale, hand.y + grip.y - 120f * bowScale)
                    }) {
                        with(weapon) { draw(Size(170f * bowScale, 230f * bowScale)) }
                    }
                } else withTransform({translate(hand.x,hand.y);rotate(weaponAngle,grip)}) {
                    with(arm) { draw(Size(160*handScale,320*handScale)) }
                    if (fired) withTransform({
                        translate(grip.x, grip.y)
                        rotate(aimDegrees - weaponAngle - 180f + 6f * p * p, Offset.Zero)
                        scale(-1f, 1f, Offset.Zero)
                        rotate(48f, Offset.Zero)
                        translate(-24f * 1.4f * handScale, -110f * 1.4f * handScale)
                    }) {
                        with(weapon) { draw(Size(168f * handScale, 168f * handScale)) }
                    } else if(square) withTransform({translate(grip.x,grip.y);rotate(-42f,Offset.Zero);translate(-24f*1.4f*handScale,-110f*1.4f*handScale)}) {
                        with(weapon){draw(Size(120f*1.4f*handScale,120f*1.4f*handScale))}
                    } else if(heldArt=="item_hand_axe") withTransform({translate(-56*handScale,-64*handScale)}) {
                        with(weapon){draw(Size(240*handScale,480*handScale))}
                    } else withTransform({translate(-16*handScale,-8*handScale)}) {
                        with(weapon) { draw(Size(160*handScale,320*handScale)) }
                    }
                    with(fingers) { draw(Size(160*handScale,320*handScale)) }
                }
                if (p > 0f && shotTime < travel && (fired || thrown)) {
                    val muzzle = if (fired) hand + grip + forward * muzzleDistance +
                        Offset(-forward.y, forward.x) * (22f * handScale) else hand + grip + forward * (12f * handScale)
                    drawRangedAttack(held, muzzle, target, shotTime / travel, unit)
                }
                if(feedback>0) {
                    val p = feedback
                    if(settings.effects>0) {
                        val count=if(settings.effects==2) 12 else 6
                        for(i in 0 until count) {
                            val angle=i*2f*PI.toFloat()/count
                            val distance=(1-p)* (if(settings.effects==2) 80 else 43)*unit
                            val x=fx+cos(angle)*distance; val y=fy-40*unit+sin(angle)*distance
                            drawLine(palette.accent.copy(alpha=p),Offset(x,y),Offset(x+cos(angle)*7*unit,y+sin(angle)*7*unit),if(settings.effects==2)3*unit else 2*unit,StrokeCap.Round)
                        }
                        if(settings.effects==2) {
                            drawCircle(palette.accent.copy(alpha=p*.5f), (1-p)*95*unit,Offset(fx,fy-40*unit),style=Stroke(2*unit))
                            if(pulse.killed) drawRect(palette.accent.copy(alpha=p*.09f))
                        }
                    } else drawCircle(Bone.copy(alpha=p*.2f),8*unit,Offset(fx,fy-40*unit))
                    if(settings.numbers) {
                        paint.color=(if(pulse.critical) Color(0xFFFFBE61) else Bone).copy(alpha=min(1f,p*2)).toArgb()
                        paint.textSize=(if(pulse.critical) 30 else 25)*unit
                        paint.setShadowLayer(2*unit,0f,2*unit,android.graphics.Color.BLACK)
                        drawContext.canvas.nativeCanvas.drawText("−${pulse.damage}",fx,fy-95*unit-(1-p)*25*unit,paint)
                    }
                }
            }
        }) { /* Only actors and bounded hit feedback animate. */ }
    }
}

private fun DrawScope.drawRangedAttack(weapon: WeaponContent, start: Offset, target: Offset, flight: Float, unit: Float) {
    val delta = target - start
    val distance = delta.getDistance()
    if (distance < unit) return
    val direction = delta / distance
    val side = Offset(-direction.y, direction.x)
    val point = start + delta * flight
    when (weapon.weaponClass) {
        WeaponClass.PROJECTILE -> {
            val tip = point - Offset(0f, sin(flight * PI.toFloat()) * 14f * unit)
            when (weapon.id) {
                "sling" -> drawCircle(Color(0xFFCEC0A5), 4f * unit, tip)
                "francisca" -> rotate(flight * 540f, tip) {
                    drawLine(Color(0xFFBD8450), tip - direction * (10f * unit), tip + direction * (5f * unit), 2f * unit)
                    drawLine(Bone, tip + direction * (5f * unit) - side * (4f * unit),
                        tip + direction * (5f * unit) + side * (4f * unit), 4f * unit, StrokeCap.Round)
                }
                else -> {
                    val tail = tip - direction * (23f * unit)
                    drawLine(Color(0xFFCA9055), tail, tip, 2f * unit)
                    val neck = tip - direction * (7f * unit)
                    drawLine(Bone, neck + side * (3f * unit), tip, 1.8f * unit)
                    drawLine(Bone, neck - side * (3f * unit), tip, 1.8f * unit)
                    drawLine(Color(0xFFFFAE64), tail, tail + direction * (6f * unit) + side * (3f * unit), 2f * unit)
                }
            }
        }
        WeaponClass.FIREARM, WeaponClass.ENERGY -> {
            val energy = weapon.weaponClass == WeaponClass.ENERGY
            val color = if (energy) Color(0xFF9FF4FF) else Color(0xFFFFD282)
            if (flight < .8f) {
                val flash = 1f - flight / .8f
                drawCircle(color.copy(alpha = flash * .5f), (if (energy) 12f else 17f) * unit, start)
                drawLine(color.copy(alpha = flash), start - side * (6f * unit),
                    start + side * (6f * unit), 2.5f * unit, StrokeCap.Round)
            }
            val tail = point - direction * min(distance * flight, (if (energy) 88f else 40f) * unit)
            drawLine(color.copy(alpha = .8f), tail, point, (if (energy) 4f else 2f) * unit, StrokeCap.Round)
            drawCircle(Color(0xFFFFF4D6), 2f * unit, point)
        }
        else -> Unit
    }
}

@Composable
private fun SceneBackdrop(stage:Int,endless:Boolean,modifier:Modifier=Modifier) {
    val far = painterResource(R.drawable.bg_mountains_far)
    val mid = painterResource(R.drawable.bg_mountains_mid)
    val near = painterResource(R.drawable.bg_mountains_near)
    val rock = painterResource(R.drawable.prop_painted_rock)
    val tree = painterResource(R.drawable.prop_dead_tree)
    val kiln = painterResource(R.drawable.prop_kiln)
    val grass = painterResource(R.drawable.prop_grass_tuft)
    val targetPalette=remember(stage,endless) {stagePalette(stage,endless)}
    val skyColor=animateColorAsState(targetPalette.sky,tween(1600),label="sky")
    val groundColor=animateColorAsState(targetPalette.ground,tween(1600),label="ground")
    val accentColor=animateColorAsState(targetPalette.accent,tween(1600),label="backgroundAccent")
    val era=(stage-1)/10
    Canvas(modifier.graphicsLayer {compositingStrategy=CompositingStrategy.Offscreen}.drawWithCache {
        val palette=EraPalette(skyColor.value,groundColor.value,targetPalette.surface,accentColor.value)
        val w=size.width;val h=size.height
        val unit=min(w/390f,h/590f)
            val sky = Brush.verticalGradient(listOf(palette.sky, lerp(palette.sky, palette.ground, .3f), palette.ground))
            val ground = Brush.verticalGradient(listOf(lerp(palette.ground, palette.sky, .12f), palette.ground, Color(0xFF17120F)), startY = h * .65f)
            val land=Path().apply {
                moveTo(0f,h*.68f); cubicTo(w*.25f,h*.64f,w*.8f,h*.7f,w,h*.66f)
                lineTo(w,h);lineTo(0f,h);close()
            }
            val glow=Brush.radialGradient(listOf(palette.accent.copy(alpha=.22f),Color.Transparent),Offset(w*.16f,h*.92f),w*.5f)
            val vignette=Brush.radialGradient(listOf(Color.Transparent,Color.Black.copy(alpha = .4f)),Offset(w/2,h*.5f),max(w,h)*.75f)
            onDrawBehind {
                drawRect(sky)
                withTransform({ translate(0f, h * .35f) }) { with(far) { draw(Size(w, h * .22f), colorFilter = ColorFilter.tint(lerp(palette.ground, palette.sky, .5f))) } }
                withTransform({ translate(0f, h * .46f) }) { with(mid) { draw(Size(w, h * .2f), colorFilter = ColorFilter.tint(lerp(palette.ground, palette.sky, .32f))) } }
                withTransform({ translate(0f, h * .53f) }) { with(near) { draw(Size(w, h * .18f), colorFilter = ColorFilter.tint(lerp(palette.ground, palette.sky, .15f))) } }
                drawPath(land,ground)
                if(era<7) {
                    withTransform({translate(w*.03f,h*.67f)}) { with(tree){draw(Size(65*unit,120*unit),alpha=.6f,colorFilter=ColorFilter.tint(Color(0xFF39352C)))} }
                    withTransform({translate(w*.8f,h*.75f)}) { with(rock){draw(Size(65*unit,50*unit),colorFilter=ColorFilter.tint(lerp(palette.ground,palette.sky,.18f)))} }
                    for(i in 0..8) withTransform({translate(w*((i*37)%97)/100f,h*(.73f+((i*13)%18)/100f))}) {
                        with(grass){draw(Size(22*unit,18*unit),alpha=.45f,colorFilter=ColorFilter.tint(lerp(palette.ground,Color(0xFF93916B),.25f)))}
                    }
                    if(stage>=8) withTransform({translate(w*.05f,h*.82f)}) { with(kiln){draw(Size(45*unit,53*unit),colorFilter=ColorFilter.tint(Color(0xFF694632)))} }
                }
                // Era-specific city fortifications; nothing is re-created per animation frame.
                val wallY=h*.91f
                when(era) {
                    1 -> for(i in 0..(w/(19*unit)).toInt()) {
                        val x=i*19f*unit; val top=wallY-((i*7)%13+26)*unit
                        drawLine(Color(0xFF39271C),Offset(x,wallY+35*unit),Offset(x,top),9*unit,StrokeCap.Round)
                        drawLine(Color(0xFF8F6743),Offset(x-2*unit,wallY+25*unit),Offset(x-2*unit,top),2*unit)
                    }
                    2,3,4,5 -> {
                        val wall=if(era==4) Color(0xFFA69C85) else if(era==2) Color(0xFF755330) else Color(0xFF4D4A43)
                        drawRect(wall,Offset(0f,wallY),Size(w,h-wallY))
                        for(i in 0..(w/(37*unit)).toInt()) {
                            val x=i*37f*unit
                            drawRect(wall,Offset(x,wallY-18*unit),Size(23*unit,20*unit))
                            drawLine(Color.Black.copy(alpha=.3f),Offset(x,wallY+8*unit),Offset(x, h),unit)
                            if(era==4) drawLine(Bone.copy(alpha=.3f),Offset(x+8*unit,wallY),Offset(x+8*unit,h),3*unit)
                        }
                    }
                    6 -> {
                        drawRect(Color(0xFF4D4434),Offset(0f,wallY),Size(w,h-wallY))
                        for(i in 0..(w/(105*unit)).toInt()) {
                            val x=i*105f*unit
                            drawCircle(Color(0xFF151716),17*unit,Offset(x+28*unit,wallY+12*unit))
                            drawLine(Color(0xFF514C3C),Offset(x+28*unit,wallY+8*unit),Offset(x+48*unit,wallY-19*unit),13*unit)
                        }
                    }
                    else -> {
                        drawRect(Color(0xFF555C5D),Offset(0f,wallY),Size(w,h-wallY))
                        for(i in 0..(w/(70*unit)).toInt()) {
                            val x=i*70f*unit
                            drawLine(Color(0xFF242A2D),Offset(x,wallY-15*unit),Offset(x,h),3*unit)
                            if(era==8) { drawRect(Color(0xFF273743),Offset(x+17*unit,wallY-9*unit),Size(25*unit,10*unit)); drawLine(Color(0xFF131F2B),Offset(x+30*unit,wallY-8*unit),Offset(x+48*unit,wallY-21*unit),5*unit) }
                            else drawLine(Color(0xFF929086),Offset(x,wallY-14*unit),Offset(x+70*unit,wallY-14*unit),unit)
                        }
                    }
                }
                if(era<7) {
                    drawRect(glow)
                    val fireX = w * CampfireScene.FORTIFICATION.x
                    drawLine(Color(0xFF2B1A10),Offset(fireX-25*unit,wallY+10*unit),Offset(fireX+25*unit,wallY+24*unit),8*unit)
                    drawLine(Color(0xFF2B1A10),Offset(fireX-25*unit,wallY+24*unit),Offset(fireX+25*unit,wallY+10*unit),8*unit)
                }
                drawRect(vignette)
            }
        }) { /* Cached independently from enemy/weapon/hit state. */ }
}
