package com.example.wallpaperapp

import android.content.Context
import android.graphics.Bitmap
import android.util.AtomicFile
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.util.UUID

object StudioOutput {
    fun render(store:StudioStore,page:ScreenPage,phone:Phone,maxSide:Int=4320):Bitmap {
        val dims=RegionGeometry.boundedSize(phone.width,phone.height,maxSide,9000000)
        val photo=store.image(page.wallpaper)
        val base=try {
            if(photo!=null) GlassRenderer.coverCrop(photo,dims[0],dims[1])
            else GlassRenderer.gradientBackground(dims[0],dims[1],page.seed)
        } finally {photo?.recycle()}
        return try {GlassRenderer.render(base,page.regions,page.settings)} finally {base.recycle()}
    }
    fun export(context:Context,store:StudioStore,page:ScreenPage,phone:Phone):Boolean {
        val result=render(store,page,phone)
        try {return ImageUtils.saveToGallery(context,result,"GLASSIFY_"+page.name.replace(Regex("[^A-Za-z0-9_-]"),"_")+"_"+System.currentTimeMillis())!=null}
        finally {result.recycle()}
    }
    /** Publish complete generations only after all pages have been rendered. */
    fun prepareLive(context:Context,store:StudioStore,p:StudioProject) {
        val phone=requireNotNull(p.phone)
        val root=File(context.filesDir,"glassify-live").apply {mkdirs()}
        val gen=File(root,UUID.randomUUID().toString()).apply {mkdirs()}
        val manifest=AtomicFile(File(root,"pages.json"))
        val names=JSONArray()
        try {
            p.pages.forEachIndexed {i,page->
                val bitmap=render(store,page,phone,2560)
                try {
                    val file=File(gen,"page-${i+1}.jpg")
                    file.outputStream().use {if(!bitmap.compress(Bitmap.CompressFormat.JPEG,96,it))throw IOException("Live page write failed")}
                    names.put(gen.name+"/"+file.name)
                } finally {bitmap.recycle()}
            }
            val stream=manifest.startWrite()
            try {stream.write(names.toString().toByteArray(Charsets.UTF_8));manifest.finishWrite(stream)}
            catch(t:Throwable){manifest.failWrite(stream);throw t}
        } catch(t:Throwable){gen.deleteRecursively();throw t}
        root.listFiles()?.filter {it.isDirectory && it!=gen}?.forEach {it.deleteRecursively()}
    }
}
