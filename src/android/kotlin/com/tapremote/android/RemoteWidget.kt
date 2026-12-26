package com.tapremote.android

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.os.*
import android.view.View
import android.widget.RemoteViews
import com.jrs8205.appletvremote.protocol.companion.PlayState

class RemoteWidget:AppWidgetProvider(){
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray)=refresh(context)
    override fun onAppWidgetOptionsChanged(context:Context,manager:AppWidgetManager,id:Int,options:Bundle)=refresh(context)
    override fun onDisabled(context:Context){if(!WidgetPlayback.previewing)WidgetPlayback.reset()}
    companion object {
        fun refresh(context:Context){
            val ctx=context.applicationContext
            if(ctx.watch)return
            if(Looper.myLooper()!=Looper.getMainLooper()){
                Handler(Looper.getMainLooper()).post { refresh(ctx) }
                return
            }
            val manager=AppWidgetManager.getInstance(ctx)?:return
            val ids=manager.getAppWidgetIds(ComponentName(ctx,RemoteWidget::class.java))
            if(ids.isEmpty() && !WidgetPlayback.previewing){WidgetPlayback.reset();return}
            val tv=TelevisionList(ctx).selected()
            val (state,media)=WidgetPlayback.snapshot(ctx,tv)
            if(ids.isEmpty())return
            val card=PlayerCard(ctx,tv?.name,state,media,WidgetPlayback.expired(tv))
            // Some hosts always pick the smallest variant from a responsive map.
            // Send a concrete layout for each widget, using its reported height.
            val landscape=ctx.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
            for(id in ids){
                val opts=manager.getAppWidgetOptions(id)
                val low=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                val high=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
                val height=if(landscape && low>0)low else if(high>0)high else low
                val rows=widgetRows(height)
                manager.updateAppWidget(id,card.layout(rows,height))
            }
        }
    }
}

internal fun decodeCover(bytes:ByteArray?,maxSide:Int=320):Bitmap? {
    if(bytes==null)return null
    val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
    BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
    if(opts.outWidth !in 1..4096 || opts.outHeight !in 1..4096)return null
    opts.inJustDecodeBounds=false
    opts.inSampleSize=1
    while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize>maxSide)opts.inSampleSize*=2
    return BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
}

internal fun Bitmap.fittedCover(side:Int):Bitmap{
    val fit=CoverFit(width,height,side)
    val result=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
        shader=BitmapShader(this@fittedCover,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply{
            setLocalMatrix(Matrix().apply{
                setScale(fit.scale,fit.scale)
                postTranslate(fit.left,fit.top)
            })
        }
    }
    Canvas(result).drawRoundRect(fit.left,fit.top,side-fit.left,side-fit.top,fit.radius,fit.radius,paint)
    return result
}

private class PlayerCard(val ctx:Context,val name:String?,val state:PlayState,val media:NowPlaying?,val expired:Boolean){
    private val ui=ctx.uiContext()
    private val active=media?.playing?:when(state){
        PlayState.PLAYING->true
        PlayState.PAUSED->false
        else->null
    }
    private val idle=state==PlayState.INACTIVE && media==null
    private val title=media?.headline.orEmpty()
    private val elapsed=media?.position()
    private val cover by lazy { decodeCover(media?.art) ?: media?.let{StoreArtwork.sourceIcon(ctx,it.appId,it.provider)} }
    private val artwork by lazy { cover?.fittedCover(320)?:Bitmap.createBitmap(160,160,Bitmap.Config.ARGB_8888).apply{
        val canvas=Canvas(this)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=0x22ffffff}
        canvas.drawRoundRect(0f,0f,160f,160f,36f,36f,paint)
        canvas.drawBitmap(icon("tv"),null,Rect(40,40,120,120),null)
    } }
    private fun surface(rows:Int):Bitmap {
        val h=when(rows){1->68;2->130;else->196}
        val bitmap=Bitmap.createBitmap(340,h,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        val ink=Paint(Paint.ANTI_ALIAS_FLAG)
        val color=if(rows>1 && cover!=null){
            val tone=Bitmap.createScaledBitmap(artwork,1,1,true).getPixel(0,0)
            Color.rgb(28+Color.red(tone)/2,35+Color.green(tone)/3,51+Color.blue(tone)/3)
        }else 0xeb20334a.toInt()
        ink.shader=RadialGradient(26f,8f,325f,color,0xf20c1323.toInt(),Shader.TileMode.CLAMP)
        canvas.drawRoundRect(1f,1f,339f,h-1f,28f,28f,ink)
        ink.shader=null;ink.style=Paint.Style.STROKE;ink.color=0x24ffffff
        canvas.drawRoundRect(1f,1f,339f,h-1f,28f,28f,ink)
        return bitmap
    }
    private fun icon(kind:String,seconds:Int=10)=RemoteIcon(ctx,kind,24f).apply{this.seconds=seconds}.bitmap()
    private fun center():Bitmap {
        val result=Bitmap.createBitmap(ctx.px(42),ctx.px(42),Bitmap.Config.ARGB_8888)
        val canvas=Canvas(result)
        val r=result.width/2f
        canvas.drawCircle(r,r,r,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE})
        val symbol=RemoteIcon(ctx,when(active){true->"pause";false->"play";null->if(idle)"play" else "media"},24f)
            .apply{currentColor=0xff101725.toInt()}.bitmap()
        canvas.drawBitmap(symbol,r-symbol.width/2f,r-symbol.height/2f,null)
        return result
    }
    fun layout(rows:Int,height:Int)=RemoteViews(ctx.packageName,R.layout.remote_widget).apply {
        fun show(id:Int,on:Boolean)=setViewVisibility(id,if(on)View.VISIBLE else View.GONE)
        val expanded=rows==3 && name!=null && (title.isNotBlank() || media?.hasDetails==true)
        val track=name!=null && showTimeline(rows,elapsed)
        val tight=rows==2 && height in 92..119
        val compact=rows==2 && height in 92..103
        setViewPadding(R.id.summary,0,ctx.px(if(tight)2 else if(expanded)12 else 8),0,ctx.px(if(tight)0 else 4))
        setViewPadding(R.id.timeline,0,ctx.px(if(tight)3 else if(expanded)10 else 7),0,0)
        setTextViewTextSize(R.id.subline,android.util.TypedValue.COMPLEX_UNIT_SP,if(tight)11f else 13f)
        val status=ui.getString(when{
            name==null->R.string.choose_tv
            expired->R.string.no_response
            active==true->R.string.playing
            active==false->R.string.paused
            idle->R.string.widget_idle
            else->R.string.controls
        })
        setImageViewBitmap(R.id.surface,surface(rows))
        val open=openRemote(ctx)
        setOnClickPendingIntent(R.id.widget_root,if(track)null else open)
        setOnClickPendingIntent(R.id.summary,if(track)null else open)
        val coverId=if(rows==3)R.id.cover_large else R.id.cover
        setOnClickPendingIntent(coverId,open)
        setOnClickPendingIntent(R.id.headline,open)
        show(R.id.buttons,name!=null)
        show(R.id.summary,rows>1 || name==null)
        show(R.id.inset,rows>1 && name!=null && !tight)
        show(R.id.choose,name==null)
        show(R.id.cover,rows==2)
        show(R.id.cover_large,rows==3)
        setTextViewText(R.id.choose,ui.getString(R.string.choose_tv))
        setTextColor(R.id.choose,0xff101725.toInt())
        if(rows>1)setImageViewBitmap(coverId,artwork)
        val headline=title.ifBlank { if(name==null)ui.getString(R.string.offline) else status }
        setTextViewText(R.id.headline,headline)
        setTextViewTextSize(R.id.headline,android.util.TypedValue.COMPLEX_UNIT_SP,if(expanded)19f else if(tight)14f else 16f)
        val subtitle=media?.secondary(expanded).orEmpty().ifBlank {
            if(name==null)"Apple TV" else status.takeUnless { it==headline }.orEmpty()
        }
        show(R.id.subline,rows>1 && subtitle.isNotBlank() && !(compact && track))
        setTextViewText(R.id.subline,subtitle)
        // The host runs the drawable locally, independently of playback updates.
        val waveform=rows>1 && name!=null && !idle && active!=null
        show(R.id.indicator,waveform)
        show(R.id.signal,waveform && active==true)
        show(R.id.dots,waveform && active==false)
        setContentDescription(R.id.indicator,status)
        show(R.id.timeline,track)
        show(R.id.times,expanded && track)
        // Clear listeners left by older RemoteViews when the launcher reuses a widget.
        setOnClickPendingIntent(R.id.timeline,null)
        setOnClickPendingIntent(R.id.subline,null)
        setContentDescription(R.id.timeline,null)
        if(track){
            val length=checkNotNull(media?.duration)
            val pos=checkNotNull(elapsed)
            setTextViewText(R.id.elapsed,mediaTime(pos))
            setTextViewText(R.id.remaining,"−"+mediaTime(length-pos))
            setProgressBar(R.id.position,1000,(1000*pos/length).toInt(),false)
        }
        for((id,action) in mapOf(R.id.play to "toggle",R.id.previous to "previous",R.id.next to "next",
            R.id.quieter to "quieter",R.id.louder to "louder")){
            val skip=action=="next" || action=="previous"
            val enabled=!(idle && skip)
            val bitmap=when(action){
                "toggle"->center()
                "quieter"->icon("low")
                "louder"->icon("high")
                else->{
                    val seconds=ctx.options.getInt(action,10)
                    setContentDescription(id,ui.getString(if(action=="next")R.string.fast_forward else R.string.rewind)+" "+ui.getString(R.string.seconds_suffix,seconds))
                    icon(action,seconds)
                }
            }
            if(!enabled)Canvas(bitmap).drawColor(0x55ffffff,PorterDuff.Mode.DST_IN)
            setImageViewBitmap(id,bitmap)
            setOnClickPendingIntent(id,if(name==null || !enabled)null else commandIntent(ctx,action,name))
        }
    }
}
