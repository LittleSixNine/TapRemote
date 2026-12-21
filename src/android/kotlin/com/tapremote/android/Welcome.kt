package com.tapremote.android

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*

/** Shared phone setup layout. Discovery and PIN verification stay with the existing activities. */
internal class Welcome(private val host:Activity,step:Int,back:(()->Unit)?=null,skip:(()->Unit)?=null):
    LinearLayout(host) {
    companion object {
        const val EXTRA="setup"
        fun isCompleted(ctx:Context)=ctx.options.getBoolean("welcome_done",false)
        fun replay(host:Activity){
            host.startActivity(Intent(host,MainActivity::class.java).putExtra(EXTRA,true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }
    private val muted=0xffb0b0b8.toInt()
    private val accent=0xffffbd65.toInt()
    private val panel=0xff141416.toInt()
    private fun dp(v:Int)=host.px(v)
    private val body=LinearLayout(host).apply{
        orientation=VERTICAL
        gravity=Gravity.CENTER
        setPadding(0,dp(12),0,dp(12))
    }
    private fun shape(color:Int,r:Int=18)=GradientDrawable().apply{
        setColor(color);cornerRadius=dp(r).toFloat()
    }
    fun label(value:String,size:Float=16f,fg:Int=muted,bold:Boolean=false)=TextView(host).apply{
        text=value;textSize=size;setTextColor(fg)
        gravity=Gravity.CENTER
        if(bold)typeface=Typeface.DEFAULT_BOLD
        setLineSpacing(0f,1.08f)
    }
    fun button(value:String,primary:Boolean=false,click:()->Unit)=label(value,16f,
        if(primary)Color.BLACK else Color.WHITE,primary).apply{
        setPadding(dp(12),dp(10),dp(12),dp(10))
        minimumHeight=dp(if(primary)54 else 48)
        background=RippleDrawable(ColorStateList.valueOf(0x40888888),shape(if(primary)Color.WHITE else panel),null)
        setOnClickListener{click()}
    }
    init {
        orientation=VERTICAL
        setBackgroundColor(Color.BLACK)
        setOnApplyWindowInsetsListener{v,b->
            v.setPadding(dp(22)+b.systemWindowInsetLeft,dp(6)+b.systemWindowInsetTop,
                dp(22)+b.systemWindowInsetRight,dp(14)+b.systemWindowInsetBottom)
            b
        }
        val header=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL}
        if(back!=null)header.addView(RemoteIcon(host,"back",19f).apply{
            contentDescription=host.getString(R.string.back)
            setOnClickListener{back()}
        },dp(48),dp(48))
        header.addView(View(host),LayoutParams(0,dp(48),1f))
        if(skip!=null)header.addView(button(host.getString(R.string.setup_skip),click=skip).apply{
            background=null;setTextColor(muted)
        })
        addView(header,MATCH_PARENT,WRAP_CONTENT)
        addView(ScrollView(host).apply{
            isFillViewport=true
            addView(body,MATCH_PARENT,WRAP_CONTENT)
        },LayoutParams(MATCH_PARENT,0,1f))
        if(step>0)addView(LinearLayout(host).apply{
            gravity=Gravity.CENTER
            setPadding(0,dp(10),0,dp(16))
            for(i in 1..5)addView(View(host).apply{
                background=shape(if(i==step)accent else 0xff46464b.toInt(),4)
            },LayoutParams(dp(if(i==step)18 else 6),dp(6)).apply{marginEnd=dp(6)})
        },MATCH_PARENT,WRAP_CONTENT)
        if(step>1){
            translationX=dp(42).toFloat()*(if(resources.configuration.layoutDirection==LAYOUT_DIRECTION_RTL)-1 else 1)
            alpha=0f
            animate().translationX(0f).alpha(1f).setDuration(210).start()
        }
    }
    fun add(view:View,margin:Int=14,height:Int=WRAP_CONTENT){
        body.addView(view,LayoutParams(MATCH_PARENT,height).apply{topMargin=dp(margin)})
    }
    fun heading(id:Int){
        add(label(host.getString(id),if(resources.configuration.screenWidthDp<360)25f else 29f,Color.WHITE,true))
    }
    fun action(id:Int,click:()->Unit){
        addView(button(host.getString(id),true,click),MATCH_PARENT,WRAP_CONTENT)
    }
    fun intro(connect:()->Unit){
        add(ImageView(host).apply{setImageResource(R.mipmap.launcher);scaleType=ImageView.ScaleType.FIT_CENTER},0,dp(100))
        heading(R.string.welcome)
        add(label(host.getString(R.string.setup_connect),18f),8)
        action(R.string.get_started,connect)
        addView(button(host.getString(R.string.privacy)){
            AlertDialog.Builder(host).setTitle(R.string.privacy).setMessage(R.string.welcome_privacy)
                .setPositiveButton(R.string.ok,null).show()
        }.apply{background=null;textSize=14f;setTextColor(muted)},MATCH_PARENT,WRAP_CONTENT)
    }
    fun devices(list:LinearLayout,help:()->Unit,retry:()->Unit){
        add(RemoteIcon(host,"tv",50f),0,dp(62))
        heading(R.string.choose_your_tv)
        add(label(host.getString(R.string.wifi_guide)))
        list.background=shape(panel)
        add(list,24)
        add(button(host.getString(R.string.not_found),click=help).apply{background=null},4)
        action(R.string.retry,retry)
    }

    private fun choices(names:List<String>,selected:Int,preview:Boolean,choose:(Int)->Unit){
        val row=LinearLayout(host)
        val cards=mutableListOf<LinearLayout>()
        fun select(index:Int){
            cards.forEachIndexed { i,card->
                card.isSelected=i==index
                card.background=shape(if(i==index)0xff29231e.toInt() else panel).apply{
                    if(i==index)setStroke(dp(2),accent)
                }
                (card.getChildAt(0) as RemoteIcon).currentColor=if(i==index)accent else Color.TRANSPARENT
            }
            choose(index)
        }
        names.forEachIndexed { i,name->
            val card=LinearLayout(host).apply{
                orientation=VERTICAL
                gravity=Gravity.CENTER_HORIZONTAL
                setPadding(dp(8),dp(8),dp(8),dp(16))
                contentDescription=name
                isFocusable=true
                setOnClickListener{select(i)}
                addView(RemoteIcon(host,"check",17f),LayoutParams(dp(24),dp(24)).apply{gravity=Gravity.END})
            }
            cards.add(card)
            if(preview){
                val pad=FrameLayout(host)
                val hint=RemoteIcon(host,if(i==0)"pad" else "check",23f).apply{
                    currentColor=muted
                }
                fun feedback(key:RemoteKey){
                    select(i)
                    hint.kind=when(key){
                        RemoteKey.UP->"up";RemoteKey.DOWN->"down"
                        RemoteKey.LEFT->"back";RemoteKey.RIGHT->"right"
                        else->"check"
                    }
                    hint.currentColor=accent
                    hint.scaleX=1.3f;hint.scaleY=1.3f
                    hint.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
                }
                pad.addView(RemoteSurface(host).apply{
                    small=true;mode=if(i==0)0 else 2;step=16
                    if(i==0)foreground=shape(Color.TRANSPARENT,26).apply{
                        setStroke(dp(1),0xff49494d.toInt())
                    }
                    isFocusable=false;importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
                    tap={feedback(it)}
                    hold={key,down->if(down)feedback(key)}
                },MATCH_PARENT,MATCH_PARENT)
                pad.addView(hint,FrameLayout.LayoutParams(dp(30),dp(30),Gravity.CENTER))
                val side=dp(minOf(112,(resources.configuration.screenWidthDp-100)/2).coerceAtLeast(60))
                card.addView(pad,side,side)
            }
            card.addView(label(name,15f,Color.WHITE,true).apply{setPadding(0,dp(10),0,0)})
            row.addView(card,LayoutParams(0,MATCH_PARENT,1f).apply{if(i==1)marginStart=dp(12)})
        }
        add(row,20)
        select(selected)
    }

    fun navigation(ring:Boolean,choose:(Boolean)->Unit,next:()->Unit){
        heading(R.string.setup_navigation)
        add(label(host.getString(R.string.setup_try)))
        choices(listOf(host.getString(R.string.setup_pad),host.getString(R.string.ring_pad)),if(ring)1 else 0,true){choose(it==1)}
        add(label(host.getString(R.string.swipe_description)+"\n"+host.getString(R.string.dpad_description),15f))
        add(label(host.getString(R.string.change_later),14f))
        action(R.string.next_step,next)
    }

    fun volume(tv:String,side:Boolean,choose:(Boolean)->Unit,test:(RemoteKey)->Unit,refresh:()->Unit,next:()->Unit){
        heading(R.string.setup_volume)
        choices(listOf(host.getString(R.string.on_screen),host.getString(R.string.side_keys)),if(side)1 else 0,false){choose(it==1)}
        val capable=IrDevice.available(host)
        val profile=if(capable)IrDevice.saved(host,tv) else null
        val bound=profile?.keys?.keys?.any{it==IrKey.UP || it==IrKey.DOWN}==true
        add(label(host.getString(R.string.setup_test),15f),24)
        val keys=LinearLayout(host).apply{layoutDirection=LAYOUT_DIRECTION_LTR}
        listOf(RemoteKey.VOLUME_DOWN,RemoteKey.VOLUME_UP).forEachIndexed { i,key->
            keys.addView(button(host.getString(if(i==0)R.string.vol_minus else R.string.vol_plus)){
                test(key)
            }.apply {contentDescription=host.getString(if(i==0)R.string.volume_down else R.string.volume_up)},
                LayoutParams(0,MATCH_PARENT,1f).apply{if(i==1)marginStart=dp(12)})
        }
        add(keys,10)
        if(capable){
            val ir=LinearLayout(host).apply{
                orientation=VERTICAL;setPadding(dp(16),dp(14),dp(16),dp(14));background=shape(panel)
            }
            val toggle=Switch(host).apply {
                text=host.getString(R.string.setup_ir);textSize=16f;setTextColor(Color.WHITE)
                switchPadding=dp(8);minimumHeight=dp(48)
                isChecked=bound
                setOnClickListener{
                    isChecked=bound
                    if(bound){
                        AlertDialog.Builder(host).setMessage(R.string.reset_tv)
                            .setNegativeButton(R.string.cancel,null)
                            .setPositiveButton(R.string.unlink){_,_->
                                IrDevice.bind(host,tv,null)
                                refresh()
                            }.show()
                    }else host.startActivity(Intent(host,IrActivity::class.java).putExtra("tv",tv).putExtra(EXTRA,true))
                }
            }
            ir.addView(toggle,MATCH_PARENT,WRAP_CONTENT)
            ir.addView(label(if(bound)host.getString(R.string.linked)+" · "+profile!!.title
                else host.getString(R.string.setup_ir_help),14f).apply{gravity=Gravity.START;setPadding(0,dp(6),0,0)})
            if(bound)ir.addView(button(host.getString(R.string.manage_remotes)){
                host.startActivity(Intent(host,IrActivity::class.java).putExtra("tv",tv))
            }.apply{background=null;setTextColor(accent)},MATCH_PARENT,WRAP_CONTENT)
            add(ir,22)
        }
        action(R.string.next_step,next)
    }
}
