package com.example.wallpaperapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

/** All screenshots and backgrounds stay inside app-private storage. */
class StudioStore(context: Context) {
    private val app = context.applicationContext
    val root = File(app.filesDir,"glassify-studio").apply { mkdirs() }
    private val state = AtomicFile(File(root,"project.json"))
    fun load(): StudioProject {
        if(!state.baseFile.exists()) return StudioProject()
        val json=JSONObject(String(state.readFully(),Charsets.UTF_8))
        val phone=json.optJSONObject("phone")?.let {Phone(it.getString("brand"),it.getString("model"),it.getInt("w"),it.getInt("h"),it.optBoolean("custom"))}
        val arr=json.getJSONArray("pages")
        val pages=(0 until arr.length()).map {readPage(arr.getJSONObject(it))}.take(12)
        require(pages.isNotEmpty())
        return StudioProject(phone,json.optInt("active").coerceIn(0,pages.lastIndex),pages)
    }
    @Synchronized fun save(p: StudioProject) {
        val phone=p.phone?.let {JSONObject().put("brand",it.brand).put("model",it.model).put("w",it.width).put("h",it.height).put("custom",it.custom)}
        val json=JSONObject().put("schema",1).put("active",p.active).put("phone",phone ?: JSONObject.NULL)
            .put("pages",JSONArray().apply {p.pages.forEach {put(writePage(it))}})
        val stream=state.startWrite()
        try {stream.write(json.toString().toByteArray(Charsets.UTF_8));state.finishWrite(stream)}
        catch(t:Throwable){state.failWrite(stream);throw t}
    }
    fun import(uri: Uri, reference: Boolean): String {
        val bmp=ImageUtils.decode(app,uri,if(reference) 1800 else 2560)
        val file=File(root,UUID.randomUUID().toString()+if(reference) ".png" else ".jpg")
        try {file.outputStream().use {out->
            if(!bmp.compress(if(reference)Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,96,out))throw IOException("Image write failed")
        };return file.name} catch(t:Throwable){file.delete();throw t} finally {bmp.recycle()}
    }
    fun image(name:String?):Bitmap? {
        if(name==null)return null
        require(name.matches(Regex("[a-f0-9-]+\\.(png|jpg)")))
        return BitmapFactory.decodeFile(File(root,name).absolutePath) ?: throw IOException("Saved image is missing")
    }
    fun removeUnused(p:StudioProject) {
        val keep=p.pages.flatMap {listOfNotNull(it.reference,it.wallpaper)}.toSet()
        root.listFiles()?.filter {it.isFile && it.name.matches(Regex("[a-f0-9-]+\\.(png|jpg)")) && it.name !in keep}?.forEach {it.delete()}
    }
    private fun settings(s:GlassSettings)=JSONObject().put("style",s.style.name).put("blur",s.blur).put("opacity",s.opacity)
        .put("border",s.border).put("shadow",s.shadow).put("glow",s.glow).put("tint",s.tint).put("rotation",s.rotation).put("corner",s.corner)
    private fun readSettings(j:JSONObject)=GlassSettings(
        GlassStyle.valueOf(j.optString("style","FROSTED")),unit(j,"blur",.6f),unit(j,"opacity",.25f),
        unit(j,"border",.55f),unit(j,"shadow",.45f),unit(j,"glow",.15f),
        j.optInt("tint",-1),j.optDouble("rotation",0.0).toFloat().coerceIn(-180f,180f),unit(j,"corner",.25f).coerceAtMost(.5f))
    private fun unit(j:JSONObject,k:String,v:Float)=RegionGeometry.clamp(j.optDouble(k,v.toDouble()).toFloat(),0f,1f)
    private fun writePage(p:ScreenPage)=JSONObject().put("id",p.id).put("name",p.name).put("reference",p.reference ?: JSONObject.NULL)
        .put("wallpaper",p.wallpaper ?: JSONObject.NULL).put("seed",p.seed).put("settings",settings(p.settings)).put("sensitivity",p.sensitivity)
        .put("regions",JSONArray().apply {p.regions.forEach {r->
            put(JSONObject().put("id",r.id).put("l",r.left).put("t",r.top).put("r",r.right).put("b",r.bottom)
                .put("kind",r.kind.name).put("shape",r.shape.name).put("enabled",r.enabled)
                .put("settings",r.settings?.let{settings(it)} ?: JSONObject.NULL)
                .put("points",JSONArray().apply{r.points.forEach{pt->put(JSONArray().put(pt.x).put(pt.y))}}))
        }})
    private fun readPage(j:JSONObject):ScreenPage {
        val rs=j.getJSONArray("regions")
        val regions=(0 until rs.length()).take(120).map {i->
            val r=rs.getJSONObject(i);val b=RegionGeometry.box(r.getDouble("l").toFloat(),r.getDouble("t").toFloat(),r.getDouble("r").toFloat(),r.getDouble("b").toFloat())
            val pts=r.optJSONArray("points") ?: JSONArray()
            Region(b[0],b[1],b[2],b[3],RegionKind.valueOf(r.getString("kind")),IconShape.valueOf(r.getString("shape")),r.optBoolean("enabled",true),r.getString("id"),
                r.optJSONObject("settings")?.let{readSettings(it)},(0 until pts.length()).take(500).map {k->val a=pts.getJSONArray(k);Point(RegionGeometry.clamp(a.getDouble(0).toFloat(),0f,1f),RegionGeometry.clamp(a.getDouble(1).toFloat(),0f,1f))})
        }
        return ScreenPage(j.getString("id"),j.getString("name"),
            if(j.isNull("reference"))null else j.getString("reference"),if(j.isNull("wallpaper"))null else j.getString("wallpaper"),
            j.optInt("seed",1),regions,readSettings(j.getJSONObject("settings")),unit(j,"sensitivity",.5f))
    }
}
