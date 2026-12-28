package com.example.wallpaperapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Phone(
    val brand: String,
    val model: String,
    val width: Int,
    val height: Int,
    val custom: Boolean = false
) {
    val label: String get() = "$brand $model"
}

enum class RegionKind { ICON, WIDGET, DOCK, CUSTOM }
enum class IconShape(val label: String) {
    AUTO("Auto"), CIRCLE("Circle"), SQUIRCLE("Squircle"), ROUNDED("Rounded"),
    RECTANGLE("Rectangle"), OVAL("Oval"), CAPSULE("Capsule"), DIAMOND("Diamond"),
    HEXAGON("Hexagon"), TRIANGLE("Triangle"), STAR("Star"), HEART("Heart"), FREEHAND("Freehand")
}
enum class GlassStyle(val label: String) { FROSTED("Frosted"), CLEAR("Clear"), DARK("Dark"), NEON("Neon"), BLUR("Blur only") }
data class Point(val x: Float, val y: Float)
data class GlassSettings(
    val style: GlassStyle = GlassStyle.FROSTED,
    val blur: Float = .6f, val opacity: Float = .25f,
    val border: Float = .55f, val shadow: Float = .45f, val glow: Float = .15f,
    val tint: Int = -1, val rotation: Float = 0f, val corner: Float = .25f
)
data class Region(
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    val kind: RegionKind, val shape: IconShape, val enabled: Boolean = true,
    val id: String = java.util.UUID.randomUUID().toString(),
    val settings: GlassSettings? = null,
    val points: List<Point> = emptyList()
) {
    fun withBox(box: FloatArray) = copy(left=box[0],top=box[1],right=box[2],bottom=box[3])
}
data class ScreenPage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val reference: String? = null,
    val wallpaper: String? = null,
    val seed: Int = 1,
    val regions: List<Region> = emptyList(),
    val settings: GlassSettings = GlassSettings(),
    val sensitivity: Float = .5f
)
data class StudioProject(val phone: Phone? = null, val active: Int = 0,
    val pages: List<ScreenPage> = (1..4).map { ScreenPage(name="Screen $it", seed=it) })

/** Bundled phone list (assets/phones.json) + user-er manually add kora model. */
class PhoneRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("phones", Context.MODE_PRIVATE)

    private fun builtIn(): List<Phone> {
        val text = appContext.assets.open("phones.json").bufferedReader().use { it.readText() }
        val brands = JSONArray(text)
        val list = mutableListOf<Phone>()
        for (i in 0 until brands.length()) {
            val b = brands.getJSONObject(i)
            val brand = b.getString("brand")
            val models = b.getJSONArray("models")
            for (j in 0 until models.length()) {
                val m = models.getJSONArray(j)
                list.add(Phone(brand, m.getString(0), m.getInt(1), m.getInt(2)))
            }
        }
        return list
    }

    private fun custom(): List<Phone> {
        val text = prefs.getString("custom", null) ?: return emptyList()
        val arr = JSONArray(text)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Phone(o.getString("brand"), o.getString("model"), o.getInt("w"), o.getInt("h"), custom = true)
        }
    }

    fun all(): List<Phone> = builtIn() + custom()

    fun addCustom(phone: Phone) {
        val arr = JSONArray()
        (custom() + phone.copy(custom = true)).forEach {
            arr.put(
                JSONObject()
                    .put("brand", it.brand)
                    .put("model", it.model)
                    .put("w", it.width)
                    .put("h", it.height)
            )
        }
        prefs.edit().putString("custom", arr.toString()).apply()
    }
}
