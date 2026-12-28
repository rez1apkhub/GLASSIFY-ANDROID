package com.example.wallpaperapp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.HandlerThread
import android.service.wallpaper.WallpaperService
import android.util.AtomicFile
import android.view.SurfaceHolder
import org.json.JSONArray
import java.io.File
import kotlin.math.max

/** Static page images, drawn only on surface/visibility/launcher offset changes. */
class GlassifyWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = GlassEngine()
    inner class GlassEngine : Engine() {
        private val thread=HandlerThread("GlassifyWallpaper").apply {start()}
        private val handler=Handler(thread.looper)
        @Volatile private var visible=false
        @Volatile private var ready=false
        @Volatile private var offset=0f
        @Volatile private var destroyed=false
        private var bitmap:Bitmap?=null
        private var fileName=""
        private val drawTask=Runnable { drawPage() }
        override fun onCreate(holder:SurfaceHolder) {
            super.onCreate(holder)
            setOffsetNotificationsEnabled(true)
            setTouchEventsEnabled(false)
        }
        override fun onVisibilityChanged(isVisible:Boolean){visible=isVisible;if(isVisible)schedule()else handler.removeCallbacks(drawTask)}
        override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){super.onSurfaceChanged(holder,format,width,height);ready=true;schedule()}
        override fun onSurfaceDestroyed(holder:SurfaceHolder){ready=false;handler.removeCallbacks(drawTask);super.onSurfaceDestroyed(holder)}
        override fun onOffsetsChanged(xOffset:Float,yOffset:Float,xOffsetStep:Float,yOffsetStep:Float,xPixelOffset:Int,yPixelOffset:Int){
            offset=if(xOffset.isFinite() && xOffset>=0f)xOffset.coerceIn(0f,1f)else 0f;schedule()
        }
        private fun schedule(){if(!destroyed && ready && visible){handler.removeCallbacks(drawTask);handler.post(drawTask)}}
        private fun drawPage(){
            if(destroyed || !ready || !visible)return
            val root=File(filesDir,"glassify-live")
            try {
                val files=JSONArray(String(AtomicFile(File(root,"pages.json")).readFully(),Charsets.UTF_8))
                if(files.length()==0)return
                val name=files.getString(RegionGeometry.page(offset,files.length()))
                if(name!=fileName || bitmap==null) {
                    val next=BitmapFactory.decodeFile(File(root,name).absolutePath) ?: return
                    bitmap?.recycle();bitmap=next;fileName=name
                }
                val bmp=bitmap ?: return
                if(!ready || !visible || destroyed)return
                val holder=surfaceHolder
                val canvas=holder.lockCanvas() ?: return
                try {
                    canvas.drawColor(Color.BLACK)
                    val w=canvas.width.toFloat();val h=canvas.height.toFloat()
                    val scale=max(w/bmp.width,h/bmp.height)
                    val sw=bmp.width*scale;val sh=bmp.height*scale
                    canvas.drawBitmap(bmp,null,RectF((w-sw)/2,(h-sh)/2,(w+sw)/2,(h+sh)/2),Paint(Paint.FILTER_BITMAP_FLAG))
                }finally{holder.unlockCanvasAndPost(canvas)}
            }catch(_:Exception){ /* surface can disappear during launcher transition */ }
            catch(_:OutOfMemoryError){bitmap?.recycle();bitmap=null;fileName=""}
        }
        override fun onDestroy(){
            destroyed=true;ready=false;handler.removeCallbacks(drawTask)
            handler.post {bitmap?.recycle();bitmap=null;thread.quitSafely()}
            super.onDestroy()
        }
    }
}
