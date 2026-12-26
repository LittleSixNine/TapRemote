package com.tapremote.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import android.widget.ImageView
import java.lang.ref.WeakReference
import java.net.URL
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import org.json.JSONObject

internal object StoreArtwork {
    private val lookup=Executors.newSingleThreadExecutor()
    private val downloads=Executors.newFixedThreadPool(4)
    private val memory=object:LruCache<String,Bitmap>(16*1024*1024){
        override fun sizeOf(key:String,value:Bitmap)=value.byteCount
    }
    private val valid=Regex("[a-zA-Z0-9-]+(?:[.][a-zA-Z0-9-]+)+")
    private const val WEEK=7L*24*60*60*1000
    private var disk:ArtworkCache?=null
    private val waiting=mutableMapOf<String,MutableList<(Bitmap)->Unit>>()

    private var packaged:Set<String>?=null

    fun bundled(context:Context,path:String,tileWidth:Int):Bitmap? {
        val files=packaged?:context.assets.list("tv-art").orEmpty().toSet().also{packaged=it}
        val variant=ArtworkCatalog.tvVariant(path)
        val source=if(variant in files)"tv-art/$variant" else path
        val sample=if(tileWidth in 1..400)2 else 1
        val key="$source@$sample"
        memory.get(key)?.let{return it}
        return runCatching{
            val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            if(sample==2)context.assets.open(source).use{BitmapFactory.decodeStream(it,null,bounds)}
            bounds.inJustDecodeBounds=false
            bounds.inSampleSize=if(bounds.outWidth>=800)sample else 1
            val original=context.assets.open(source).use{BitmapFactory.decodeStream(it,null,bounds)}?:return null
            when{
                original.width<120->smallIcon(original)
                original.width==original.height->squareTile(original)
                else->original
            }
        }.getOrNull()?.also{memory.put(key,it)}
    }

    // Preserve the square artwork at its original aspect ratio. Only the outer
    // background columns extend into the two margins of the landscape tile.
    private fun squareTile(icon:Bitmap):Bitmap{
        val n=icon.width
        val inset=(0 until n/3).firstOrNull{icon.getPixel(it,n/2) ushr 24>245}?:0
        val edge=inset+((n-2*inset)*.055f).toInt()
        val h=n-edge*2
        val w=h*5/3
        val left=(w-h)/2
        val result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(result)
        val paint=Paint(Paint.FILTER_BITMAP_FLAG)
        for(y in 0 until h){
            // Sample away from the rounded corners and glass rim.
            val sy=(edge+y).coerceIn(edge+h/5,n-edge-h/5)
            paint.color=icon.getPixel(edge,sy) or android.graphics.Color.BLACK
            canvas.drawRect(0f,y.toFloat(),w/2f,y+1f,paint)
            paint.color=icon.getPixel(n-edge-1,sy) or android.graphics.Color.BLACK
            canvas.drawRect(w/2f,y.toFloat(),w.toFloat(),y+1f,paint)
        }
        canvas.drawBitmap(icon,Rect(edge,edge,n-edge,n-edge),Rect(left,0,left+h,h),paint)
        return result
    }

    // Small guide illustrations get a single cached display pass instead of
    // repeatedly stretching the original with bilinear filtering in every view.
    private fun smallIcon(icon:Bitmap):Bitmap{
        val w=icon.width
        val h=icon.height
        val src=IntArray(w*h)
        icon.getPixels(src,0,w,0,0,w,h)
        val dst=src.copyOf()
        for(y in 1 until h-1)for(x in 1 until w-1){
            val i=y*w+x
            if(src[i] ushr 24!=255)continue
            var color=android.graphics.Color.BLACK
            for(shift in 0..16 step 8){
                val v=src[i] ushr shift and 255
                val sum=(src[i-1] ushr shift and 255)+(src[i+1] ushr shift and 255)+
                    (src[i-w] ushr shift and 255)+(src[i+w] ushr shift and 255)
                val detail=((4*v-sum)/6).coerceIn(-28,28)
                color=color or ((v+detail).coerceIn(0,255) shl shift)
            }
            dst[i]=color
        }
        return Bitmap.createBitmap(dst,w,h,Bitmap.Config.ARGB_8888)
    }

    private fun decode(bytes:ByteArray):Bitmap? {
        val info=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,info)
        if(info.outWidth !in 1..1024 || info.outHeight !in 1..1024 ||
            info.outWidth < info.outHeight*1.5f)return null
        return BitmapFactory.decodeByteArray(bytes,0,bytes.size)
    }
    // Only the serial lookup executor edits the pending callback lists.
    private fun finish(key:String,bitmap:Bitmap?){
        val views=waiting.remove(key) ?: return
        if(bitmap!=null){
            memory.put(key,bitmap)
            views.forEach{it(bitmap)}
        }
    }

    private fun display(ref:WeakReference<ImageView>?,bitmap:Bitmap){
        val view=ref?.get() ?: return
        view.post {
            if(view.isAttachedToWindow && view.context.options.getBoolean("storeArt",true))view.setImageBitmap(bitmap)
        }
    }

    private fun fetch(url:URL,limit:Int):ByteArray {
        val c=url.openConnection() as javax.net.ssl.HttpsURLConnection
        try {
            c.connectTimeout=4500;c.readTimeout=6000
            c.instanceFollowRedirects=false
            check(c.responseCode==200 && c.contentLengthLong<=limit)
            return c.inputStream.use{stream->
                val out=java.io.ByteArrayOutputStream()
                val buf=ByteArray(8192)
                while(true){
                    val n=stream.read(buf)
                    if(n<0)break
                    check(out.size()+n<=limit)
                    out.write(buf,0,n)
                }
                out.toByteArray()
            }
        }finally{c.disconnect()}
    }
    private fun sources(ids:List<String>,country:String):Map<String,URL>{
        val api=URL("https://itunes.apple.com/lookup?bundleId="+ids.joinToString(",")+"&country="+country+"&entity=tvSoftware")
        val data=JSONObject(String(fetch(api,2_000_000),Charsets.UTF_8)).getJSONArray("results")
        val result=mutableMapOf<String,URL>()
        for(i in 0 until data.length()){
            val entry=data.getJSONObject(i)
            val id=ids.firstOrNull{it.equals(entry.optString("bundleId"),true)}?:continue
            val url=runCatching{URL(entry.optString("artworkUrl512",entry.optString("artworkUrl100")))}.getOrNull() ?: continue
            ArtworkCatalog.banner(url)?.let{result[id]=it}
        }
        return result
    }
    private fun stores()=listOf(systemCountry().lowercase(Locale.ROOT),"us")
        .filter{it.matches(Regex("[a-z]{2}"))}.distinct()
    private fun cacheKey(country:String,id:String)="banner-v1:$country:$id"
    private val attempts=LruCache<String,Long>(32)

    fun sourceIcon(ctx:Context,id:String,name:String):Bitmap? {
        val enabled=ctx.options.getBoolean("storeArt",true)
        ArtworkCatalog.bundled(id,name,enabled)?.let { bundled(ctx,it,160)?.let { image->return image } }
        if(!enabled || id.length>150 || !valid.matches(id))return null
        val key=cacheKey(stores().first(),id)
        memory.get(key)?.let{return it}
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-(attempts.get(key)?:-60000L)<60000L)return null
        attempts.put(key,now)
        val app=ctx.applicationContext
        // Re-read the selected TV and media when the icon arrives, even after a source switch.
        loadIcons(app,mapOf(id to { _:Bitmap->
            RemoteWidget.refresh(app)
            WidgetPlayback.iconLoaded(id)
        }))
        return null
    }

    fun load(context:Context,tiles:Map<String,ImageView>){
        loadIcons(context,tiles.mapValues { (_,view)->
            val ref=WeakReference(view);
            { bitmap:Bitmap->display(ref,bitmap) }
        })
    }

    private fun loadIcons(context:Context,tiles:Map<String,(Bitmap)->Unit>){
        val prefs=context.options
        fun enabled()=prefs.getBoolean("storeArt",true)
        if(!enabled())return
        val stores=stores()
        val pending=linkedMapOf<String,(Bitmap)->Unit>()
        fun key(id:String)=cacheKey(stores.first(),id)
        for((id,view) in tiles){
            if(id.length>150 || !valid.matches(id) || ArtworkCatalog.system(id)!=null)continue
            val bitmap=memory.get(key(id))
            if(bitmap!=null)view(bitmap)
            else pending[id]=view
        }
        if(pending.isEmpty())return
        val app=context.applicationContext
        lookup.execute {
            val cache=disk ?: ArtworkCache(File(app.cacheDir,"tv-banners")).also{disk=it}
            val missing=mutableListOf<String>()
            for((id,view) in pending){
                if(!enabled())return@execute
                val k=key(id)
                val active=waiting[k]
                if(active!=null){active.add(view);continue}
                val bytes=runCatching{cache.read(k,30L*24*60*60*1000)}.getOrNull()
                val bitmap=memory.get(k) ?: bytes?.let{decode(it)}
                if(bitmap!=null){
                    memory.put(k,bitmap)
                    view(bitmap)
                    continue
                }
                if(bytes!=null)cache.remove(k)
                if(runCatching{cache.read("miss:$k",WEEK)}.getOrNull()!=null)continue
                waiting[k]=mutableListOf(view)
                missing.add(id)
            }
            for(batch in missing.chunked(15)){
                val remaining=batch.toMutableList()
                var success=true
                for(country in stores){
                    if(remaining.isEmpty())break
                    if(!enabled()){success=false;break}
                    val urls=runCatching{sources(remaining,country)}.getOrElse{success=false;emptyMap()}
                    for((id,url) in urls){
                        val k=key(id)
                        remaining.remove(id)
                        downloads.execute {
                            val bitmap=runCatching{
                                if(!enabled())return@runCatching null
                                val bytes=fetch(url,2_000_000)
                                val image=decode(bytes)
                                if(image!=null && enabled())runCatching{cache.write(k,bytes)}
                                image
                            }.getOrNull()
                            lookup.execute{finish(k,bitmap)}
                        }
                    }
                }
                for(id in remaining){
                    val k=key(id)
                    if(success && enabled())runCatching{cache.write("miss:$k",byteArrayOf(1))}
                    finish(k,null)
                }
            }
        }
    }
}
