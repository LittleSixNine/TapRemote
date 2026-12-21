package com.tapremote.android

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.widget.*

/** Changes stay in this screen until the user chooses Save. */
class ManualOrderActivity:LocalizedActivity(){
    private lateinit var sections:AppOrder.Sections
    private fun label(value:String,size:Float,color:Int=Color.WHITE)=TextView(this).apply{
        text=value;textSize=size;setTextColor(color);gravity=Gravity.CENTER_VERTICAL
    }
    override fun onSaveInstanceState(out:Bundle){
        super.onSaveInstanceState(out)
        if(::sections.isInitialized){
            out.putStringArray("order",sections.shown.toTypedArray())
            out.putStringArray("hidden",sections.hidden.toTypedArray())
        }
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val tv=intent.getStringExtra("tv").orEmpty()
        val apps=intent.getStringArrayExtra("ids").orEmpty().zip(intent.getStringArrayExtra("names").orEmpty())
        if(tv.isBlank() || apps.isEmpty()){finish();return}
        val draft=state?.getStringArray("order")?.toList()
        val mode=options.orderMode(tv)
        val usage=options.usage(tv)
        val baseline=AppOrder.arrange(apps,mode,options.savedIds(tv),usage=usage,region=systemCountry()).map{it.first}
        val titles=apps.toMap()
        val hidden=(state?.getStringArray("hidden")?.toList()?:options.hiddenIds(tv)).filter{it in titles}
        sections=AppOrder.Sections(draft?:baseline.filterNot{it in hidden},hidden)
        fun followsMode()=sections.follows(baseline)
        fun save(manual:Boolean){
            if(manual)options.saveOrder(tv,sections.shown,sections.hidden)
            else options.saveHidden(tv,sections.hidden)
            Toast.makeText(this,getString(R.string.saved_for, tv),Toast.LENGTH_SHORT).show()
            finish()
        }
        val root=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setOnApplyWindowInsetsListener{v,b->
                v.setPadding(px(14)+b.systemWindowInsetLeft,px(8)+b.systemWindowInsetTop,
                    px(14)+b.systemWindowInsetRight,px(12)+b.systemWindowInsetBottom);b
            }
        }
        val muted=0xffacacb2.toInt()
        val accent=0xffecd8b0.toInt()
        root.addView(LinearLayout(this).apply{
            gravity=Gravity.CENTER_VERTICAL
            addView(RemoteIcon(context,"back",19f).apply{contentDescription=getString(R.string.cancel);setOnClickListener{finish()}},px(46),px(50))
            addView(label(getString(R.string.sort_hide),21f).apply{
                typeface=Typeface.DEFAULT_BOLD
                breakStrategy=android.text.Layout.BREAK_STRATEGY_BALANCED
            },LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
            addView(label(getString(R.string.save),17f,accent).apply{
                gravity=Gravity.CENTER;isFocusable=true;maxLines=1
                setAutoSizeTextTypeUniformWithConfiguration(11,17,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                setOnClickListener{
                    if(followsMode())save(false)
                    else if(mode==AppOrder.FREQUENCY)confirmCustomOrder(context){save(true)}
                    else save(true)
                }
            },px(68),px(50))
        })
        root.addView(label(tv,15f,accent).apply{setPadding(px(12),px(10),px(12),0);maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
        val instructions=label("",14f,muted).apply{setPadding(px(12),px(6),px(12),px(16))}
        root.addView(instructions)
        val tiles=linkedMapOf<String,ImageView>()
        val icons=apps.associate{(id,name)->
            val art=ImageView(this).apply{
                background=GradientDrawable().apply{setColor(0xff242425.toInt());cornerRadius=px(6).toFloat()}
                clipToOutline=true
            }
            val image=ArtworkCatalog.bundled(id,name,options.getBoolean("storeArt",true))
                ?.let{StoreArtwork.bundled(this,it,px(54))}
            if(image==null)tiles[id]=art else art.setImageBitmap(image)
            id to art
        }
        val header=label(getString(R.string.hidden),16f).apply{setPadding(px(12),px(14),px(12),px(8))}
        val lists=mutableListOf<ListView>()
        val hints=mutableListOf<TextView>()
        val panels=mutableListOf<FrameLayout>()
        val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            color=muted;strokeWidth=2.5f*resources.displayMetrics.density;strokeCap=Paint.Cap.ROUND
        }
        fun refresh(){
            instructions.text=when{
                mode==AppOrder.FREQUENCY && followsMode()->getString(R.string.frequency_hint)
                mode==AppOrder.FREQUENCY->getString(R.string.custom_change)
                else->getString(R.string.drag_help)
            }
            val n=sections.hidden.size
            header.text=if(n==0)getString(R.string.hidden) else getString(R.string.hidden_count, n)
            val lp=panels[1].layoutParams as LinearLayout.LayoutParams
            lp.weight=when(n){0,1->.24f;2->.38f;else->.52f}
            panels[1].layoutParams=lp
            for((index,list) in lists.withIndex()){
                val adapter=list.adapter as BaseAdapter
                adapter.notifyDataSetChanged()
                hints[index].visibility=if(adapter.count==0)View.VISIBLE else View.GONE
            }
        }
        fun move(id:String,hide:Boolean,pos:Int){
            sections=sections.drop(id,hide,pos,if(followsMode())baseline else null)
            refresh()
        }
        val slop=ViewConfiguration.get(this).scaledTouchSlop
        fun section(hide:Boolean){
            val panel=FrameLayout(this).apply{
                background=GradientDrawable().apply{setColor(0xff151516.toInt());cornerRadius=px(22).toFloat()}
                clipToOutline=true
            }
            val hint=label(if(hide)getString(R.string.drop_hide) else getString(R.string.drop_restore),14f,muted).apply{gravity=Gravity.CENTER}
            val list=ListView(this).apply{divider=null;itemsCanFocus=true}
            panels.add(panel);hints.add(hint);lists.add(list)
            panel.addView(list,MATCH_PARENT,MATCH_PARENT)
            panel.addView(hint,MATCH_PARENT,MATCH_PARENT)
            root.addView(panel,LinearLayout.LayoutParams(MATCH_PARENT,0,1f))
            fun ids()=if(hide)sections.hidden else sections.shown
            val adapter=object:BaseAdapter(){
                override fun getCount()=ids().size
                override fun getItem(i:Int)=ids()[i]
                override fun getItemId(i:Int)=i.toLong()
                override fun getView(i:Int,old:View?,parent:ViewGroup):View{
                    val id=getItem(i)
                    val name=titles.getValue(id)
                    val row=LinearLayout(this@ManualOrderActivity).apply{
                        gravity=Gravity.CENTER_VERTICAL;minimumHeight=px(66)
                        tag=id
                    }
                    row.addView(label(if(hide)"·" else "${i+1}",14f,muted).apply{gravity=Gravity.CENTER},px(40),WRAP_CONTENT)
                    val icon=icons.getValue(id)
                    (icon.parent as? ViewGroup)?.removeView(icon)
                    row.addView(icon,px(54),px(33))
                    row.setOnLongClickListener{v->
                        if(icon.drawable!=null)v.startDragAndDrop(null,AppDragShadow(icon),v,View.DRAG_FLAG_OPAQUE)
                        else v.startDragAndDrop(null,View.DragShadowBuilder(v),v,View.DRAG_FLAG_OPAQUE)
                    }
                    val details=LinearLayout(this@ManualOrderActivity).apply{
                        orientation=LinearLayout.VERTICAL
                        setPadding(px(10),px(6),0,px(6))
                        addView(label(name,15f).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END})
                        if(mode==AppOrder.FREQUENCY)addView(label(getString(R.string.launches, usage[id]?:0L),12f,muted))
                    }
                    row.addView(details,LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
                    val grip=object:View(this@ManualOrderActivity){
                        override fun onDraw(c:Canvas){
                            val x=width*.5f
                            for(k in -1..1){
                                val y=height*.5f+k*px(6)
                                c.drawLine(x-px(10),y,x+px(10),y,ink)
                            }
                        }
                    }
                    grip.contentDescription=getString(R.string.drag_app, name)
                    grip.setOnClickListener{
                        PopupMenu(this@ManualOrderActivity,grip).apply{
                            if(i>0)menu.add(getString(R.string.move_up)).setOnMenuItemClickListener{move(id,hide,i-1);true}
                            if(i<ids().size-1)menu.add(getString(R.string.move_down)).setOnMenuItemClickListener{move(id,hide,i+1);true}
                            menu.add(if(hide)getString(R.string.restore) else getString(R.string.hidden)).setOnMenuItemClickListener{move(id,!hide,Int.MAX_VALUE);true}
                            show()
                        }
                    }
                    var down=0f
                    var dragging=false
                    grip.setOnTouchListener{v,event->
                        when(event.actionMasked){
                            MotionEvent.ACTION_DOWN->{
                                down=event.rawY;dragging=false
                                v.parent.requestDisallowInterceptTouchEvent(true)
                            }
                            MotionEvent.ACTION_MOVE->if(!dragging && kotlin.math.abs(event.rawY-down)>slop){
                                dragging=true
                                row.performLongClick()
                            }
                            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
                                v.parent.requestDisallowInterceptTouchEvent(false)
                                if(!dragging && event.actionMasked==MotionEvent.ACTION_UP)v.performClick()
                            }
                        }
                        true
                    }
                    row.addView(grip,px(56),px(56))
                    return row
                }
            }
            list.adapter=adapter
            var highlighted:View?=null
            var y=0
            fun location():Int=list.pointToPosition(list.width/2,y).let{if(it<0)adapter.count else it}
            fun highlight(){
                highlighted?.setBackgroundColor(Color.TRANSPARENT)
                highlighted=list.getChildAt(location()-list.firstVisiblePosition)
                highlighted?.setBackgroundColor(0xff35312b.toInt())
            }
            val scroll=object:Runnable{
                override fun run(){
                    val edge=minOf(px(46),list.height/4)
                    val step=when{y<edge->-px(6);y>list.height-edge->px(6);else->return}
                    if(!list.canScrollVertically(step))return
                    list.scrollListBy(step)
                    highlight()
                    list.postOnAnimation(this)
                }
            }
            panel.setOnDragListener{_,event->
                val id=(event.localState as? View)?.tag as? String ?:return@setOnDragListener false
                list.removeCallbacks(scroll)
                highlighted?.setBackgroundColor(Color.TRANSPARENT)
                highlighted=null
                hint.setTextColor(muted)
                when(event.action){
                    DragEvent.ACTION_DRAG_LOCATION,DragEvent.ACTION_DROP->{
                        y=event.y.toInt().coerceIn(0,maxOf(0,list.height-1))
                        if(event.action==DragEvent.ACTION_DROP)move(id,hide,location())
                        else{
                            hint.setTextColor(accent)
                            highlight()
                            list.postOnAnimation(scroll)
                        }
                    }
                }
                true
            }
        }
        section(false)
        root.addView(header,MATCH_PARENT,WRAP_CONTENT)
        section(true)
        refresh()
        setContentView(root)
        StoreArtwork.load(this,tiles)
    }
}
