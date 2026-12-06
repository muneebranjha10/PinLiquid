package com.pinliquid.preview

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Standalone demo. This does not authenticate the device or show over its lock screen.
 * length may be 4 or 6. Demo success is 1234/123456. No actual PIN is stored or logged.
 * The caller owns the wallpaper; replacing its WallpaperFrame updates all refracting shapes.
 */
@Composable
fun LiquidPasscodeScreen(wallpaper: WallpaperFrame, length: Int = 6, modifier: Modifier = Modifier) {
    require(length == 4 || length == 6)
    key(length) {
        PasscodeContent(wallpaper,length,modifier)
    }
}

@Composable
private fun PasscodeContent(wallpaper:WallpaperFrame,length:Int,modifier:Modifier) {
    var open by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf(DemoProgress()) }
    var error by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var unlocked by remember { mutableStateOf(false) }
    var emergency by remember { mutableStateOf(false) }
    val reveal=remember{Animatable(0f)}
    val reset=remember{Animatable(0f)}
    val background=remember(wallpaper){GlassRenderer(wallpaper,true)}
    fun close() {
        open=false;input=DemoProgress();error=false;resetting=false;unlocked=false;emergency=false
    }
    LaunchedEffect(open) {
        reveal.animateTo(if(open)1f else 0f,tween(ReferenceSpec.REVEAL_MS,easing=LinearEasing))
        if(!open)reset.snapTo(0f)
    }
    LaunchedEffect(input.count,open) {
        if(!open||input.count!=length)return@LaunchedEffect
        // Commit the final filled state before the next-frame error transition.
        withFrameNanos { }
        if(input.matches){unlocked=true;return@LaunchedEffect}
        error=true;resetting=true
        reset.snapTo(0f)
        reset.animateTo(1f,tween(ReferenceSpec.ERROR_MS,easing=LinearEasing))
        // Hollow state already reached before logical input is cleared.
        input=DemoProgress();resetting=false
        reset.snapTo(0f)
    }
    BackHandler(open || unlocked){close()}
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density=LocalDensity.current
        val geo=remember(maxWidth,maxHeight){ReferenceGeometry(maxWidth.value,maxHeight.value)}
        val u=geo.unit
        val widthPx=with(density){maxWidth.toPx()}
        val heightPx=with(density){maxHeight.toPx()}
        val unitPx=widthPx/ReferenceSpec.DESIGN_WIDTH
        fun font(n:Float)=with(density){(n*unitPx).toSp()}
        fun area(cx:Float,cy:Float,w:Float,h:Float)=Modifier.offset((cx-w/2f).dp,(cy-h/2f).dp).size(w.dp,h.dp)

        Canvas(Modifier.matchParentSize()){
            drawIntoCanvas { background.background(it.nativeCanvas,size.width,size.height,reveal.value) }
        }

        if(!open && !unlocked){
            var drag by remember { mutableFloatStateOf(0f) }
            Box(Modifier.fillMaxSize().pointerInput(Unit){
                detectVerticalDragGestures(onDragStart={drag=0f},onDragEnd={if(drag< -24.dp.toPx())open=true}){
                    change,amount->change.consume();drag+=amount
                }
            }) {
                Column(Modifier.align(Alignment.TopCenter).padding(top=110.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("PinLiquid Preview",color=Color.White.copy(alpha=.8f),fontSize=15.sp)
                    Text(remember{LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))},color=Color.White,
                        fontSize=70.sp,fontWeight=FontWeight.Light)
                    Text("Demo — swipe up to enter",color=Color.White)
                }
                Text("Swipe up",modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=48.dp)
                    .clickable { open=true },color=Color.White,fontSize=18.sp)
            }
        }

        if((open || reveal.value>0f) && !unlocked){
            // A single common opacity, no scaling or stagger, for all passcode elements.
            Box(Modifier.fillMaxSize().graphicsLayer{alpha=reveal.value}) {
                Canvas(area(geo.width/2f,geo.height*ReferenceSpec.LOCK_Y,18f*u,22f*u)){
                    val s=size.width/18f
                    drawArc(Color.White,startAngle=180f,sweepAngle=180f,useCenter=false,
                        topLeft=Offset(4f*s,1f*s),size=Size(10f*s,12f*s),style=Stroke(1.6f*s))
                    drawRoundRect(Color.White,Offset(1f*s,8f*s),Size(16f*s,13f*s),CornerRadius(3f*s))
                }

                Box(area(geo.width/2f,geo.height*ReferenceSpec.LABEL_Y,320f*u,56f*u),
                    contentAlignment=Alignment.Center){
                    Text(if(error)"Incorrect Password.\nPlease try again." else "Enter Password",
                        color=Color.White,fontSize=font(ReferenceSpec.LABEL_FONT),lineHeight=font(21f),
                        textAlign=TextAlign.Center,fontWeight=FontWeight.Normal)
                }

                val displacement=ReferenceSpec.shake(reset.value,widthPx)/density.density
                Box(Modifier.fillMaxSize().semantics { contentDescription="Passcode indicator" }){
                    for(i in 0 until length) {
                        val diameter=ReferenceSpec.DOT_DIAMETER*u
                        val cx=geo.dotX(i,length)+displacement
                        val cy=geo.height*ReferenceSpec.DOT_Y
                        val posX=(cx-diameter/2f)*density.density
                        val posY=(cy-diameter/2f)*density.density
                        PasscodeDot(wallpaper,input.count>i,reset.value,resetting,unitPx,widthPx,heightPx,
                            posX,posY,area(cx,cy,diameter,diameter))
                    }
                }

                for(k in geo.keys) {
                    key(k.digit) {
                        val d=geo.diameter
                        val x=(k.x-d/2f)*density.density
                        val y=(k.y-d/2f)*density.density
                        GlassKey(wallpaper,k.digit.toString(),unitPx,widthPx,heightPx,x,y,font(ReferenceSpec.DIGIT_FONT),
                            enabled=open && input.count<length && !resetting,
                            modifier=area(k.x,k.y,d,d),
                            onClick={ if(input.count<length && !resetting){if(input.count==0)error=false;input=input.press(k.digit,length)} })
                    }
                }
                val pillW=ReferenceSpec.EMERGENCY_WIDTH*u
                val pillH=ReferenceSpec.EMERGENCY_HEIGHT*u
                val px=(geo.width/2f-pillW/2f)*density.density
                val py=(geo.height*ReferenceSpec.EMERGENCY_Y-pillH/2f)*density.density
                GlassKey(wallpaper,"Emergency Call",unitPx,widthPx,heightPx,px,py,font(13f),
                    enabled=open,modifier=area(geo.width/2f,geo.height*ReferenceSpec.EMERGENCY_Y,pillW,pillH),
                    onClick={emergency=true},pill=true)
            }
        }
        if(unlocked){
            Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally){
                Text("Unlocked — demo",color=Color.White,fontSize=28.sp)
                TextButton(onClick={close()}){Text("Return to preview",color=Color.White)}
            }
        }
    }
    if(emergency)AlertDialog(onDismissRequest={emergency=false},title={Text("Emergency Call")},
        text={Text("This is a visual demonstration. It does not place a call.")},
        confirmButton={TextButton(onClick={emergency=false}){Text("Close")}})
}

@Composable
private fun GlassKey(wallpaper:WallpaperFrame,label:String,unit:Float,screenW:Float,screenH:Float,
                     x:Float,y:Float,fontSize:androidx.compose.ui.unit.TextUnit,enabled:Boolean,
                     modifier:Modifier,onClick:()->Unit,pill:Boolean=false) {
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val light=remember{Animatable(0f)}
    val renderer=remember(wallpaper){GlassRenderer(wallpaper)}
    LaunchedEffect(pressed) {
        light.animateTo(if(pressed)1f else 0f,tween(
            if(pressed)ReferenceSpec.PRESS_IN_MS else ReferenceSpec.PRESS_OUT_MS,easing=LinearEasing))
    }
    Box(modifier.clickable(interactionSource=source,indication=null,enabled=enabled,role=Role.Button,onClick=onClick),
        contentAlignment=Alignment.Center) {
        Canvas(Modifier.matchParentSize()){
            drawIntoCanvas { renderer.shape(it.nativeCanvas,size.width,size.height,x,y,screenW,screenH,
                unit,light.value,contrast=if(pill)0.65f else 1f) }
        }
        Text(label,color=Color.White,fontSize=fontSize,fontWeight=if(pill)FontWeight.Medium else FontWeight.Bold,
            textAlign=TextAlign.Center,maxLines=1)
    }
}

private val dotReturn=CubicBezierEasing(0.34f,1.56f,0.64f,1f)

@Composable
private fun PasscodeDot(wallpaper:WallpaperFrame,filled:Boolean,reset:Float,resetting:Boolean,unit:Float,
                        screenW:Float,screenH:Float,x:Float,y:Float,modifier:Modifier) {
    val pop=remember{Animatable(1f)}
    val glow=remember{Animatable(0f)}
    val renderer=remember(wallpaper){GlassRenderer(wallpaper)}
    LaunchedEffect(filled) {
        if(filled) {
            pop.snapTo(ReferenceSpec.DOT_POP_SCALE);glow.snapTo(1f)
            coroutineScope {
                launch {
                    pop.animateTo(1f,keyframes {
                        durationMillis=ReferenceSpec.DOT_POP_MS
                        ReferenceSpec.DOT_POP_SCALE at 0
                        ReferenceSpec.DOT_POP_SCALE at ReferenceSpec.DOT_PEAK_MS using dotReturn
                        1f at ReferenceSpec.DOT_POP_MS
                    })
                }
                launch { glow.animateTo(0f,tween(ReferenceSpec.DOT_POP_MS,easing=LinearEasing)) }
            }
        } else {pop.snapTo(1f);glow.snapTo(0f)}
    }
    Canvas(modifier){
        drawIntoCanvas{renderer.shape(it.nativeCanvas,size.width,size.height,x,y,screenW,screenH,unit,0f,ring=true)}
        if(filled) {
            val remaining=if(resetting)1f-reset else 1f
            val radius=size.minDimension/2f*pop.value*(0.72f+0.28f*remaining)
            if(glow.value>0f) drawCircle(Color.White.copy(alpha=0.23f*glow.value*remaining),radius*1.25f)
            drawCircle(Color.White.copy(alpha=remaining.coerceIn(0f,1f)),radius)
        }
    }
}
