package com.example.wallpaperapp

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AppRoot() } }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val context=LocalContext.current
    val store=remember{StudioStore(context)}
    val repo=remember{PhoneRepository(context)}
    val initial=remember{runCatching{store.load()}}
    var project by remember{mutableStateOf(initial.getOrDefault(StudioProject()))}
    var loadFailed by remember{mutableStateOf(initial.isFailure)}
    var phoneSetup by remember{mutableStateOf(project.phone==null)}
    var editing by remember{mutableStateOf(false)}
    var saveStatus by remember{mutableStateOf("Saved locally")}
    LaunchedEffect(project,loadFailed){
        if(loadFailed)return@LaunchedEffect
        saveStatus="Saving…"
        val snapshot=project
        delay(220)
        try{withContext(Dispatchers.IO){store.save(snapshot)};saveStatus="Saved locally"}
        catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){saveStatus="Save error: ${e.message ?: "storage"}"}
    }
    BackHandler(enabled=editing || (phoneSetup && project.phone!=null)){
        if(editing)editing=false else phoneSetup=false
    }
    Scaffold(topBar={
        TopAppBar(title={
            Column {
                Text("GLASSIFY",style=MaterialTheme.typography.titleLarge)
                Text("Developed by Md. Rezwanul Islam",style=MaterialTheme.typography.labelSmall,color=Color(0xff238445))
            }
        })
    }){padding->
        Box(Modifier.fillMaxSize().padding(padding)){
            val phone=project.phone
            if(loadFailed){
                Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Text("Unable to read saved project",style=MaterialTheme.typography.headlineSmall)
                    Text("Existing project data has not been overwritten. Restore a backup or choose Reset to create a fresh project.")
                    var confirm by remember {mutableStateOf(false)}
                    OutlinedButton(onClick={confirm=true}){Text("Reset project")}
                    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Replace saved project?")},text={Text("This resets the saved screen designs.")},confirmButton={TextButton(onClick={project=StudioProject();loadFailed=false;phoneSetup=true;confirm=false}){Text("Reset")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancel")}})
                }
            }else if(phoneSetup || phone==null){
                PhoneStep(repo,phone,{project=project.copy(phone=it)},{phoneSetup=false;editing=false})
            }else if(editing){
                val page=project.pages[project.active]
                key(page.id){
                    ScreenEditor(store,phone,page,{updated->
                        project=project.copy(pages=project.pages.map{if(it.id==updated.id)updated else it})
                    },{editing=false})
                }
            }else{
                PageManager(project,store,saveStatus,{project=it},{index->
                    project=project.copy(active=index);editing=true
                },{phoneSetup=true})
            }
        }
    }
}
@Composable
fun PageManager(project:StudioProject,store:StudioStore,saveStatus:String,onChange:(StudioProject)->Unit,onEdit:(Int)->Unit,onPhone:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val phone=requireNotNull(project.phone)
    val current by rememberUpdatedState(project)
    var busy by remember{mutableStateOf(false)}
    var progress by remember{mutableStateOf("")}
    var message by remember{mutableStateOf<String?>(null)}
    var rename by remember{mutableStateOf<Int?>(null)}
    var delete by remember{mutableStateOf<Int?>(null)}
    var showLive by remember{mutableStateOf(false)}
    var name by remember{mutableStateOf("")}
    fun work(task:suspend ()->Unit){
        if(busy)return
        busy=true;message=null
        scope.launch {try{task()}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){message=e.message ?: "Operation failed"}catch(e:OutOfMemoryError){message="Not enough memory. Select a smaller phone resolution."}finally{busy=false;progress=""}}
    }
    BackHandler(enabled=busy){}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Card(Modifier.fillMaxWidth()){
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("Multi-screen Glassify",style=MaterialTheme.typography.headlineSmall)
                Text("${phone.label} · ${phone.width} × ${phone.height}")
                Text(saveStatus,style=MaterialTheme.typography.labelMedium)
                TextButton(onClick=onPhone,enabled=!busy){Text("Change phone")}
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("Your home screens (${project.pages.size})",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
            Button(onClick={val p=current;val n=p.pages.size+1;onChange(p.copy(pages=p.pages+ScreenPage(name="Screen $n",seed=n)))},enabled=!busy&&project.pages.size<12){Text("+ Screen")}
        }
        project.pages.forEachIndexed{index,page->
            Card(Modifier.fillMaxWidth()){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text("${index+1}. ${page.name}",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
                        Text("${page.regions.count{it.enabled}} areas",style=MaterialTheme.typography.labelMedium)
                    }
                    Text("Screenshot: ${if(page.reference!=null)"Imported" else "Not imported"}  ·  Wallpaper: ${if(page.wallpaper!=null)"Photo" else "Gradient"}")
                    Button(onClick={onEdit(index)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Edit & glassify")}
                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        TextButton(onClick={name=page.name;rename=index},enabled=!busy){Text("Rename")}
                        TextButton(onClick={
                            val p=current
                            val copy=page.copy(id=java.util.UUID.randomUUID().toString(),name=page.name+" copy")
                            onChange(p.copy(pages=p.pages.toMutableList().apply{add(index+1,copy)}))
                        },enabled=!busy&&project.pages.size<12){Text("Duplicate")}
                        TextButton(onClick={delete=index},enabled=!busy&&project.pages.size>1){Text("Delete")}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(onClick={val p=current;val l=p.pages.toMutableList();val r=l.removeAt(index);l.add(index-1,r);onChange(p.copy(pages=l,active=0))},enabled=!busy&&index>0){Text("↑ Move")}
                        OutlinedButton(onClick={val p=current;val l=p.pages.toMutableList();val r=l.removeAt(index);l.add(index+1,r);onChange(p.copy(pages=l,active=0))},enabled=!busy&&index<project.pages.lastIndex){Text("↓ Move")}
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth()){
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Apply your screens",style=MaterialTheme.typography.titleLarge)
                Button(onClick={work{
                    val p=current;var count=0;val failures=mutableListOf<String>()
                    p.pages.forEachIndexed{i,page->
                        progress="Exporting ${i+1}/${p.pages.size} · ${page.name}"
                        try{if(withContext(Dispatchers.IO){StudioOutput.export(context,store,page,phone)})count++ else failures.add(page.name)}
                        catch(e:kotlinx.coroutines.CancellationException){throw e}
                        catch(e:Exception){failures.add(page.name)}
                        catch(e:OutOfMemoryError){failures.add(page.name)}
                    }
                    message="$count/${p.pages.size} PNG wallpapers saved in Pictures/Glassify."+if(failures.isEmpty())"" else " Failed: ${failures.joinToString()}"
                }},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Export all screens as PNG")}
                Button(onClick={showLive=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Apply multi-screen live wallpaper")}
                Text("Compatible launchers report horizontal page offsets. Others show Screen 1 only. This does not replace your launcher or change actual app icons.")
                Text("Align your page order here with the actual order of your launcher pages. Changes require preparing the live wallpaper again.")
                if(busy){CircularProgressIndicator();Text(progress)}
                message?.let{Text(it,color=MaterialTheme.colorScheme.primary)}
            }
        }
    }
    rename?.let{index->AlertDialog(onDismissRequest={rename=null},title={Text("Rename screen")},text={OutlinedTextField(name,{name=it.take(40)},singleLine=true,label={Text("Screen name")})},confirmButton={TextButton(onClick={val p=current;onChange(p.copy(pages=p.pages.mapIndexed{i,s->if(i==index)s.copy(name=name.trim())else s}));rename=null},enabled=name.isNotBlank()){Text("Save")}},dismissButton={TextButton(onClick={rename=null}){Text("Cancel")}})}
    delete?.let{index->AlertDialog(onDismissRequest={delete=null},title={Text("Delete ${current.pages[index].name}?")},text={Text("This removes its wallpaper and region settings from the local project.")},confirmButton={TextButton(onClick={val p=current;val pages=p.pages.filterIndexed{i,_->i!=index};onChange(p.copy(pages=pages,active=p.active.coerceIn(0,pages.lastIndex)));delete=null}){Text("Delete")}},dismissButton={TextButton(onClick={delete=null}){Text("Cancel")}})}
    if(showLive)AlertDialog(onDismissRequest={showLive=false},title={Text("Prepare ${project.pages.size} wallpapers?")},text={Text("GLASSIFY will render pages in order and open the Android live wallpaper preview. Swipe switching depends on your launcher. Existing wallpaper changes only if you confirm in Android.")},confirmButton={TextButton(onClick={showLive=false;work{
        progress="Rendering screens for live wallpaper…"
        val p=current
        withContext(Dispatchers.IO){store.save(p);StudioOutput.prepareLive(context,store,p)}
        val intent=Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(context,GlassifyWallpaperService::class.java))
        context.startActivity(intent)
        message="Live wallpaper prepared. Complete the Android preview to apply."
    }}){Text("Prepare")}},dismissButton={TextButton(onClick={showLive=false}){Text("Cancel")}})
}
