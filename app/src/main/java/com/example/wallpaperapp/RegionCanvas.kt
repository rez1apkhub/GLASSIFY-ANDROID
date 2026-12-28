package com.example.wallpaperapp

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class MarkTool(val label:String){SELECT("Select / move"),SHAPE("Draw shape"),FREEHAND("Freehand")}
@Composable
fun RegionCanvas(
    bitmap:Bitmap?,aspect:Float,page:ScreenPage,selected:String?,tool:MarkTool,shape:IconShape,
    kind:RegionKind,onSelect:(String?)->Unit,onCommit:(Region)->Unit,modifier:Modifier=Modifier
){
    val current by rememberUpdatedState(page)
    val chosen by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val commit by rememberUpdatedState(onCommit)
    var draft by remember(page.id){mutableStateOf<Region?>(null)}
    Box(modifier.aspectRatio(aspect.coerceIn(.18f,2f)).background(Color(0xff182034))) {
        if(bitmap!=null)Image(bitmap.asImageBitmap(),"Home screen reference",Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
        Canvas(Modifier.fillMaxSize()
            .pointerInput(page.id,tool){
                detectTapGestures {pos->
                    if(tool==MarkTool.SELECT){
                        val x=pos.x/size.width; val y=pos.y/size.height
                        select(current.regions.lastOrNull{ x in it.left..it.right && y in it.top..it.bottom }?.id)
                    }
                }
            }
            .pointerInput(page.id,tool,shape,kind){
                var start=Point(0f,0f)
                var anchor:Region?=null
                var trace=mutableListOf<Point>()
                fun normal(p:Offset)=Point((p.x/size.width).coerceIn(0f,1f),(p.y/size.height).coerceIn(0f,1f))
                fun freehand():Region? {
                    if(trace.size<3)return null
                    val l=trace.minOf{it.x};val t=trace.minOf{it.y};val r=trace.maxOf{it.x};val b=trace.maxOf{it.y}
                    if(r-l<.014f || b-t<.014f)return null
                    val box=RegionGeometry.box(l,t,r,b)
                    return Region(box[0],box[1],box[2],box[3],RegionKind.CUSTOM,IconShape.FREEHAND,
                        points=trace.map{Point(((it.x-box[0])/(box[2]-box[0])).coerceIn(0f,1f),((it.y-box[1])/(box[3]-box[1])).coerceIn(0f,1f))})
                }
                detectDragGestures(
                    onDragStart={pos->
                        start=normal(pos);anchor=null;draft=null;trace=mutableListOf(start)
                        if(tool==MarkTool.SELECT){
                            anchor=current.regions.lastOrNull{start.x in it.left..it.right && start.y in it.top..it.bottom}
                            select(anchor?.id)
                        }
                    },
                    onDragCancel={draft=null;anchor=null},
                    onDragEnd={
                        draft?.let{commit(it);select(it.id)}
                        draft=null;anchor=null
                    }
                ){change,_->
                    change.consume()
                    val pos=normal(change.position)
                    when(tool){
                        MarkTool.SELECT -> anchor?.let {r ->
                            draft=r.withBox(RegionGeometry.move(r.left,r.top,r.right,r.bottom,pos.x-start.x,pos.y-start.y))
                        }
                        MarkTool.SHAPE -> if(abs(pos.x-start.x)>.01f && abs(pos.y-start.y)>.01f) {
                            val b=RegionGeometry.box(start.x,start.y,pos.x,pos.y)
                            val old=draft
                            draft=old?.withBox(b) ?: Region(b[0],b[1],b[2],b[3],kind,if(shape==IconShape.AUTO)IconShape.ROUNDED else shape)
                        }
                        MarkTool.FREEHAND -> {
                            if(trace.size<500)trace.add(pos)
                            val old=draft
                            freehand()?.let {r->draft=if(old==null)r else r.copy(id=old.id)}
                        }
                    }
                }
            }) {
            drawIntoCanvas { cv->
                val native=cv.nativeCanvas
                val d=draft
                val list=current.regions.filter {it.id!=d?.id} + listOfNotNull(d)
                for(r in list){
                    val isSelected=r.id==chosen || r.id==d?.id
                    val style=r.settings ?: current.settings
                    val path=GlassRenderer.regionPath(r,size.width,size.height,style)
                    val color=when{
                        !r.enabled->android.graphics.Color.GRAY
                        isSelected->0xffffd66a.toInt()
                        r.kind==RegionKind.ICON->0xff46e7ff.toInt()
                        else->0xffe887ff.toInt()
                    }
                    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;this.style=Paint.Style.STROKE;strokeWidth=if(isSelected)4f else 2.5f}
                    native.drawPath(path,p)
                    if(isSelected){
                        p.color=0xffffd66a.toInt();p.style=Paint.Style.FILL
                        native.drawCircle(r.left*size.width,r.top*size.height,4f,p)
                        native.drawCircle(r.right*size.width,r.bottom*size.height,4f,p)
                    }
                }
            }
        }
    }
}
