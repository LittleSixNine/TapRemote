package com.tapremote.android

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.widget.*

internal class RemoteSettings(private val host:Activity, private val update:()->Unit) {
    private val pref=host.getSharedPreferences("remote",0)
    private val dialog=host.darkPageDialog()
    private val column=vertical()
    private val secondary=0xff99999f.toInt()
    private var expanded:View?=null
    private var arrow:View?=null
    private fun dp(v:Int)=host.px(v)
    private fun vertical()=LinearLayout(host).apply {orientation=LinearLayout.VERTICAL}
    private fun text(label:String,size:Float,muted:Boolean=false,bold:Boolean=false)=TextView(host).apply{
        text=label; textSize=size; setTextColor(if(muted)secondary else -1)
        gravity=Gravity.CENTER_VERTICAL or Gravity.START
        if(bold) typeface=Typeface.DEFAULT_BOLD
        includeFontPadding=false
        setLineSpacing(dp(2).toFloat(),1f)
    }
    private fun fill(color:Int,r:Int)=GradientDrawable().apply {setColor(color);cornerRadius=dp(r).toFloat()}
    private fun frame()=fill(0xff121212.toInt(),24).apply{setStroke(dp(1),0xff343434.toInt())}
    private fun group(label:String,content:LinearLayout.()->Unit){
        column.addView(text(label,14f,true,true).apply{setPadding(dp(14),dp(22),0,dp(8))})
        column.addView(vertical().apply {
            background=frame();clipToOutline=true
            setPadding(dp(1),dp(1),dp(1),dp(1))
            content()
        },MATCH_PARENT,WRAP_CONTENT)
    }
    private fun LinearLayout.row(label:String, value:TextView?, description:TextView?, end:View, action:()->Unit){
        val row=LinearLayout(host).apply{
            gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(16),dp(13),dp(16),dp(13))
            minimumHeight=dp(56)
            isFocusable=true
            val highlight=host.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            foreground=highlight.getDrawable(0)
            highlight.recycle()
            setOnClickListener{action()}
        }
        val labels=vertical()
        val title=text(label,16f)
        if(value!=null && title.paint.measureText(label)+value.paint.measureText(value.text.toString()) <=
            dp(host.resources.configuration.screenWidthDp-128) &&
            host.resources.configuration.fontScale<=1.15f){
            labels.addView(LinearLayout(host).apply{
                gravity=Gravity.CENTER_VERTICAL
                addView(title,LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
                addView(value,LinearLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT).apply{marginStart=dp(8)})
            })
        }else{
            labels.addView(title)
            if(value!=null)labels.addView(value)
        }
        description?.let { v->
            labels.addView(v,LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply {topMargin=dp(4)})
        }
        row.addView(labels,LinearLayout.LayoutParams(0,WRAP_CONTENT,1f).apply {marginEnd=dp(14)})
        row.addView(end)
        if(childCount>0)addView(View(host).apply{setBackgroundColor(0xff29292b.toInt())},
            LinearLayout.LayoutParams(MATCH_PARENT,1).apply{marginStart=dp(16)})
        addView(row,MATCH_PARENT,WRAP_CONTENT)
    }
    private fun chevron(kind:String)=RemoteIcon(host,kind,17f).apply {
        currentColor=secondary
        layoutParams=LinearLayout.LayoutParams(dp(18),dp(24))
    }
    private fun LinearLayout.action(label:String,block:()->Unit)=row(label,null,null,chevron("right")){
        dialog.dismiss();block()
    }
    private fun collapse(){
        expanded?.visibility=View.GONE
        arrow?.animate()?.rotation(0f)?.setDuration(150)
        expanded=null;arrow=null
    }
    private fun LinearLayout.choice(label:String,key:String,names:List<String>,default:Int,
                                    descriptions:List<String> = emptyList(), values:List<Int> = names.indices.toList()) {
        var index=if(key=="volumeKeys") {if(pref.getBoolean(key,false))1 else 0}
                  else values.indexOf(pref.getInt(key,default)).coerceAtLeast(0)
        val value=text(names[index],15f,true)
        val info=if(descriptions.isEmpty()) null else text(descriptions[index],14f,true)
        val choices=vertical().apply { visibility=View.GONE }
        val mark=chevron("down")
        if(info!=null)choices.addView(info.apply{setPadding(dp(16),0,dp(16),dp(12))})
        val firstOption=choices.childCount
        row(label,value,null,mark){
            val open=expanded!==choices
            collapse()
            if(open){
                expanded=choices; arrow=mark
                mark.animate().rotation(180f).setDuration(150)
                choices.visibility=View.VISIBLE
                choices.alpha=0f; choices.animate().alpha(1f).setDuration(140)
            }
        }
        fun highlight(){
            for(i in names.indices){
                val option=choices.getChildAt(firstOption+i) as LinearLayout
                val check=option.getChildAt(option.childCount-1) as RemoteIcon
                option.isSelected=i==index
                option.setBackgroundColor(if(i==index)0xff252525.toInt() else Color.TRANSPARENT)
                check.currentColor=if(i==index)Color.BLACK else Color.TRANSPARENT
                check.background=fill(if(i==index)-1 else 0xff303030.toInt(),16)
            }
        }
        names.forEachIndexed { i,name->
            val option=LinearLayout(host).apply{
                gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(18),0,dp(18),0)
                if(key=="navigation"){
                    addView(RemoteIcon(host,listOf("swipe","pad","ring")[i],21f),LinearLayout.LayoutParams(dp(22),dp(26)).apply{marginEnd=dp(12)})
                }
                addView(text(name,16f),LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
                addView(RemoteIcon(host,"check",16f),dp(22),dp(22))
                setOnClickListener {
                    index=i
                    if(key=="volumeKeys")pref.edit().putBoolean(key,i==1).apply()
                    else if(key=="navigation")pref.selectNavigation(values[i])
                    else pref.edit().putInt(key,values[i]).apply()
                    value.text=name
                    info?.text=descriptions[i]
                    highlight();collapse();update()
                }
            }
            option.minimumHeight=dp(52)
            choices.addView(option,MATCH_PARENT,WRAP_CONTENT)
        }
        highlight()
        addView(choices,MATCH_PARENT,WRAP_CONTENT)
    }
    private fun LinearLayout.toggle(label:String,key:String,desc:String?,default:Boolean=false){
        val track=FrameLayout(host).apply{
            layoutDirection=View.LAYOUT_DIRECTION_LTR
            layoutParams=LinearLayout.LayoutParams(dp(52),dp(32))
            val knob=View(host)
            addView(knob,FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER_VERTICAL))
            fun render(active:Boolean){
                background=fill(if(active)-1 else 0xff363636.toInt(),18)
                knob.background=fill(if(active) Color.BLACK else secondary,14)
                knob.translationX=dp(if(active != (host.resources.configuration.layoutDirection==View.LAYOUT_DIRECTION_RTL))24 else 4).toFloat()
                contentDescription=if(active)host.getString(R.string.enabled) else host.getString(R.string.disabled)
            }
            render(pref.getBoolean(key,default))
            tag=Runnable {
                val next=!pref.getBoolean(key,default)
                if(key=="media" && next && android.os.Build.VERSION.SDK_INT>=33 &&
                    host.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                    host.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),107)
                }
                pref.edit().putBoolean(key,next).apply()
                if(key=="storeArt")RemoteWidget.refresh(host)
                render(next);update()
            }
        }
        row(label,null,desc?.let{text(it,14f,true)},track){(track.tag as Runnable).run()}
    }
    private fun LinearLayout.help(title:String,body:String){
        row(title,null,null,chevron("right")){
            AlertDialog.Builder(host,android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title).setMessage(body).setPositiveButton(host.getString(R.string.got_it),null).show()
        }
    }

    private fun capabilityReport(tv:AppleTvEndpoint){
        val report=AlertDialog.Builder(host,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(R.string.capabilities).setMessage(" ").setPositiveButton(R.string.ok,null).show()
        report.styleMediaPanel()
        WidgetPlayback.observe(report){
            val caps=WidgetPlayback.capabilities(tv)
            val item=caps.item
            val lines=mutableListOf(WidgetPlayback.status(host,tv.name),"")
            fun line(label:Int,state:Availability){
                val text=when(state){
                    Availability.AVAILABLE->R.string.cap_yes
                    Availability.TEMPORARY->R.string.cap_wait
                    Availability.UNSUPPORTED->R.string.cap_no
                    Availability.UNKNOWN->R.string.cap_unknown
                }
                lines.add(host.getString(label)+"  ·  "+host.getString(text))
            }
            fun field(label:Int,present:Boolean)=line(label,when{
                present->Availability.AVAILABLE
                item==null->Availability.TEMPORARY
                else->Availability.UNKNOWN
            })
            field(R.string.item_title,!item?.title.isNullOrBlank())
            field(R.string.item_art,item?.art!=null)
            field(R.string.item_duration,item?.duration!=null)
            field(R.string.item_position,item?.elapsed!=null)
            field(R.string.media_format,item?.mediaTypeKnown==true)
            field(R.string.item_rate,item?.rateKnown==true)
            lines.add("")
            line(R.string.playback,caps.status(MediaAction.PLAY))
            line(R.string.pause,caps.status(MediaAction.PAUSE))
            line(R.string.rewind,caps.status(MediaAction.BACK))
            line(R.string.fast_forward,caps.status(MediaAction.FORWARD))
            line(R.string.track_prev,caps.status(MediaAction.PREVIOUS))
            line(R.string.track_next,caps.status(MediaAction.NEXT))
            line(R.string.seek_position,caps.status(MediaAction.SEEK))
            line(R.string.change_rate,caps.status(MediaAction.RATE))
            report.setMessage(lines.joinToString("\n"))
        }
    }

    private fun LinearLayout.infrared(tv:String?){
        val hint=when{
            !IrDevice.available(host)->host.getString(R.string.no_ir)
            tv==null->host.getString(R.string.pair_brand)
            else->IrDevice.saved(host,tv)?.let{host.getString(R.string.linked)+" · "+it.title}
                ?:host.getString(R.string.direct_volume)
        }
        row(host.getString(R.string.ir_button),null,text(hint,14f,true),chevron("right")){
            fun manage(){
                dialog.dismiss()
                host.startActivity(android.content.Intent(host,IrActivity::class.java).putExtra("tv",tv))
            }
            if(IrDevice.available(host))manage()
            else AlertDialog.Builder(host,android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(host.getString(R.string.ir_disabled))
                .setMessage(host.getString(R.string.ir_routing))
                .setPositiveButton(host.getString(R.string.got_it),null)
                .setNeutralButton(host.getString(R.string.manage_remotes)){_,_->manage()}.show()
        }
    }
    fun show(keyboard:()->Unit={},volume:()->Unit={},devices:()->Unit={},disconnect:()->Unit={},connected:Boolean=true,tvName:String?=null,manualOrder:()->Unit={}){
        val layout=vertical().apply {
            setBackgroundColor(Color.BLACK)
            padForSystemBars(horizontal=dp(20),minTop=dp(46))
        }
        val header=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL}
        header.addView(RemoteIcon(host,"back",19f).apply{contentDescription=host.getString(R.string.back);setOnClickListener{dialog.dismiss()}},dp(48),dp(48))
        header.addView(text(host.getString(R.string.settings),20f).apply{setPadding(dp(16),0,0,0)})
        layout.addView(header,MATCH_PARENT,dp(48))
        layout.addView(ScrollView(host).apply{addView(column);isVerticalScrollBarEnabled=false},MATCH_PARENT,MATCH_PARENT)
        column.setPadding(0,0,0,dp(40))
        group("TapRemote"){
            row(host.getString(R.string.language),null,text(host.languageLabel(),15f,true),chevron("right")){
                host.chooseLanguage{dialog.dismiss()}
            }
        }
        val preferences=Personalization(host,update)
        group(host.getString(R.string.appearance)){
            action(host.getString(R.string.main_display),preferences::display)
            action(host.getString(R.string.button_layout),preferences::layout)
            action(host.getString(R.string.edit_quick)){editShortcuts(host,update)}
        }
        group(host.getString(R.string.controls)){
            choice(host.getString(R.string.navigation),"navigation",listOf(host.getString(R.string.swipe),host.getString(R.string.touch),host.getString(R.string.dpad)),0,
                listOf(host.getString(R.string.swipe_description),host.getString(R.string.touch_description),host.getString(R.string.ring_hint)))
            choice(host.getString(R.string.sensitivity),"speed",listOf(host.getString(R.string.low),host.getString(R.string.medium),host.getString(R.string.high)),1)
            action(host.getString(R.string.dial_speed),preferences::dial)
            action(host.getString(R.string.feedback_force),preferences::haptics)
            toggle(host.getString(R.string.night_mode),"night",null)
            toggle(host.getString(R.string.keep_awake),"awake",null)
        }
        group(host.getString(R.string.volume)){
            choice(host.getString(R.string.volume_buttons),"volumeKeys",listOf(host.getString(R.string.on_screen),host.getString(R.string.side_keys)),0,
                listOf(host.getString(R.string.screen_volume),host.getString(R.string.side_volume)))
            infrared(tvName?:TelevisionList(host).selected()?.name)
        }
        group(host.getString(R.string.playback)){
            if(connected && tvName!=null)row(host.getString(R.string.capabilities),null,null,chevron("right")){
                TelevisionList(host).get(tvName)?.let(::capabilityReport)
            }
            val steps=listOf(5,10,15,30)
            val durations=steps.map{host.getString(R.string.seconds, it)}
            choice(host.getString(R.string.forward_time),"next",durations,10,values=steps)
            choice(host.getString(R.string.rewind_time),"previous",durations,10,values=steps)
        }
        group(host.getString(R.string.tv_apps)){
            toggle(host.getString(R.string.swipe_apps),"appLauncher",null,true)
            if(tvName!=null){
                choice(host.getString(R.string.app_order),AppOrder.modeKey(tvName),
                    listOf(host.getString(R.string.default_order),host.getString(R.string.by_usage)),
                    AppOrder.DEFAULT,listOf(host.getString(R.string.manual_description),host.getString(R.string.usage_description)),
                    values=listOf(AppOrder.DEFAULT,AppOrder.FREQUENCY))
                action(host.getString(R.string.sort_hide),manualOrder)
                row(host.getString(R.string.clear_usage),null,null,chevron("right")){
                    AlertDialog.Builder(host,android.R.style.Theme_Material_Dialog_Alert)
                        .setTitle(host.getString(R.string.clear_usage_title, tvName))
                        .setMessage(host.getString(R.string.clear_usage_body))
                        .setNegativeButton(host.getString(R.string.cancel),null).setPositiveButton(host.getString(R.string.clear)){_,_->
                            synchronized(pref){pref.edit().remove(AppOrder.usageKey(tvName)).apply()}
                            update()
                            Toast.makeText(host,host.getString(R.string.cleared),Toast.LENGTH_SHORT).show()
                        }.show()
                }
            }
            toggle(host.getString(R.string.store_art),"storeArt",host.getString(R.string.art_description),true)
        }
        group(host.getString(R.string.shortcuts)){
            if(connected && tvName!=null)action(host.getString(R.string.sleep_timer)){
                val tv=TelevisionList(host).get(tvName)
                if(tv!=null)showSleepTimer(host,tv,update)
            }
            toggle(host.getString(R.string.media_controls),"media",host.getString(R.string.media_description))
            if(connected && tvName!=null){
                val details=text("",13f,true)
                WidgetPlayback.observe(dialog){details.text=WidgetPlayback.status(host,tvName)}
                row(host.getString(R.string.widget_details),null,details,chevron("right")){
                    TelevisionList(host).get(tvName)?.let { authorizeDetails(host,it) }
                }
            }
            action(host.getString(R.string.add_widget)){
                val manager=android.appwidget.AppWidgetManager.getInstance(host)
                val component=android.content.ComponentName(host,RemoteWidget::class.java)
                if(!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(component,null,null))
                    Toast.makeText(host,host.getString(R.string.widget_tip),Toast.LENGTH_LONG).show()
            }
            action(host.getString(R.string.add_tile)){
                val tileName=host.getString(R.string.tile_label)
                if(android.os.Build.VERSION.SDK_INT>=33) {
                    host.getSystemService(android.app.StatusBarManager::class.java).requestAddTileService(
                        android.content.ComponentName(host,RemoteTile::class.java),tileName,
                        android.graphics.drawable.Icon.createWithResource(host,R.drawable.ic_tile_remote),host.mainExecutor
                    ){ result->if(result<0 || result>=1000) Toast.makeText(host,host.getString(R.string.tile_edit, tileName),Toast.LENGTH_LONG).show()}
                }else Toast.makeText(host,host.getString(R.string.tile_help, tileName),Toast.LENGTH_LONG).show()
            }
        }
        if(connected)group(host.getString(R.string.devices)){
            action(host.getString(R.string.adjust_volume),volume);action(host.getString(R.string.keyboard),keyboard)
            action(host.getString(R.string.change_tv),devices); action(host.getString(R.string.disconnect),disconnect)
        }
        group(host.getString(R.string.help_privacy)){
            action(host.getString(R.string.setup_replay)){Welcome.replay(host)}
            help(host.getString(R.string.guide),host.getString(R.string.guide_text))
            help(host.getString(R.string.connection_help),host.getString(R.string.connection_text))
            help(host.getString(R.string.pairing_help),host.getString(R.string.forget_text))
            help(host.getString(R.string.privacy),host.getString(R.string.privacy_text))
        }
        column.addView(text("TapRemote   ${host.packageManager.getPackageInfo(host.packageName,0).versionName}",13f,true).apply{gravity=Gravity.CENTER;setPadding(0,dp(36),0,0)})
        dialog.setContentView(layout)
        dialog.show()
    }
}
