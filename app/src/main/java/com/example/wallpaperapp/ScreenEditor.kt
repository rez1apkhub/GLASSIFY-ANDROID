package com.example.wallpaperapp

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenEditor(store:StudioStore,phone:Phone,page:ScreenPage,onChange:(ScreenPage)->Unit,onBack:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val current by rememberUpdatedState(page)
    val update by rememberUpdatedState(onChange)
    var busy by remember {mutableStateOf(false)}
    var message by remember {mutableStateOf<String?>(null)}
    var selected by remember {mutableStateOf<String?>(null)}
    var tool by remember {mutableStateOf(MarkTool.SELECT)}
    var shape by remember {mutableStateOf(IconShape.ROUNDED)}
    var kind by remember {mutableStateOf(RegionKind.ICON)}
    var resultMode by remember {mutableStateOf(false)}
    var reference by remember {mutableStateOf<Bitmap?>(null)}
    var rendered by remember {mutableStateOf<Bitmap?>(null)}
    var rendering by remember {mutableStateOf(false)}
    var askDetect by remember {mutableStateOf(false)}
    var askReplace by remember {mutableStateOf(false)}
    var askApply by remember {mutableStateOf(false)}
    val chosen=page.regions.find {it.id==selected}
    fun fail(e:Throwable){message=e.message ?: "Operation failed. Try a smaller photo."}
    fun job(block:suspend ()->Unit){
        if(busy)return
        scope.launch {
            busy=true;message=null
            try {block()}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){fail(e)}catch(e:OutOfMemoryError){message="Not enough memory. Try a smaller image."}
            finally {busy=false}
        }
    }
    fun replace(r:Region){
        val p=current
        val found=p.regions.any{it.id==r.id}
        if(!found && p.regions.size>=120){message="Maximum 120 areas per screen.";return}
        update(p.copy(regions=if(found)p.regions.map{if(it.id==r.id)r else it}else p.regions+r))
    }
    fun detect(){
        val p=current
        if(p.reference==null){message="Import a home screen screenshot first.";return}
        job{
            val found=withContext(Dispatchers.Default){
                val b=store.image(p.reference) ?: error("Screenshot missing")
                try{IconDetector.detect(b,p.sensitivity)}finally{b.recycle()}
            }
            update(current.copy(regions=found));selected=null;resultMode=false;tool=MarkTool.SELECT
            message="Detected ${found.size} candidate areas. Correct any missed or incorrect areas manually."
        }
    }
    val refPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)job{
            val name=withContext(Dispatchers.IO){store.import(uri,true)}
            val p=current
            val found=withContext(Dispatchers.Default){
                val b=store.image(name) ?: error("Screenshot missing")
                try{IconDetector.detect(b,p.sensitivity)}finally{b.recycle()}
            }
            update(p.copy(reference=name,regions=found));selected=null;resultMode=false
            message="Detected ${found.size} candidate areas. Tap a region to customize it, or draw missing areas."
        }
    }
    val photoPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)job {
            val name=withContext(Dispatchers.IO){store.import(uri,false)}
            update(current.copy(wallpaper=name));resultMode=true
        }
    }
    LaunchedEffect(page.reference){
        reference=null
        try{reference=withContext(Dispatchers.IO){store.image(page.reference)}}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){fail(e)}
    }
    LaunchedEffect(page,resultMode,busy){
        if(!resultMode||busy){rendering=false;return@LaunchedEffect}
        rendering=true
        try{delay(180);rendered=withContext(Dispatchers.Default){StudioOutput.render(store,page,phone,900)}}
        catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){fail(e)}catch(e:OutOfMemoryError){message="Preview memory limit reached."}
        finally{rendering=false}
    }
    BackHandler(enabled=busy){}
    val ratio=phone.width/phone.height.toFloat()
    val refRatio=reference?.let{it.width/it.height.toFloat()} ?: ratio
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            OutlinedButton(onClick=onBack,enabled=!busy){Text("Screens")}
            Spacer(Modifier.width(12.dp))
            Column {Text(page.name,style=MaterialTheme.typography.headlineSmall);Text("${phone.width} × ${phone.height} • ${page.regions.count{it.enabled}} active areas")}
        }
        Card(Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("1 · Reference & wallpaper",style=MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Button(onClick={if(page.reference!=null||page.regions.isNotEmpty())askReplace=true else refPicker.launch(arrayOf("image/*"))},enabled=!busy,modifier=Modifier.weight(1f)){Text(if(page.reference==null)"Import screenshot" else "Replace screenshot")}
                    OutlinedButton(onClick={photoPicker.launch(arrayOf("image/*"))},enabled=!busy,modifier=Modifier.weight(1f)){Text(if(page.wallpaper==null)"Choose wallpaper" else "Replace wallpaper")}
                }
                Text("Screenshot is a guide only. The wallpaper image is rendered without screenshot icons.")
                if(page.wallpaper==null)Text("Background: generated gradient (choose a photo to replace).")
                else Text("Background: imported photo")
                TextButton(onClick={update(current.copy(wallpaper=null,seed=current.seed+1));resultMode=true},enabled=!busy){Text("Use gradient background")}
                if(reference!=null && abs(refRatio-ratio)/ratio>.06f)Text("Screenshot and phone aspect ratios differ; alignment may change on the launcher.",color=MaterialTheme.colorScheme.error)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FilterChip(!resultMode,{resultMode=false},label={Text("Mark regions")})
                    FilterChip(resultMode,{resultMode=true},label={Text("Glass preview")})
                }
            }
        }
        if(resultMode){
            Box(Modifier.fillMaxWidth(.72f).aspectRatio(ratio).align(Alignment.CenterHorizontally).background(Color(0xff182034)),contentAlignment=Alignment.Center){
                rendered?.let{Image(it.asImageBitmap(),"Glassified wallpaper preview",Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)}
                if(rendering||busy)CircularProgressIndicator()
            }
        }else {
            RegionCanvas(reference,refRatio,page,selected,tool,shape,kind,{selected=it},{replace(it)},Modifier.fillMaxWidth(.72f).align(Alignment.CenterHorizontally))
            Text(if(reference==null)"Draw on the blank reference, or import the exact screenshot." else "Cyan: icons · pink: other regions · gold: selected")
            LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){items(MarkTool.values().toList()){t->FilterChip(tool==t,{tool=t},label={Text(t.label)})}}
            if(tool==MarkTool.SHAPE){
                LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){items(IconShape.values().filter{it!=IconShape.AUTO&&it!=IconShape.FREEHAND}){s->FilterChip(shape==s,{shape=s},label={Text(s.label)})}}
                LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){items(RegionKind.values().toList()){k->FilterChip(kind==k,{kind=k},label={Text(k.name.lowercase().replaceFirstChar{it.uppercase()})})}}
                Text("Drag diagonally to create the selected shape.")
            }else if(tool==MarkTool.FREEHAND)Text("Trace the outline of a custom blur area; it closes when you release.")
            else Text("Tap an area to select it. Drag inside it to move it; use the size controls below.")
            if(page.reference!=null){
                Text("Detection sensitivity")
                Slider(value=page.sensitivity,onValueChange={update(current.copy(sensitivity=it))})
                OutlinedButton(onClick={askDetect=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Re-detect icons & widgets")}
            }
        }
        if(page.regions.isNotEmpty()){
            Text("2 · Individual area",style=MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                items(page.regions){r->
                    FilterChip(selected==r.id,{selected=r.id;tool=MarkTool.SELECT},label={Text("${page.regions.indexOf(r)+1} · ${r.kind.name.lowercase()}${if(!r.enabled)" (off)" else ""}")})
                }
            }
        }
        if(chosen!=null){
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text("Selected area",style=MaterialTheme.typography.titleMedium)
                    val cfg=chosen.settings ?: page.settings
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(onClick={replace(chosen.copy(enabled=!chosen.enabled))}){Text(if(chosen.enabled)"Hide" else "Enable")}
                        OutlinedButton(onClick={
                            val moved=chosen.withBox(RegionGeometry.move(chosen.left,chosen.top,chosen.right,chosen.bottom,.035f,.035f)).copy(id=java.util.UUID.randomUUID().toString())
                            replace(moved);if(current.regions.size<120)selected=moved.id
                        }){Text("Duplicate")}
                        TextButton(onClick={update(current.copy(regions=current.regions.filter{it.id!=chosen.id}));selected=null}){Text("Delete")}
                    }
                    Text("Shape")
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        items(IconShape.values().filter{it!=IconShape.AUTO&&(it!=IconShape.FREEHAND||chosen.points.size>=3)}){s->
                            FilterChip(chosen.shape==s,{replace(chosen.copy(shape=s))},label={Text(s.label)})
                        }
                    }
                    Text("Position & size")
                    ValueSlider("Horizontal",chosen.left,0f..(1f-(chosen.right-chosen.left)).coerceAtLeast(.001f)){x->
                        replace(chosen.withBox(RegionGeometry.move(chosen.left,chosen.top,chosen.right,chosen.bottom,x-chosen.left,0f)))
                    }
                    ValueSlider("Vertical",chosen.top,0f..(1f-(chosen.bottom-chosen.top)).coerceAtLeast(.001f)){y->
                        replace(chosen.withBox(RegionGeometry.move(chosen.left,chosen.top,chosen.right,chosen.bottom,0f,y-chosen.top)))
                    }
                    ValueSlider("Width",chosen.right-chosen.left,.02f..maxOf(.021f,1f-chosen.left)){w->replace(chosen.withBox(RegionGeometry.box(chosen.left,chosen.top,chosen.left+w,chosen.bottom)))}
                    ValueSlider("Height",chosen.bottom-chosen.top,.02f..maxOf(.021f,1f-chosen.top)){h->replace(chosen.withBox(RegionGeometry.box(chosen.left,chosen.top,chosen.right,chosen.top+h)))}
                    Text("Individual glass style")
                    StyleControls(cfg){replace(chosen.copy(settings=it))}
                    TextButton(onClick={replace(chosen.copy(settings=null))}){Text("Use screen default style")}
                }
            }
        }
        Card(Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("3 · Screen-wide glass style",style=MaterialTheme.typography.titleMedium)
                Text("Applies to areas without their own style.")
                StyleControls(page.settings){update(current.copy(settings=it))}
                OutlinedButton(onClick={update(current.copy(regions=current.regions.map{it.copy(settings=null)}))},enabled=page.regions.any{it.settings!=null}){Text("Reset all areas to screen style")}
            }
        }
        Card(Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("4 · Export or apply",style=MaterialTheme.typography.titleMedium)
                Button(onClick={resultMode=true},enabled=!resultMode&&!busy,modifier=Modifier.fillMaxWidth()){Text("Preview wallpaper")}
                Button(onClick={job{
                    val ok=withContext(Dispatchers.IO){StudioOutput.export(context,store,current,phone)}
                    message=if(ok)"PNG saved in Pictures/Glassify." else "Export failed."
                }},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Export this screen (PNG)")}
                OutlinedButton(onClick={askApply=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Apply as static wallpaper")}
                Text("Static Home wallpaper applies to the launcher globally. Use Multi-screen Live mode on the Screens page for page switching.")
            }
        }
        if(busy)CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        message?.let{Text(it,color=MaterialTheme.colorScheme.primary);TextButton(onClick={message=null}){Text("Dismiss")}}
    }
    if(askReplace)AlertDialog(onDismissRequest={askReplace=false},title={Text("Replace screenshot and markings?")},text={Text("Choosing a new screenshot replaces the existing region list for this screen. Its wallpaper and default style are preserved.")},confirmButton={TextButton(onClick={askReplace=false;refPicker.launch(arrayOf("image/*"))}){Text("Choose screenshot")}},dismissButton={TextButton(onClick={askReplace=false}){Text("Cancel")}})
    if(askDetect)AlertDialog(onDismissRequest={askDetect=false},title={Text("Replace the region list?")},text={Text("Re-detection replaces existing manual and detected markings for this screen.")},confirmButton={TextButton(onClick={askDetect=false;detect()}){Text("Detect again")}},dismissButton={TextButton(onClick={askDetect=false}){Text("Cancel")}})
    if(askApply)AlertDialog(onDismissRequest={askApply=false},title={Text("Apply this screen everywhere?")},text={Column {
        Text("Android static wallpaper cannot be set per launcher page.")
        WallpaperTarget.values().forEach{target->TextButton(onClick={askApply=false;job{
            val p=current
            withContext(Dispatchers.IO){val out=StudioOutput.render(store,p,phone);try{WallpaperHelper.set(context,out,target).getOrThrow()}finally{out.recycle()}}
            message="Wallpaper sent to Android."
        }}){Text(target.name.lowercase().replaceFirstChar{it.uppercase()})}}
    }},confirmButton={},dismissButton={TextButton(onClick={askApply=false}){Text("Cancel")}})
}
@Composable
fun ValueSlider(label:String,value:Float,range:ClosedFloatingPointRange<Float> = 0f..1f,changing:(Float)->Unit) {
    Text("$label  ${if(range.start<0) value.roundToInt().toString()+"°" else (value*100).roundToInt().toString()+"%"}",style=MaterialTheme.typography.bodyMedium)
    Slider(value=value.coerceIn(range.start,range.endInclusive),onValueChange=changing,valueRange=range)
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleControls(s:GlassSettings,onChange:(GlassSettings)->Unit){
    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){items(GlassStyle.values().toList()){style->
        FilterChip(s.style==style,{onChange(s.copy(style=style))},label={Text(style.label)})
    }}
    ValueSlider("Blur strength",s.blur){onChange(s.copy(blur=it))}
    if(s.style!=GlassStyle.BLUR){
        ValueSlider("Glass opacity",s.opacity){onChange(s.copy(opacity=it))}
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            items(listOf(-1,0xff78eaff.toInt(),0xffa695ff.toInt(),0xffff83c7.toInt(),0xffffd175.toInt(),0xff75f5a9.toInt(),0xff202737.toInt())){c->
                FilterChip(s.tint==c,{onChange(s.copy(tint=c))},label={Box(Modifier.size(24.dp).background(Color(c)))})
            }
        }
        ValueSlider("Border",s.border){onChange(s.copy(border=it))}
        ValueSlider("Shadow",s.shadow){onChange(s.copy(shadow=it))}
        ValueSlider("Glow",s.glow){onChange(s.copy(glow=it))}
    }
    ValueSlider("Corner radius",s.corner,0f..0.5f){onChange(s.copy(corner=it))}
    ValueSlider("Rotation",s.rotation,-180f..180f){onChange(s.copy(rotation=it))}
}
