package com.example.wallpaperapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.util.Random
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Wallpaper-er icon/widget-er jaiga-gulote blurry 3D glassmorphism tile boshay. */
object GlassRenderer {

    /** Photo ke target resolution-e center-crop (cover) kore. */
    fun coverCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val scale = max(w / src.width.toFloat(), h / src.height.toFloat())
        val sw = src.width * scale
        val sh = src.height * scale
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        Canvas(out).drawBitmap(
            src, null,
            RectF((w - sw) / 2f, (h - sh) / 2f, (w + sw) / 2f, (h + sh) / 2f),
            paint
        )
        return out
    }

    /** Photo na dile abstract gradient background banay. */
    fun gradientBackground(w: Int, h: Int, seed: Int): Bitmap {
        val rnd = Random(seed.toLong() * 7919L)
        val baseHue = rnd.nextFloat() * 360f
        fun color(hueShift: Float, s: Float, v: Float, a: Int = 255): Int {
            val c = Color.HSVToColor(floatArrayOf((baseHue + hueShift + 360f) % 360f, s, v))
            return Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), color(0f, 0.8f, 0.55f), color(70f, 0.75f, 0.95f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        repeat(6) {
            val cx = rnd.nextFloat() * w
            val cy = rnd.nextFloat() * h
            val radius = w * (0.35f + rnd.nextFloat() * 0.5f)
            val shift = (rnd.nextFloat() - 0.5f) * 160f
            paint.shader = RadialGradient(
                cx, cy, radius,
                color(shift, 0.7f, 1f, 200),
                color(shift, 0.7f, 1f, 0),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, radius, paint)
        }
        return out
    }

    /** Shape path is shared by screenshot markings and final render. */
    fun regionPath(r: Region, width: Float, height: Float, style: GlassSettings): Path {
        val rect = RectF(r.left*width, r.top*height, r.right*width, r.bottom*height)
        val side = min(rect.width(),rect.height())
        val path = Path()
        val shape = if (r.shape == IconShape.AUTO) IconShape.ROUNDED else r.shape
        fun polygon(n: Int, inner: Float = 1f) {
            val count = if (inner < 1f) n*2 else n
            repeat(count) { i ->
                val angle = -Math.PI/2 + 2*Math.PI*i/count
                val scale = if (i%2==1) inner else 1f
                val x = rect.centerX() + (kotlin.math.cos(angle)*rect.width()*.5*scale).toFloat()
                val y = rect.centerY() + (kotlin.math.sin(angle)*rect.height()*.5*scale).toFloat()
                if(i==0) path.moveTo(x,y) else path.lineTo(x,y)
            }
            path.close()
        }
        when(shape) {
            IconShape.CIRCLE -> path.addCircle(rect.centerX(),rect.centerY(),side/2,Path.Direction.CW)
            IconShape.OVAL -> path.addOval(rect,Path.Direction.CW)
            IconShape.RECTANGLE -> path.addRect(rect,Path.Direction.CW)
            IconShape.CAPSULE -> path.addRoundRect(rect,side/2,side/2,Path.Direction.CW)
            IconShape.DIAMOND -> polygon(4)
            IconShape.HEXAGON -> polygon(6)
            IconShape.TRIANGLE -> polygon(3)
            IconShape.STAR -> polygon(5,.45f)
            IconShape.HEART -> {
                val x=rect.left; val y=rect.top; val w=rect.width(); val h=rect.height()
                path.moveTo(x+w*.5f,y+h*.96f)
                path.cubicTo(x-w*.10f,y+h*.53f,x-w*.02f,y+h*.05f,x+w*.25f,y+h*.07f)
                path.cubicTo(x+w*.37f,y+h*.05f,x+w*.46f,y+h*.16f,x+w*.5f,y+h*.27f)
                path.cubicTo(x+w*.54f,y+h*.16f,x+w*.63f,y+h*.05f,x+w*.75f,y+h*.07f)
                path.cubicTo(x+w*1.02f,y+h*.05f,x+w*1.10f,y+h*.53f,x+w*.5f,y+h*.96f)
                path.close()
            }
            IconShape.FREEHAND -> if(r.points.size >= 3) {
                r.points.forEachIndexed { i,p ->
                    val x=rect.left+p.x*rect.width();val y=rect.top+p.y*rect.height()
                    if(i==0)path.moveTo(x,y) else path.lineTo(x,y)
                };path.close()
            } else path.addRoundRect(rect,side*.2f,side*.2f,Path.Direction.CW)
            IconShape.SQUIRCLE -> {
                val x=rect.left;val y=rect.top;val w=rect.width();val h=rect.height()
                path.moveTo(x+w*.5f,y)
                path.cubicTo(x+w*.93f,y,x+w,y+h*.07f,x+w,y+h*.5f)
                path.cubicTo(x+w,y+h*.93f,x+w*.93f,y+h,x+w*.5f,y+h)
                path.cubicTo(x+w*.07f,y+h,x,y+h*.93f,x,y+h*.5f)
                path.cubicTo(x,y+h*.07f,x+w*.07f,y,x+w*.5f,y);path.close()
            }
            else -> path.addRoundRect(rect,side*style.corner,side*style.corner,Path.Direction.CW)
        }
        if(style.rotation!=0f) path.transform(android.graphics.Matrix().apply {
            setRotate(style.rotation,rect.centerX(),rect.centerY())
        })
        return path
    }

    fun render(base: Bitmap, regions: List<Region>, defaults: GlassSettings): Bitmap {
        val w=base.width; val h=base.height
        val out=base.copy(Bitmap.Config.ARGB_8888,true) ?: error("Cannot allocate output")
        val canvas=Canvas(out)
        val filtered=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val full=RectF(0f,0f,w.toFloat(),h.toFloat())
        val cache=mutableMapOf<Int,Bitmap>()
        try {
            for(r in regions) {
                if(!r.enabled) continue
                val cfg=r.settings ?: defaults
                val path=regionPath(r,w.toFloat(),h.toFloat(),cfg)
                val b=RectF();path.computeBounds(b,true)
                if(b.isEmpty) continue
                val clear=cfg.style==GlassStyle.CLEAR
                val only=cfg.style==GlassStyle.BLUR
                val neon=cfg.style==GlassStyle.NEON
                val strength=if(clear) cfg.blur*.15f else cfg.blur
                val level=(strength.coerceIn(0f,1f)*8).roundToInt()
                val source=if(level==0) base else cache.getOrPut(level){ blurredSmall(base,level/8f) }
                if(!only && cfg.shadow>0f) {
                    val shadow=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color=Color.argb((cfg.shadow*28).roundToInt(),0,0,0)
                        setShadowLayer(max(1f,w*.012f*cfg.shadow),0f,w*.006f,Color.argb((cfg.shadow*170).roundToInt(),0,0,0))
                    }
                    canvas.drawPath(path,shadow)
                }
                canvas.save()
                canvas.clipPath(path)
                canvas.drawBitmap(source,null,full,filtered)
                if(!only) {
                    val tint=if(cfg.style==GlassStyle.DARK) Color.rgb(12,18,32) else cfg.tint
                    val alpha=(cfg.opacity*255).roundToInt().coerceIn(0,255)
                    fun withAlpha(a:Int)=Color.argb(a.coerceIn(0,255),Color.red(tint),Color.green(tint),Color.blue(tint))
                    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { shader=LinearGradient(b.left,b.top,b.right,b.bottom,
                        withAlpha((alpha*1.4f).toInt()),withAlpha((alpha*.45f).toInt()),Shader.TileMode.CLAMP) }
                    canvas.drawPath(path,paint)
                }
                canvas.restore()
                if(!only && cfg.glow>0f) {
                    val glow=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style=Paint.Style.STROKE
                        strokeWidth=max(1f,w*.003f)*cfg.glow
                        color=Color.argb((cfg.glow*170).roundToInt(),Color.red(cfg.tint),Color.green(cfg.tint),Color.blue(cfg.tint))
                        setShadowLayer(w*.015f*cfg.glow,0f,0f,color)
                    }
                    canvas.drawPath(path,glow)
                }
                if(!only && cfg.border>0f) {
                    val border=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style=Paint.Style.STROKE;strokeWidth=max(1f,w*.0033f*cfg.border)
                        val a=(cfg.border*255).roundToInt().coerceIn(0,255)
                        val edge=if(neon) cfg.tint else Color.WHITE
                        shader=LinearGradient(b.left,b.top,b.right,b.bottom,intArrayOf(
                            Color.argb(a,Color.red(edge),Color.green(edge),Color.blue(edge)),
                            Color.argb(a/4,255,255,255),Color.argb(a*2/3,255,255,255)),
                            floatArrayOf(0f,.55f,1f),Shader.TileMode.CLAMP)
                    }
                    canvas.drawPath(path,border)
                }
            }
            return out
        } catch(t:Throwable) { out.recycle(); throw t }
        finally { cache.values.forEach {it.recycle()} }
    }
    private fun blurredSmall(src: Bitmap, strength: Float): Bitmap {
        val sw=max(1,src.width/6); val sh=max(1,src.height/6)
        val scaled=Bitmap.createScaledBitmap(src,sw,sh,true)
        val small=scaled.copy(Bitmap.Config.ARGB_8888,true) ?: error("Cannot allocate blur")
        if(scaled!==src)scaled.recycle()
        val px=IntArray(sw*sh);small.getPixels(px,0,sw,0,0,sw,sh)
        val radius=(1+7*strength.coerceIn(0f,1f)).roundToInt()
        repeat(3){boxBlur(px,sw,sh,radius)}
        small.setPixels(px,0,sw,0,0,sw,sh)
        return small
    }

    private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        blurPass(px, tmp, w, h, r, true)
        blurPass(tmp, px, w, h, r, false)
    }

    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val n = 2 * r + 1
        for (l in 0 until lines) {
            fun idx(i: Int): Int = if (horizontal) l * w + i else i * w + l
            var sr = 0
            var sg = 0
            var sb = 0
            for (k in -r..r) {
                val c = src[idx(k.coerceIn(0, len - 1))]
                sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c)
            }
            for (i in 0 until len) {
                dst[idx(i)] = Color.rgb(sr / n, sg / n, sb / n)
                val add = src[idx(min(len - 1, i + r + 1))]
                val rem = src[idx(max(0, i - r))]
                sr += Color.red(add) - Color.red(rem)
                sg += Color.green(add) - Color.green(rem)
                sb += Color.blue(add) - Color.blue(rem)
            }
        }
    }
}
