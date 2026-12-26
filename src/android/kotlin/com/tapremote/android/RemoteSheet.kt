package com.tapremote.android

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import android.util.TypedValue

internal val amber=0xffffbd65.toInt()
internal fun Context.surfaceColor(color:Int,radius:Int=22,edge:Int=0)=GradientDrawable().apply{
    cornerRadius=px(radius).toFloat()
    setColor(color)
    if(edge!=0)setStroke(px(1),edge)
}

internal fun Context.pill(text:String,icon:String?=null,selected:Boolean=false):LinearLayout =
    LinearLayout(this).apply{
        gravity=Gravity.CENTER
        minimumHeight=px(44)
        isFocusable=true
        setPadding(px(5),0,px(5),0)
        background=surfaceColor(if(selected)0xff422e17.toInt() else 0xff29292e.toInt(),28,
            if(selected)0xff876434.toInt() else 0xff333337.toInt())
        val tint=if(selected)amber else Color.WHITE
        if(icon!=null)addView(RemoteIcon(context,icon,19f).apply{currentColor=tint},px(23),px(26))
        if(text.isNotEmpty())addView(mediaLabel(15f).apply{
            setTextColor(tint)
            gravity=Gravity.CENTER
            if(icon!=null)setPaddingRelative(px(3),0,0,0)
            // Single-line scrolling makes auto-size measure against an infinite
            // width. Let the label shrink to fit the real width of its slot.
            maxLines=1
            setHorizontallyScrolling(false)
            this.text=text
            val max=15f*resources.displayMetrics.scaledDensity
            val min=context.px(10).coerceAtMost(max.toInt()-1)
            setAutoSizeTextTypeUniformWithConfiguration(min,max.toInt(),1,TypedValue.COMPLEX_UNIT_PX)
        },if(icon==null)MATCH_PARENT else WRAP_CONTENT,px(42))
        contentDescription=text
        isSelected=selected
        val style=obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
        foreground=style.getDrawable(0)
        style.recycle()
        clipToOutline=true
    }

internal fun LinearLayout.part(child:View,height:Int=WRAP_CONTENT){
    addView(child,LinearLayout.LayoutParams(0,height,1f).apply{
        if(childCount!=0)marginStart=context.px(7)
    })
}

// A bottom panel keeps the target device visible. Header and close action stay
// reachable when content scrolls on a compact display or at larger font sizes.
internal class RemoteSheet(val host:Activity,val title:Int){
    val dialog=Dialog(host,android.R.style.Theme_Material_Dialog_NoActionBar)
    val body=column()
    private val box=column()
    private val scroll=ScrollView(host)
    fun column()=LinearLayout(host).apply{orientation=LinearLayout.VERTICAL}
    fun label(value:String,size:Float=15f,bold:Boolean=false)=host.mediaLabel(size,bold).apply{
        text=value
        gravity=Gravity.CENTER
        ellipsize=null
    }
    init {
        box.background=host.surfaceColor(0xff1b1b1e.toInt(),28,0xff36363b.toInt())
        box.setPadding(host.px(16),host.px(9),host.px(16),host.px(20))
        box.addView(FrameLayout(host).apply{
            addView(label(host.getString(title),18f,true).apply{
                setPadding(host.px(39),0,host.px(39),0)
            },MATCH_PARENT,WRAP_CONTENT)
            addView(RemoteIcon(host,"close",17f).apply{
                contentDescription=host.getString(R.string.cancel)
                setOnClickListener{dialog.dismiss()}
            },FrameLayout.LayoutParams(host.px(42),host.px(44),Gravity.END or Gravity.CENTER_VERTICAL))
            (getChildAt(0) as TextView).minimumHeight=host.px(48)
        },MATCH_PARENT,WRAP_CONTENT)
        scroll.addView(body,MATCH_PARENT,WRAP_CONTENT)
        scroll.isVerticalScrollBarEnabled=false
        box.addView(scroll,MATCH_PARENT,WRAP_CONTENT)
        dialog.setContentView(box)
        dialog.window?.apply{
            setGravity(Gravity.BOTTOM)
            setDimAmount(.6f)
            setBackgroundDrawableResource(android.R.color.transparent)
            if(host.options.getBoolean("night",false))attributes=attributes.apply{screenBrightness=.07f}
            if(android.os.Build.VERSION.SDK_INT>=30)setDecorFitsSystemWindows(true)
        }
    }
    fun put(view:View,margin:Int=10){
        body.addView(view,LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{topMargin=host.px(margin)})
    }
    fun caption(id:Int){
        put(label(host.getString(id),14f).apply{gravity=Gravity.START},16)
    }
    fun choices(texts:List<String>,selected:Int,action:(Int)->Unit):LinearLayout{
        val row=LinearLayout(host)
        texts.forEachIndexed{i,text->
            row.part(host.pill(text,null,i==selected).apply{
                setOnClickListener{pulse(Pulse.LIGHT);action(i)}
            })
        }
        put(row)
        return row
    }
    fun action(text:String,primary:Boolean=false,click:()->Unit):TextView{
        val btn=label(text,16f,true).apply{
            minimumHeight=host.px(51)
            val padding=host.px(9)
            setPadding(padding,padding,padding,padding)
            background=host.surfaceColor(if(primary)amber else 0xff303034.toInt(),27)
            setTextColor(if(primary)0xff261905.toInt() else Color.WHITE)
            setOnClickListener{pulse(Pulse.LIGHT);click()}
        }
        put(btn,14)
        return btn
    }
    fun toggle(id:Int,value:Boolean,save:(Boolean)->Unit){
        put(Switch(host).apply{
            text=host.getString(id)
            setTextColor(Color.WHITE)
            minimumHeight=host.px(48)
            val states=arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf())
            thumbTintList=android.content.res.ColorStateList(states,intArrayOf(amber,Color.LTGRAY))
            trackTintList=android.content.res.ColorStateList(states,intArrayOf(0xff876434.toInt(),0xff535359.toInt()))
            isChecked=value
            setOnCheckedChangeListener{_,enabled->save(enabled)}
        },2)
    }
    fun show(){
        dialog.show()
        val width=host.resources.displayMetrics.widthPixels
        dialog.window?.setLayout(minOf(width-host.px(8),host.px(482)),WRAP_CONTENT)
    }
}

internal fun View.enableSorting(index:Int,group:Any,move:(Int,Int)->Unit){
    setOnLongClickListener{v->
        v.pulse(Pulse.HOLD)
        v.startDragAndDrop(null,View.DragShadowBuilder(v),Pair(group,index),View.DRAG_FLAG_OPAQUE)
    }
    setOnDragListener { v,e->
        val src=e.localState as? Pair<*,*>?:return@setOnDragListener false
        if(src.first!==group)return@setOnDragListener false
        when(e.action){
            DragEvent.ACTION_DRAG_ENTERED->v.alpha=.5f
            DragEvent.ACTION_DRAG_EXITED,DragEvent.ACTION_DRAG_ENDED->v.alpha=1f
            DragEvent.ACTION_DROP->{
                v.alpha=1f
                val i=src.second as Int
                if(i!=index)v.post{move(i,index)}
            }
        }
        true
    }
}
