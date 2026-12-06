package com.pinliquid.preview

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.ceil

/** An app-owned wallpaper frame, never a screenshot or SystemUI capture. */
class WallpaperFrame(val sharp: Bitmap, val soft: Bitmap) {
    companion object {
        // Compute the Gaussian only on the app-owned source texture, not on UI or key labels.
        // A caller can publish updated WallpaperFrame instances for a moving background.
        fun fromBitmap(bitmap: Bitmap): WallpaperFrame {
            val w = 540
            val h = max(1, (bitmap.height.toFloat()/bitmap.width*w).roundToInt())
            val src = Bitmap.createScaledBitmap(bitmap,w,h,true)
            val sigma = ReferenceSpec.BLUR_REFERENCE_PX * w / ReferenceSpec.REFERENCE_PX
            val radius = ceil(3f*sigma).toInt()
            val kernel = FloatArray(2*radius+1){ i ->
                val d=(i-radius).toFloat()
                exp(-(d*d)/(2f*sigma*sigma))
            }
            val total=kernel.sum()
            for(i in kernel.indices) kernel[i]/=total
            val pixels=IntArray(w*h)
            src.getPixels(pixels,0,w,0,0,w,h)
            val temp=IntArray(pixels.size)
            val result=IntArray(pixels.size)
            fun pass(input:IntArray,output:IntArray,horizontal:Boolean) {
                for(y in 0 until h) for(x in 0 until w) {
                    var rr=0f;var gg=0f;var bb=0f
                    for(k in -radius..radius) {
                        val xx=if(horizontal)(x+k).coerceIn(0,w-1) else x
                        val yy=if(horizontal)y else (y+k).coerceIn(0,h-1)
                        val c=input[yy*w+xx];val a=kernel[k+radius]
                        rr+=Color.red(c)*a;gg+=Color.green(c)*a;bb+=Color.blue(c)*a
                    }
                    output[y*w+x]=Color.rgb(rr.roundToInt().coerceIn(0,255),
                        gg.roundToInt().coerceIn(0,255),bb.roundToInt().coerceIn(0,255))
                }
            }
            pass(pixels,temp,true);pass(temp,result,false)
            val soft=Bitmap.createBitmap(result,w,h,Bitmap.Config.ARGB_8888)
            return WallpaperFrame(src,soft)
        }
        fun demo(): WallpaperFrame {
            val w=540;val h=1208
            val image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
            val c=Canvas(image);c.drawColor(0xff322a3c.toInt())
            val p=Paint(Paint.ANTI_ALIAS_FLAG)
            fun light(x:Float,y:Float,r:Float,color:Int) {
                p.shader=RadialGradient(x*w,y*h,r*w,intArrayOf(color,color and 0x00ffffff),null,Shader.TileMode.CLAMP)
                c.drawRect(0f,0f,w.toFloat(),h.toFloat(),p)
            }
            light(0.20f,0.17f,0.94f,0xff576f83.toInt())
            light(0.88f,0.40f,0.80f,0xffa28b84.toInt())
            light(0.54f,0.61f,0.55f,0xffcb8394.toInt())
            light(0.15f,0.73f,0.46f,0xffd4aa8d.toInt())
            light(0.78f,0.94f,0.74f,0xff52486c.toInt())
            return fromBitmap(image)
        }
    }
}

private const val BACKGROUND = """
uniform shader sharp;
uniform shader soft;
uniform float2 texSize;
uniform float2 screenSize;
uniform float reveal;
uniform float scrim;
float2 coord(float2 p) {
    float s=max(screenSize.x/texSize.x,screenSize.y/texSize.y);
    return (p-(screenSize-texSize*s)*0.5)/s;
}
half4 main(float2 p) {
    float2 uv=coord(p);
    half3 color=mix(sharp.eval(uv).rgb,soft.eval(uv).rgb,half(reveal));
    return half4(color*half(1.0-scrim*reveal),1.0);
}
"""

/*
 * Adaptation of the supplied GlassUiPillDrawable.kt PILL_LIQUID_GLASS_AGSL:
 * round-box signed distance + numerical normal, domeSlope/domeNorm,
 * inward dispMag, two backdrop textures, optional RGB dispersion and bevel.
 * The white tint and upper-rim lighting are changed to the measured passcode material.
 */
private const val GLASS = """
uniform shader sharp;
uniform shader soft;
uniform float2 texSize;
uniform float2 screenSize;
uniform float2 origin;
uniform float2 halfBox;
uniform float corner;
uniform float unit;
uniform float press;
uniform float tint;
uniform float strength;
uniform float liquid;
uniform float dispersion;
uniform float softness;
uniform float specWidth;
uniform float scrim;
uniform float ring;
uniform float contrast;
float sdRoundBox(float2 p,float2 b,float r) {
    float2 q=abs(p)-b+r;
    return min(max(q.x,q.y),0.0)+length(max(q,0.0))-r;
}
float2 coord(float2 p) {
    float s=max(screenSize.x/texSize.x,screenSize.y/texSize.y);
    return (p-(screenSize-texSize*s)*0.5)/s;
}
float3 sampleSharp(float2 p) { return float3(sharp.eval(coord(p)).rgb); }
float3 sampleSoft(float2 p) { return float3(soft.eval(coord(p)).rgb); }
half4 main(float2 frag) {
    float2 p=frag-halfBox;
    float d=sdRoundBox(p,halfBox,corner);
    float inside=1.0-smoothstep(-0.65,0.65,d);
    if(ring>0.5 && d>0.8) return half4(0.0);
    if(d>0.65) {
        float sh=sdRoundBox(p-float2(0.0,1.5*unit),halfBox,corner);
        float a=0.12*contrast*exp(-max(sh,0.0)/max(1.0,2.2*unit));
        return half4(0.0,0.0,0.0,half(a));
    }
    float distIn=max(-d,0.0);
    float e=max(0.5,0.33*unit);
    float2 g=float2(sdRoundBox(p+float2(e,0.0),halfBox,corner)-sdRoundBox(p-float2(e,0.0),halfBox,corner),
                    sdRoundBox(p+float2(0.0,e),halfBox,corner)-sdRoundBox(p-float2(0.0,e),halfBox,corner));
    float2 n=length(g)>0.0001?normalize(g):float2(0.0,-1.0);
    float minHalf=min(halfBox.x,halfBox.y);
    float bevel=max(0.8,min(minHalf*0.50,clamp(minHalf*0.50,3.5*unit,10.5*unit)));
    float t=clamp(distIn/bevel,0.0,1.0);
    float band=1.0-t;
    float domeSlope=pow(band,1.45)/sqrt(t*(2.0-t)+0.14);
    float domeNorm=clamp(domeSlope*0.3742,0.0,1.0);
    float dispMag=bevel*(1.25+0.85*strength)*(0.45+0.55*liquid)*domeNorm;
    // Concave edge displacement plus subtle whole-body magnification.
    float2 samplePos=origin+frag-n*dispMag-p*0.035;
    float3 c=sampleSoft(samplePos);
    float frostMask=smoothstep(0.18,0.78,t);
    c=mix(sampleSharp(samplePos),c,0.86+0.12*softness*frostMask);
    float arc=sin(3.14159265*t);
    float split=min(bevel*0.22,4.2*unit)*dispersion*arc;
    c.r=mix(c.r,sampleSoft(samplePos-n*split).r,0.62*arc);
    c.b=mix(c.b,sampleSoft(samplePos+n*split).b,0.62*arc);
    float luma=dot(c,float3(0.2126,0.7152,0.0722));
    c=clamp(mix(float3(luma),c,1.18),0.0,1.0)*(1.0-scrim);
    c=mix(c,float3(1.0),tint*contrast);
    float rim=1.0-smoothstep(0.0,max(1.0,minHalf*specWidth),distIn);
    float upper=pow(clamp(-n.y,0.0,1.0),1.7);
    float lower=pow(clamp(n.y,0.0,1.0),1.4);
    c=clamp(c+rim*upper*0.23*contrast,0.0,1.0);
    c*=1.0-rim*lower*0.15*contrast;
    // Touch modifies only brightness, not the geometry or optical center.
    c=mix(c,float3(1.0),0.83*press);
    if(ring>0.5) {
        float stroke=max(0.8,0.75*unit);
        float a=inside*(1.0-smoothstep(stroke,stroke+0.8,distIn))*0.25;
        float3 rimColor=mix(c,float3(1.0),0.78);
        return half4(half3(rimColor*a),half(a));
    }
    return half4(half3(c*inside),half(inside));
}
"""

/** Each shape owns its RuntimeShader so recorded draw calls never share mutable uniforms. */
internal class GlassRenderer(private val frame: WallpaperFrame, private val isBackground: Boolean = false) {
    private val shader=RuntimeShader(if(isBackground)BACKGROUND else GLASS)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader=this@GlassRenderer.shader }
    init {
        fun texture(b:Bitmap)=BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply {
            setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        }
        shader.setInputShader("sharp",texture(frame.sharp))
        shader.setInputShader("soft",texture(frame.soft))
        shader.setFloatUniform("texSize",frame.sharp.width.toFloat(),frame.sharp.height.toFloat())
        shader.setFloatUniform("scrim",ReferenceSpec.SCRIM)
    }
    fun background(canvas:Canvas,w:Float,h:Float,reveal:Float) {
        shader.setFloatUniform("screenSize",w,h)
        shader.setFloatUniform("reveal",reveal.coerceIn(0f,1f))
        canvas.drawRect(0f,0f,w,h,paint)
    }
    fun shape(canvas:Canvas,w:Float,h:Float,x:Float,y:Float,screenW:Float,screenH:Float,
              unit:Float,press:Float,ring:Boolean=false,contrast:Float=1f) {
        if(w<=0f||h<=0f)return
        shader.setFloatUniform("screenSize",screenW,screenH)
        shader.setFloatUniform("origin",x,y)
        shader.setFloatUniform("halfBox",w/2f,h/2f)
        shader.setFloatUniform("corner",minOf(w,h)/2f)
        shader.setFloatUniform("unit",unit)
        shader.setFloatUniform("press",press.coerceIn(0f,1f))
        shader.setFloatUniform("tint",ReferenceSpec.GLASS_TINT)
        shader.setFloatUniform("strength",ReferenceSpec.REFRACTION)
        shader.setFloatUniform("liquid",ReferenceSpec.LIQUID)
        shader.setFloatUniform("dispersion",ReferenceSpec.DISPERSION)
        shader.setFloatUniform("softness",ReferenceSpec.BODY_SOFTNESS)
        shader.setFloatUniform("specWidth",ReferenceSpec.SPECULAR_RADIUS)
        shader.setFloatUniform("ring",if(ring)1f else 0f)
        shader.setFloatUniform("contrast",contrast)
        val edge=if(ring)1f else 7f*unit
        canvas.drawRect(-edge,-edge,w+edge,h+edge,paint)
    }
}
