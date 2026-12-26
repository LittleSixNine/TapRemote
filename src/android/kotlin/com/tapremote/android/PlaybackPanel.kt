package com.tapremote.android

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import java.util.concurrent.Executors

internal fun RemoteIcon.renderPlayback(playing:Boolean?) {
    val symbol=when(playing){true->"pause";false->"play";null->"media"}
    if(kind!=symbol)kind=symbol
    contentDescription=context.getString(when(playing){
        true->R.string.pause
        false->R.string.playback
        null->R.string.play_pause
    })
}

internal fun Context.mediaLabel(size:Float,bold:Boolean=false)=TextView(this).apply{
    textSize=size
    typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    setTextColor(if(bold)Color.WHITE else 0xffb7b7bd.toInt())
    gravity=Gravity.CENTER_VERTICAL
    ellipsize=TextUtils.TruncateAt.END
}

private fun Context.artView()=ImageView(this).apply{
    scaleType=ImageView.ScaleType.FIT_CENTER
    importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

private fun NowPlaying.caption()=listOf(artist,album,provider)
    .filter{it.isNotBlank() && it!=headline}.distinct().joinToString(" · ")

// One renderer owns both views. No raw artwork, titles or timestamps go to disk.
internal class PlaybackPanel(
    private val host:Activity,private val tv:AppleTvEndpoint,private val surface:RemoteSurface,
    private val controlsHeld:()->Boolean,private val onState:(PlaybackCapabilities)->Unit,
    private val play:()->Unit,private val skip:(Int)->Unit,private val change:(Boolean,NowPlaying)->Unit
):LinearLayout(host) {
    private val shortScreen=resources.configuration.screenHeightDp<510
    private val mini=host.artView()
    private val title=host.mediaLabel(17f,true).apply{maxLines=1}
    private val caption=host.mediaLabel(13f).apply{maxLines=1}
    private val summary=LinearLayout(host).apply{
        gravity=Gravity.CENTER_VERTICAL
        minimumHeight=host.px(if(shortScreen)48 else 54)
        setPadding(host.px(8),host.px(4),host.px(6),host.px(4))
        addView(mini,host.px(52),host.px(if(shortScreen)36 else 46))
        addView(LinearLayout(host).apply{
            orientation=VERTICAL
            addView(title,MATCH_PARENT,WRAP_CONTENT)
            addView(caption,MATCH_PARENT,WRAP_CONTENT)
        },LayoutParams(0,WRAP_CONTENT,1f).apply{marginStart=host.px(10)})
        addView(RemoteIcon(host,"right",15f).apply{currentColor=0xffb7b7bd.toInt()},host.px(30),host.px(42))
        setOnClickListener { expand() }
    }
    private val tools=SeekTools(host,tv,::refresh)
    private val undo=tools.undoButton()
    private val clock=RemoteTimeline(host,tools::seek){expand()}
    private val summarySlot=FrameLayout(host).apply{
        addView(summary,MATCH_PARENT,WRAP_CONTENT)
        addView(undo,MATCH_PARENT,WRAP_CONTENT)
    }
    private var controls=false
    private var watching=false
    var foldedForApps=false
        set(value){
            if(field==value)return
            field=value
            refresh()
        }
    private var details:Details?=null
    @Volatile private var art:ByteArray?=null
    private var decoded:Bitmap?=null
    private var loaded=false
    private var lastImage:Bitmap?=null
    private var tint=Color.BLACK
    private val observer:()->Unit={refresh()}
    private val delayed=Runnable{refresh()}
    private companion object { val decoder=Executors.newSingleThreadExecutor() }

    init {
        surface.ringPreview=clock::previewRing
        surface.ringSeek=tools::seek
        visibility=GONE
        orientation=VERTICAL
        addView(summarySlot,MATCH_PARENT,WRAP_CONTENT)
        addView(clock,MATCH_PARENT,host.px(48))
    }
    fun setControlEnabled(enabled:Boolean){
        controls=enabled
        if(!enabled)details?.dialog?.dismiss()
        refresh()
    }
    fun observe(enable:Boolean){
        watching=enable
        if(!enable){
            surface.ringItem=null
            details?.dialog?.dismiss()
            removeCallbacks(delayed)
            tools.stop()
            clock.stop()
            art=null;decoded=null;lastImage=null;mini.setImageDrawable(null)
        }
        WidgetPlayback.watchRemote(host.applicationContext,observer,enable)
    }
    private fun expand(){
        val item=WidgetPlayback.current(tv)?:return
        if(!controls || details!=null)return
        summary.pulse(Pulse.LIGHT)
        val page=Details()
        details=page
        page.dialog.setOnDismissListener{
            tools.close()
            page.timeline.stop()
            if(details===page)details=null
        }
        page.dialog.show()
        artwork(item)
        page.render(item,WidgetPlayback.capabilities(tv))
    }
    private fun artwork(item:NowPlaying?){
        val bytes=item?.art
        if(art!==bytes){
            art=bytes;decoded=null;loaded=false
            if(bytes!=null)decoder.execute {
                if(art!==bytes)return@execute
                val image=decodeCover(bytes,720)?.let{bitmap->
                    val side=maxOf(bitmap.width,bitmap.height)
                    val fit=CoverFit(bitmap.width,bitmap.height,side)
                    Bitmap.createBitmap(bitmap.fittedCover(side),fit.left.toInt(),fit.top.toInt(),bitmap.width,bitmap.height)
                }
                host.runOnUiThread{
                    if(watching && art===bytes){
                        decoded=image
                        loaded=true
                        refresh()
                    }
                }
            }
        }
        val image=decoded ?: item?.takeIf{it.showSummary && (bytes==null || loaded)}
            ?.let{StoreArtwork.sourceIcon(host,it.appId,it.provider)}
        if(lastImage!==image){
            lastImage=image
            mini.setImageBitmap(image)
            mini.visibility=if(image==null)GONE else VISIBLE
            val color=image?.let{Bitmap.createScaledBitmap(it,1,1,true).getPixel(0,0)}?:Color.BLACK
            tint=Color.rgb(Color.red(color)/3,Color.green(color)/3,Color.blue(color)/3)
        }
        if(image==null)mini.visibility=GONE
    }
    private fun backgroundFor(top:Int,bottom:Int,radius:Int)=GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(top,bottom)
    ).apply{cornerRadius=host.px(radius).toFloat()}

    fun refresh(){
        if(!watching)return
        removeCallbacks(delayed)
        val caps=WidgetPlayback.capabilities(tv)
        val enabled=controls && caps.canSeek
        // Revoke stale turns immediately, even while layout updates are frozen.
        surface.ringItem=caps.item?.takeIf{enabled && !tools.busy}
        if(controlsHeld()){postDelayed(delayed,80);return}
        onState(caps)
        val item=caps.item?:WidgetPlayback.frozen(tv)
        val frozen=item!=null && caps.item==null
        val display=host.options.getInt("displayMode",0)
        artwork(item?.takeIf{display==0 && host.options.getBoolean("displayCover",true) || details!=null})
        summary.isEnabled=!frozen
        summarySlot.alpha=if(frozen).58f else 1f
        val show=display==0 && item?.showSummary==true
        tools.update(if(caps.connected)caps.item else null,controls && caps.canFineSeek)
        tools.state(undo,enabled)
        summarySlot.visibility=if(show || undo.visibility==VISIBLE)VISIBLE else GONE
        summary.visibility=if(show && undo.visibility==GONE)VISIBLE else GONE
        visibility=if(!foldedForApps && (show || undo.visibility==VISIBLE || display!=2 && item?.position()!=null))VISIBLE else GONE
        if(show){
            title.text=item.headline.ifBlank{host.getString(R.string.playing)}
            caption.text=item.caption()
            caption.visibility=if(shortScreen || caption.text.isEmpty())GONE else VISIBLE
            summary.background=backgroundFor(if(ambient && mini.visibility==VISIBLE)tint else 0xff19191c.toInt(),0xff101012.toInt(),16)
        }else{title.text="";caption.text=""}
        mini.visibility=if(show && lastImage!=null && host.options.getBoolean("displayCover",true))VISIBLE else GONE
        clock.render(if(display==2)null else item,enabled && !tools.busy)
        if(item==null || !controls || frozen)details?.dialog?.dismiss() else details?.render(item,caps)
    }
    private val ambient get()=lastImage!=null && host.options.getBoolean("ambient",true)

    private inner class Details {
        val dialog=host.darkPageDialog()
        private val backdrop=FrameLayout(host).apply{padForSystemBars()}
        private val box=LinearLayout(host).apply{
            orientation=VERTICAL
            gravity=Gravity.CENTER_HORIZONTAL
            setPadding(host.px(22),host.px(12),host.px(22),host.px(26))
        }
        private val cover=host.artView()
        private val heading=host.mediaLabel(18f,true)
        private val name=host.mediaLabel(24f,true)
        private val byline=host.mediaLabel(15f)
        private val end=host.mediaLabel(14f)
        val timeline=RemoteTimeline(host,tools::seek)
        private val undoAction=tools.undoButton()
        private val precision=LinearLayout(host).apply{orientation=VERTICAL}
        private val marks=host.mediaAction(R.string.seek_marks,tools::marks)
        private val changeRow=LinearLayout(host).apply{gravity=Gravity.CENTER}
        private fun track(next:Boolean)=host.mediaAction(if(next)R.string.track_next else R.string.track_prev){
            val caps=WidgetPlayback.capabilities(tv)
            if(caps.canChange(next))caps.item?.let{change(next,it)}
        }
        private val previousItem=track(false)
        private val nextItem=track(true)
        private val buttons=LinearLayout(host).apply{
            gravity=Gravity.CENTER
            layoutDirection=LAYOUT_DIRECTION_LTR
        }
        private val toggle=RemoteIcon(host,"media",31f)
        private fun button(icon:RemoteIcon,size:Int,action:()->Unit){
            icon.background=host.remoteBezel()
            icon.setOnClickListener{icon.pulse(Pulse.PRESS);action()}
            buttons.addView(icon,LayoutParams(host.px(size),host.px(size)).apply{
                marginStart=host.px(5);marginEnd=host.px(5)
            })
        }
        private fun interval(next:Boolean){
            val kind=if(next)"next" else "previous"
            val icon=RemoteIcon(host,kind,24f).apply{
                seconds=host.options.getInt(kind,10)
                contentDescription=host.getString(if(next)R.string.skip_forward else R.string.skip_back)+
                    " "+host.getString(R.string.seconds_suffix,seconds)
            }
            button(icon,52){skip(if(next)icon.seconds else -icon.seconds)}
        }
        init {
            val top=LinearLayout(host).apply{
                gravity=Gravity.CENTER_VERTICAL
                addView(RemoteIcon(host,"back",20f).apply{
                    contentDescription=host.getString(R.string.back)
                    setOnClickListener{dialog.dismiss()}
                },host.px(48),host.px(48))
                addView(heading,LayoutParams(0,WRAP_CONTENT,1f))
            }
            box.addView(top,MATCH_PARENT,WRAP_CONTENT)
            box.addView(cover,LayoutParams(MATCH_PARENT,host.px(230)).apply{
                topMargin=host.px(14);bottomMargin=host.px(12)
            })
            box.addView(name,MATCH_PARENT,WRAP_CONTENT)
            byline.setPadding(0,host.px(6),0,host.px(12))
            box.addView(byline,MATCH_PARENT,WRAP_CONTENT)
            box.addView(timeline,MATCH_PARENT,host.px(48))
            box.addView(end,MATCH_PARENT,WRAP_CONTENT)
            box.addView(undoAction,MATCH_PARENT,WRAP_CONTENT)
            interval(false)
            button(toggle,68,play)
            interval(true)
            box.addView(buttons,LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{
                topMargin=host.px(14);bottomMargin=host.px(14)
            })
            changeRow.addView(previousItem,LayoutParams(0,WRAP_CONTENT,1f).apply{marginEnd=host.px(4)})
            changeRow.addView(nextItem,LayoutParams(0,WRAP_CONTENT,1f))
            box.addView(changeRow,MATCH_PARENT,WRAP_CONTENT)
            val pair=LinearLayout(host)
            pair.addView(host.mediaAction(R.string.jog,tools::dial).apply{setTextColor(0xffffbd65.toInt())},
                LayoutParams(0,WRAP_CONTENT,1f).apply{marginEnd=host.px(4)})
            pair.addView(host.mediaAction(R.string.seek_time,tools::enter),LayoutParams(0,WRAP_CONTENT,1f))
            precision.addView(pair,MATCH_PARENT,WRAP_CONTENT)
            precision.addView(marks,LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{topMargin=host.px(6)})
            precision.addView(host.mediaLabel(13f).apply{
                gravity=Gravity.CENTER
                setText(R.string.seek_hint)
                setPadding(0,host.px(12),0,host.px(8))
            },MATCH_PARENT,WRAP_CONTENT)
            box.addView(precision,LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{topMargin=host.px(8)})
            // The gradient stays fixed while the safe content area scrolls.
            backdrop.addView(ScrollView(host).apply{
                addView(box,MATCH_PARENT,WRAP_CONTENT)
                isFillViewport=true
            },MATCH_PARENT,MATCH_PARENT)
            dialog.setContentView(backdrop)
        }
        fun render(item:NowPlaying,caps:PlaybackCapabilities){
            heading.setText(when{
                item.music->R.string.music_now
                caps.playing==false->R.string.paused
                else->R.string.widget_details
            })
            cover.visibility=if(lastImage!=null)VISIBLE else GONE
            cover.setImageBitmap(lastImage)
            val height=host.px(if(item.music)222 else if(resources.configuration.screenHeightDp<760)160 else 190)
            if(cover.layoutParams.height!=height)cover.layoutParams=cover.layoutParams.apply{this.height=height}
            backdrop.background=backgroundFor(if(ambient)tint else 0xff17171b.toInt(),Color.BLACK,0)
            name.text=item.headline
            name.visibility=if(name.text.isEmpty())GONE else VISIBLE
            byline.text=item.caption()
            byline.visibility=if(byline.text.isEmpty())GONE else VISIBLE
            name.gravity=if(item.music)Gravity.CENTER else Gravity.START
            byline.gravity=name.gravity
            toggle.renderPlayback(caps.playing)
            for(i in listOf(0,2))buttons.getChildAt(i).apply{
                isEnabled=caps.canSkip(i==2) && !tools.busy
                alpha=if(isEnabled)1f else .4f
            }
            tools.state(undoAction,caps.canSeek)
            precision.visibility=if(caps.canFineSeek && !tools.busy)VISIBLE else GONE
            marks.visibility=if(tools.canMark)VISIBLE else GONE
            previousItem.visibility=if(caps.canChange(false))VISIBLE else GONE
            nextItem.visibility=if(caps.canChange(true))VISIBLE else GONE
            changeRow.visibility=if(!tools.busy && (caps.canChange(false) || caps.canChange(true)))VISIBLE else GONE
            timeline.render(item,caps.canSeek && !tools.busy)
            end.text=item.endText(host)?.let{host.getString(R.string.end_at,it)}.orEmpty()
            end.visibility=if(end.text.isEmpty())GONE else VISIBLE
        }
    }
}
