package com.tapremote.android

import android.content.Context
import kotlin.math.roundToInt
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.*

// A drag shadow uses a separate canvas, so clipToOutline on the tile is not inherited.
internal class AppDragShadow(private val tile:View):View.DragShadowBuilder(tile){
    override fun onDrawShadow(canvas:Canvas){
        val radius=(tile.background as? GradientDrawable)?.cornerRadius?:0f
        val saved=canvas.save()
        try{
            canvas.clipPath(Path().apply{
                addRoundRect(0f,0f,tile.width.toFloat(),tile.height.toFloat(),radius,radius,Path.Direction.CW)
            })
            tile.draw(canvas)
        }finally{canvas.restoreToCount(saved)}
    }
}

/** Group down each column, leaving part of the next column visible. */
internal class AppShelf(ctx:Context):HorizontalScrollView(ctx){
    private val gap=ctx.px(10)
    private var rows=3
    private var tileWidth=0
    private var entries=listOf<Pair<String,String>>()
    private var television=""
    private var mode=AppOrder.DEFAULT
    private var displayed=listOf<Pair<String,String>>()
    private val cards=mutableListOf<View>()
    private val stepX get()=tileWidth+gap
    private val stepY get()=tileWidth*3/5+gap
    private fun leftAt(i:Int)=i/rows*stepX
    private fun topAt(i:Int)=i%rows*stepY
    private var source = -1
    private var target = -1
    private var dragX=0f
    private var dragY=0f
    private val edgeScroll=object:Runnable {
        override fun run(){
            if(source<0)return
            val edge=minOf(width/4,context.px(42))
            val amount=when {
                dragX<edge -> dragX-edge
                dragX>width-edge -> dragX-width+edge
                else -> return
            }
            val before=scrollX
            scrollBy((amount*.18f).roundToInt(),0)
            if(before!=scrollX){
                positionGap()
                postOnAnimation(this)
            }
        }
    }
    private var showingArt=false
    private var launch:(String)->Unit={}
    init {
        visibility=GONE
        layoutDirection=LAYOUT_DIRECTION_LTR
        isHorizontalScrollBarEnabled=false
        isFillViewport=true
        setPadding(0,ctx.px(12),0,0)
        clipToPadding=false
    }

    fun clearShelf(){
        cancelMove()
        cards.clear()
        displayed=emptyList()
        visibility=GONE
        entries=emptyList()
        removeAllViews()
    }

    fun fit(w:Int,h:Int):Int{
        val room=(h-context.px(108)-paddingTop).coerceAtLeast(0)
        val count=((room+gap)/(context.px(46)+gap)).coerceIn(1,3)
        val width=minOf((((w+gap)/3.42f).toInt()-gap).coerceIn(context.px(76),context.px(132)),
            ((room-(count-1)*gap)/count*5/3).coerceAtLeast(context.px(76)))
        if(rows!=count || width!=tileWidth){
            cancelMove()
            rows=count
            tileWidth=width.coerceAtLeast(1)
            if(entries.isNotEmpty() && childCount>0) post{if(visibility==VISIBLE && entries.isNotEmpty())populate()}
        }
        return minOf(h.coerceAtLeast(0)*3/5,paddingTop+count*(tileWidth*3/5+gap)-gap)
    }

    fun show(items:List<Pair<String,String>>,tv:String,onLaunch:(String)->Unit){
        television=tv
        entries=items
        launch=onLaunch
        populate()
    }
    private fun selectedMode()=context.options.orderMode(television)

    fun refreshPreferences(){
        if(entries.isNotEmpty() && (selectedMode()!=mode || context.options.getBoolean("storeArt",true)!=showingArt ||
            displayed!=context.options.orderedApps(television,entries)))populate()
    }

    private fun beginMove(tile:View):Boolean {
        val index=cards.indexOf(tile)
        if(index<0 || cards.size<2 || source>=0)return false
        source=index
        target=index
        if(!tile.startDragAndDrop(null,AppDragShadow(tile),this,View.DRAG_FLAG_OPAQUE)){
            source=-1
            return false
        }
        tile.alpha=.18f
        return true
    }

    private fun positionGap(){
        val col=((scrollX+dragX+gap/2)/stepX).toInt().coerceIn(0,cards.lastIndex/rows)
        val row=((dragY-paddingTop+gap/2)/stepY).toInt().coerceIn(0,rows-1)
        val index=minOf(col*rows+row,cards.lastIndex)
        if(target==index)return
        target=index
        cards.forEachIndexed { i,card ->
            val slot=when {
                i==source -> target
                i>source && i<=target -> i-1
                i<source && i>=target -> i+1
                else -> i
            }
            card.animate().translationX((leftAt(slot)-leftAt(i)).toFloat())
                .translationY((topAt(slot)-topAt(i)).toFloat()).setDuration(130).start()
        }
    }

    private fun cancelMove(){
        removeCallbacks(edgeScroll)
        if(source<0)return
        source=-1
        cards.forEach{it.animate().cancel();it.alpha=1f;it.translationX=0f;it.translationY=0f}
    }

    private fun commitMove(){
        if(source!=target && mode==AppOrder.FREQUENCY){
            val tv=television
            val ids=AppOrder.moved(displayed,source,target).map{it.first}
            cancelMove()
            confirmCustomOrder(context){
                context.options.saveOrder(tv,ids)
                if(television==tv && entries.isNotEmpty())populate()
            }
            return
        }
        if(source!=target){
            displayed=AppOrder.moved(displayed,source,target)
            cards.add(target,cards.removeAt(source))
            mode=AppOrder.DEFAULT
            context.options.saveOrder(television,displayed.map{it.first})
            cards.forEachIndexed { i,card ->
                card.layoutParams=slotParams(i)
            }
        }
        cancelMove()
    }

    override fun onDetachedFromWindow(){
        cancelMove()
        super.onDetachedFromWindow()
    }

    override fun onDragEvent(event:DragEvent):Boolean{
        if(event.localState!==this || source<0)return false
        when(event.action){
            DragEvent.ACTION_DRAG_LOCATION,DragEvent.ACTION_DROP -> {
                dragX=event.x
                dragY=event.y
                positionGap()
                removeCallbacks(edgeScroll)
                if(event.action==DragEvent.ACTION_DROP)commitMove()
                else postOnAnimation(edgeScroll)
            }
            DragEvent.ACTION_DRAG_EXITED -> removeCallbacks(edgeScroll)
            DragEvent.ACTION_DRAG_ENDED -> cancelMove()
        }
        return true
    }

    private fun slotParams(i:Int)=FrameLayout.LayoutParams(tileWidth,tileWidth*3/5).apply {
        leftMargin=leftAt(i)
        topMargin=topAt(i)
    }

    private fun populate(){
        cancelMove()
        removeAllViews()
        cards.clear()
        val strip=FrameLayout(context)
        showingArt=context.options.getBoolean("storeArt",true)
        val tiles=linkedMapOf<String,ImageView>()
        mode=selectedMode()
        displayed=context.options.orderedApps(television,entries)
        if(displayed.isEmpty()){
            addView(TextView(context).apply{
                text=context.getString(R.string.all_hidden)
                setTextColor(Color.LTGRAY);gravity=Gravity.CENTER
            },MATCH_PARENT,MATCH_PARENT)
            return
        }
        displayed.forEachIndexed { i,(id,title) ->
            val tile=FrameLayout(context).apply{
                background=GradientDrawable().apply{
                    cornerRadius=context.px(10).toFloat()
                    setColor(Color.HSVToColor(floatArrayOf(Math.floorMod(id.hashCode(),360).toFloat(),.66f,.73f)))
                }
                clipToOutline=true
                contentDescription=title
                isFocusable=true
                setOnClickListener{launch(id)}
                setOnLongClickListener{beginMove(it)}
                val style=context.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
                foreground=style.getDrawable(0)
                style.recycle()
            }
            tile.addView(TextView(context).apply{
                text=title;gravity=Gravity.CENTER;setTextColor(Color.WHITE)
                typeface=Typeface.DEFAULT_BOLD
                setPadding(context.px(4),0,context.px(4),0)
                setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
                importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
            },MATCH_PARENT,MATCH_PARENT)
            val art=ImageView(context).apply {scaleType=ImageView.ScaleType.CENTER_CROP}
            tile.addView(art,MATCH_PARENT,MATCH_PARENT)
            val asset=ArtworkCatalog.bundled(id,title,showingArt)
            val image=asset?.let{StoreArtwork.bundled(context,it,tileWidth)}
            if(image==null)tiles[id]=art
            else {
                art.setBackgroundColor(0xff19191b.toInt())
                if(image.width==image.height)art.scaleType=ImageView.ScaleType.FIT_CENTER
                art.setImageBitmap(image)
            }
            cards.add(tile)
            strip.addView(tile,slotParams(i))
        }
        addView(strip,LayoutParams(LayoutParams.WRAP_CONTENT,MATCH_PARENT))
        scrollTo(0,0)
        if(showingArt) StoreArtwork.load(context,tiles)
    }
}
