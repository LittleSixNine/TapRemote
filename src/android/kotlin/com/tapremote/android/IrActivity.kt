package com.tapremote.android

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.widget.*
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/** The binding is a snapshot. Editing or deleting a saved preset cannot change another TV. */
class IrActivity:LocalizedActivity(){
    private val io=Executors.newSingleThreadExecutor()
    private var tv:String?=null
    private var back:(()->Unit)?=null
    private var library:IrLibrary?=null
    private var exporting:String?=null
    private val accent=0xffefd7a5.toInt()
    private fun keyLabel(k:IrKey)=getString(when(k){
        IrKey.UP->R.string.vol_plus
        IrKey.DOWN->R.string.vol_minus
        IrKey.MUTE->R.string.mute
        IrKey.POWER->R.string.power
    })
    private val traditional by lazy{resources.configuration.locales[0].let{
        it.language=="zh" && (it.script=="Hant" || it.country in listOf("TW","HK","MO"))
    }}
    private val capable by lazy{IrDevice.available(this)}
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    private fun column()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun box(color:Int)=GradientDrawable().apply{cornerRadius=px(18).toFloat();setColor(color)}
    private fun label(s:String,size:Float=15f,fg:Int=Color.WHITE)=TextView(this).apply{
        text=s;textSize=size;setTextColor(fg);gravity=Gravity.CENTER_VERTICAL
        setPadding(px(12),px(9),px(12),px(9))
    }
    private fun button(s:String,primary:Boolean=false,action:()->Unit)=label(s,16f,if(primary)Color.BLACK else Color.WHITE).apply{
        background=if(primary)box(accent) else remoteBezel(18)
        gravity=Gravity.CENTER;minHeight=px(52);isFocusable=true
        setOnClickListener{action()}
    }
    private fun LinearLayout.add(v:View){
        addView(v,LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT).apply{bottomMargin=px(9)})
    }
    private fun LinearLayout.pair(a:View,b:View){
        add(LinearLayout(this@IrActivity).apply{
            addView(a,LinearLayout.LayoutParams(0,MATCH_PARENT,1f).apply{marginEnd=px(6)})
            addView(b,LinearLayout.LayoutParams(0,MATCH_PARENT,1f))
        })
    }
    private fun field(h:String)=EditText(this).apply {
        hint=h;textSize=15f;setTextColor(Color.WHITE);setHintTextColor(0xff99999f.toInt())
        setPadding(px(14),px(12),px(14),px(12));background=box(0xff202023.toInt())
        isSingleLine=true;importantForAutofill=View.IMPORTANT_FOR_AUTOFILL_NO
    }
    private fun page(title:String,previous:(()->Unit)?=null,scroll:Boolean=true):LinearLayout{
        back=previous
        val root=column().apply{
            setBackgroundColor(Color.BLACK)
            setOnApplyWindowInsetsListener{v,bars->
                v.setPadding(px(16)+bars.systemWindowInsetLeft,px(10)+bars.systemWindowInsetTop,
                    px(16)+bars.systemWindowInsetRight,px(8)+bars.systemWindowInsetBottom);bars
            }
        }
        val header=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
        header.addView(RemoteIcon(this,"back",19f).apply{
            contentDescription=getString(R.string.back);setOnClickListener{goBack()}
        },px(46),px(50))
        header.addView(label(title,21f).apply{typeface=Typeface.DEFAULT_BOLD})
        root.add(header)
        val body=column()
        val content:View=if(scroll)ScrollView(this).apply{addView(body)} else body
        root.addView(content,LinearLayout.LayoutParams(MATCH_PARENT,0,1f))
        setContentView(root)
        root.requestApplyInsets()
        return body
    }
    private fun goBack(){back?.invoke()?:finish()}
    override fun onBackPressed()=goBack()
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        tv=(state?.getString("tv")?:intent.getStringExtra("tv"))?.takeIf{TelevisionList(this).saved(it)}
        exporting=state?.getString("export")
        if(android.os.Build.VERSION.SDK_INT>=33)
            onBackInvokedDispatcher.registerOnBackInvokedCallback(0){goBack()}
        if(fromSetup && tv!=null)openBrands() else home()
    }
    private val fromSetup get()=intent.getBooleanExtra(Welcome.EXTRA,false)
    private fun exitBrands(){if(fromSetup)finish() else home()}
    override fun onSaveInstanceState(out:Bundle){
        out.putString("tv",tv);out.putString("export",exporting);super.onSaveInstanceState(out)
    }
    override fun onDestroy(){io.shutdown();super.onDestroy()}
    private fun home(){
        val body=page(getString(R.string.ir_volume))
        val name=tv
        body.add(label(if(capable)getString(R.string.ir_setup) else
            getString(R.string.ir_unavailable),14f,accent))
        body.add(label(getString(R.string.current_tv),14f,Color.LTGRAY))
        body.add(button(name?:getString(R.string.choose_paired)){
            val names=TelevisionList(this).all().map{it.name}
            if(names.isEmpty())toast(getString(R.string.pair_first)) else
                AlertDialog.Builder(this).setTitle(getString(R.string.which_tv)).setItems(names.toTypedArray()){_,i->tv=names[i];home()}.show()
        }.apply{
            setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,R.drawable.ic_chevron,0)
            compoundDrawablePadding=px(6)
        })
        val current=name?.let{IrDevice.saved(this,it)}
        if(current!=null){
            body.add(label(getString(R.string.bound)+" · "+current.title+"\n"+current.keys.keys.joinToString(" · "){keyLabel(it)}))
            body.pair(button(getString(R.string.test_remote)){details(current)},button(getString(R.string.unlink)){
                confirm(getString(R.string.reset_tv)){IrDevice.bind(this,name,null);home()}
            })
        }else body.add(label(getString(R.string.default_controls),14f,Color.LTGRAY))
        body.add(button(getString(R.string.choose_brand_audio),true){openBrands()})
        body.pair(button(getString(R.string.import_ir)){pick()},button(getString(R.string.add_manually)){edit(null)})
        body.add(label(getString(R.string.import_help),14f,Color.LTGRAY))
        val custom=IrDevice.custom(this)
        if(custom.isNotEmpty())body.add(label(getString(R.string.my_remotes),17f,accent))
        custom.forEach{p->body.add(button(p.title){details(p,custom=true)})}
    }
    private fun confirm(message:String,yes:()->Unit){
        AlertDialog.Builder(this).setMessage(message).setPositiveButton(getString(R.string.ok)){_,_->yes()}
            .setNegativeButton(getString(R.string.cancel),null).show()
    }
    private fun openBrands(){
        library?.let{chooseBrand(it);return}
        val body=page(getString(R.string.select_brand),::exitBrands)
        body.add(label(getString(R.string.loading_codes)))
        io.execute{
            val lib=runCatching{assets.open("ir/catalog.gz").use{IrLibrary(it)}}.getOrNull()
            runOnUiThread{
                library=lib
                if(!isDestroyed && !isFinishing && body.parent!=null && body.rootView==window.decorView){
                    if(lib!=null)chooseBrand(lib) else toast(getString(R.string.codes_failed))
                }
            }
        }
    }
    private val logos=android.util.LruCache<String,android.graphics.Bitmap>(36)
    private val logoIds by lazy { assets.list("ir/brands").orEmpty().filter{it.endsWith(".png")}.map{it.dropLast(4)}.toSet() }
    // Some vector sources have a square artboard around a narrow wordmark.
    private val bounds by lazy {
        if("bounds.tsv" !in assets.list("ir/brands").orEmpty())emptyMap() else
            assets.open("ir/brands/bounds.tsv").bufferedReader().useLines{lines->
                lines.associate{line->
                    val parts=line.split('\t')
                    parts.first() to parts.drop(1).map(String::toInt)
                }
            }
    }
    private fun brandLogo(id:String):android.graphics.Bitmap?{
        if(id !in logoIds)return null
        logos.get(id)?.let{return it}
        val original=assets.open("ir/brands/$id.png").use{android.graphics.BitmapFactory.decodeStream(it)} ?: return null
        val visible=bounds[id]?.let{(x,y,w,h)->
            if(x>=0 && y>=0 && w>0 && h>0 && x+w<=original.width && y+h<=original.height)
                android.graphics.Bitmap.createBitmap(original,x,y,w,h) else original
        } ?: original
        logos.put(id,visible)
        return visible
    }
    private inner class BrandTile:LinearLayout(this@IrActivity){
        private val logo=ImageView(context).apply{
            scaleType=ImageView.ScaleType.FIT_CENTER
            val pad=px(15)
            setPadding(pad,pad,pad,pad)
        }
        private val word=label("",14f,0xff343439.toInt()).apply{
            gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD;maxLines=2
            setPadding(px(4),0,px(4),0)
            ellipsize=android.text.TextUtils.TruncateAt.END
        }
        private val caption=label("",14f).apply{
            gravity=Gravity.CENTER;setPadding(0,px(8),0,0)
            breakStrategy=android.text.Layout.BREAK_STRATEGY_BALANCED
        }
        init{
            orientation=VERTICAL
            addView(FrameLayout(context).apply{
                background=box(0xfff6f6f7.toInt()).apply{cornerRadius=px(16).toFloat()}
                addView(logo,MATCH_PARENT,MATCH_PARENT)
                addView(word,MATCH_PARENT,MATCH_PARENT)
            },MATCH_PARENT,px(66))
            addView(caption,MATCH_PARENT,WRAP_CONTENT)
        }
        fun bind(name:String,zh:Boolean,count:Int?){
            val id=IrBrands.id(name)
            val title=IrBrands.title(name,zh,traditional)
            val bitmap=brandLogo(id)
            val dark=id=="caixun" || id=="thtf" || id=="emerson" || id=="olevia" || id=="syntaxolevia"
            (getChildAt(0).background as GradientDrawable).setColor(if(dark)0xff30353e.toInt() else 0xfff6f6f7.toInt())
            tooltipText=if(zh && IrBrands.isTransliterated(name))getString(R.string.alias_name, name, title) else null
            logo.setImageBitmap(bitmap)
            word.text=if(bitmap==null)name else ""
            word.requestLayout()
            val repeatName=bitmap==null && title.equals(name,true)
            caption.setTextColor(when{
                count==null->accent
                repeatName->0xffb3b3ba.toInt()
                else->Color.WHITE
            })
            caption.text=if(count!=null){
                if(!repeatName)title else getString(R.string.profile_count, count)
            }else {
                val status=if(id=="redmi"){getString(R.string.try_profile)} else getString(R.string.import_action)
                "$title · $status"
            }
            contentDescription=if(repeatName)"$title, ${caption.text}" else caption.text
        }
    }
    private fun alphabet(grid:ListView,bubble:TextView,sections:Map<Char,Int>):View{
        val letters=sections.keys.toList()
        val hide=Runnable{bubble.visibility=View.GONE}
        fun jump(i:Int){
            val letter=letters[i]
            grid.setSelection(sections.getValue(letter))
            bubble.removeCallbacks(hide)
            bubble.text=letter.toString()
            bubble.visibility=View.VISIBLE
            bubble.postDelayed(hide,480)
        }
        return object:LinearLayout(this@IrActivity){
            init{
                orientation=VERTICAL
                letters.forEachIndexed{i,letter->
                    val item=label(letter.toString(),12f,accent).apply{
                        gravity=Gravity.CENTER;includeFontPadding=false;maxLines=1
                        setAutoSizeTextTypeUniformWithConfiguration(6,12,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                        setPadding(0,0,0,0);typeface=Typeface.DEFAULT_BOLD
                        setOnClickListener{jump(i)}
                    }
                    addView(item,LayoutParams(MATCH_PARENT,0,1f))
                }
            }
            override fun onInterceptTouchEvent(event:MotionEvent)=true
            override fun onTouchEvent(event:MotionEvent):Boolean{
                when(event.actionMasked){
                    MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE->{
                        val i=(event.y*letters.size/height).toInt().coerceIn(letters.indices)
                        jump(i)
                    }
                    MotionEvent.ACTION_UP->performClick()
                    MotionEvent.ACTION_CANCEL->bubble.visibility=View.GONE
                }
                return true
            }
            override fun performClick():Boolean{super.performClick();return true}
        }
    }
    private fun chooseBrand(lib:IrLibrary){
        val zh=resources.configuration.locales[0].language=="zh"
        val all=lib.byBrand
        val names=all.keys.toMutableList()
        for(name in listOf("Redmi","Huawei","Honor"))if(names.none{it.equals(name,true)})names.add(name)
        names.sortWith(compareBy({IrBrands.initial(it,zh)},{IrBrands.order(it,zh)},{it.lowercase()}))
        val (withLogo,withoutLogo)=IrBrands.split(names,logoIds)
        val moreTitle=getString(R.string.more_brands)
        fun browse(more:Boolean,previous:()->Unit){
            val title=if(more)moreTitle else getString(R.string.select_brand)
            val body=page(title,previous,false)
            if(!more)body.add(label(getString(R.string.brand_prompt),15f,Color.LTGRAY).apply{
                setPadding(px(4),0,px(4),px(6))
            })
            val search=field(getString(R.string.brand_search))
            body.add(search)
            val note=label(getString(R.string.no_brand),14f,Color.LTGRAY)
            note.setOnClickListener{pick()}
            body.add(note)
            val list=ListView(this).apply{
                divider=null
                isVerticalScrollBarEnabled=false
                itemsCanFocus=true
            }
            val bubble=label("",32f,Color.BLACK).apply{
                gravity=Gravity.CENTER;background=box(accent);visibility=View.GONE
            }
            val visible=if(more)withoutLogo else withLogo
            val (grid,sections)=if(more)emptyList<List<String>>() to IrBrands.sections(visible,zh)
                else IrBrands.grid(visible,zh)
            val rail=alphabet(list,bubble,sections)
            val area=LinearLayout(this).apply{
                layoutDirection=View.LAYOUT_DIRECTION_LTR
                addView(list,LinearLayout.LayoutParams(0,MATCH_PARENT,1f))
                addView(rail,px(28),MATCH_PARENT)
            }
            body.addView(FrameLayout(this).apply{
                addView(area,MATCH_PARENT,MATCH_PARENT)
                addView(bubble,FrameLayout.LayoutParams(px(68),px(68),Gravity.CENTER))
            },LinearLayout.LayoutParams(MATCH_PARENT,0,1f).apply{rightMargin=-px(10)})
            fun returnHere():()->Unit{
                val root=body.parent as View
                val pos=list.firstVisiblePosition
                val top=list.getChildAt(0)?.top ?: 0
                return {
                    setContentView(root)
                    root.requestApplyInsets()
                    back=previous
                    list.setSelectionFromTop(pos,top)
                }
            }
            fun filter(){
                val q=search.text.toString().trim()
                val query=q.removeSuffix("电视").removeSuffix("電視").removeSuffix("智慧屏").replace(Regex("(?i)^(redmi|honor|huawei|xiaomi|coocaa) *tv$"),"$1").trim().ifEmpty{q}
                fun matches(name:String)=q.isEmpty() || IrBrands.matches(name,query) ||
                    all[name].orEmpty().any{it.name.contains(q,true)}
                val tiles=when{
                    more->emptyList()
                    q.isEmpty()->grid
                    else->withLogo.filter(::matches).chunked(3)
                }
                val textNames=if(more || q.isNotEmpty())withoutLogo.filter(::matches) else emptyList()
                val footer=!more && q.isEmpty() && withoutLogo.isNotEmpty()
                rail.visibility=if(q.isEmpty() && visible.size>15)View.VISIBLE else View.GONE
                bubble.visibility=View.GONE
                note.visibility=if(tiles.isEmpty() && textNames.isEmpty() && !footer)View.VISIBLE else View.GONE
                fun select(selected:String){
                    val restore=returnHere()
                    fun open(key:String){
                        val group=all.getValue(key).sortedBy{
                            if(q.isNotBlank() && !IrBrands.matches(key,query) && it.name.contains(q,true))0 else 1
                        }
                        fun show(i:Int){
                            val model=group[i]
                            details(lib.profile(model),models=model.name,previous=restore,index=i,count=group.size,move={show(it)})
                        }
                        show(0)
                    }
                    if(selected in all)open(selected) else {
                        val trial=selected=="Redmi" && "Xiaomi" in all
                        val message=if(trial)getString(R.string.redmi_help) else getString(R.string.screen_help)
                        AlertDialog.Builder(this).setTitle(IrBrands.title(selected,zh,traditional))
                            .setMessage(message).setNegativeButton(getString(R.string.cancel),null)
                            .setPositiveButton(getString(R.string.import_ir)){_,_->pick()}.apply{
                                if(trial)setNeutralButton(getString(R.string.try_xiaomi)){_,_->open("Xiaomi")}
                            }.show()
                    }

                }
                // One list entry per three tiles lets the footer span the whole width.
                list.adapter=object:BaseAdapter(){
                    override fun getCount()=tiles.size+textNames.size+(if(footer)1 else 0)
                    override fun getItem(i:Int)=if(i<tiles.size)tiles[i] else textNames.getOrNull(i-tiles.size)
                    override fun getItemId(i:Int)=i.toLong()
                    override fun getViewTypeCount()=4
                    override fun areAllItemsEnabled()=false
                    override fun isEnabled(position:Int)=getItemViewType(position)!=3
                    override fun getItemViewType(i:Int)=when{
                        i<tiles.size && tiles[i].isEmpty()->3
                        i<tiles.size->0
                        i<tiles.size+textNames.size->1
                        else->2
                    }
                    override fun getView(i:Int,reuse:View?,parent:android.view.ViewGroup):View{
                        when(getItemViewType(i)){
                            3->return column().apply{
                                if(i>0){
                                    setPadding(0,px(16),0,0)
                                    addView(View(this@IrActivity).apply{setBackgroundColor(0xff303033.toInt())},MATCH_PARENT,1)
                                }
                                val titleId=if(i==0)R.string.common_brands else R.string.all_brands
                                addView(label(getString(titleId),14f,0xffaeafb5.toInt()).apply{
                                    setPadding(px(4),px(if(i==0)8 else 16),px(4),px(10))
                                    if(android.os.Build.VERSION.SDK_INT>=28)isAccessibilityHeading=true
                                },MATCH_PARENT,WRAP_CONTENT)
                            }
                            2->return button(moreTitle,true){browse(true,returnHere())}
                            1->{
                                val name=textNames[i-tiles.size]
                                val title=IrBrands.title(name,zh,traditional)
                                return (reuse as? TextView ?: label("",16f).apply{
                                    minHeight=px(56);isFocusable=true
                                    background=android.graphics.drawable.RippleDrawable(
                                        android.content.res.ColorStateList.valueOf(0x33ffffff),null,box(Color.WHITE))
                                }).apply{
                                    text=if(title==name)name else "$title    $name"
                                    tooltipText=if(zh && IrBrands.isTransliterated(name))getString(R.string.alias_name, name, title) else null
                                    setOnClickListener{select(name)}
                                }
                            }
                        }
                        val row=reuse as? LinearLayout ?: LinearLayout(this@IrActivity).apply{
                            repeat(3){col->
                                addView(BrandTile().apply{isFocusable=true},
                                    LinearLayout.LayoutParams(0,WRAP_CONTENT,1f).apply{
                                        if(col>0)marginStart=px(10)
                                    })
                            }
                        }
                        row.setPadding(0,0,0,if(tiles.getOrNull(i+1)?.isEmpty()==true)0 else px(12))
                        for(col in 0..2){
                            val tile=row.getChildAt(col) as BrandTile
                            val name=tiles[i].getOrNull(col)
                            tile.visibility=if(name==null)View.INVISIBLE else View.VISIBLE
                            if(name!=null){
                                tile.bind(name,zh,all[name]?.size)
                                tile.setOnClickListener{select(name)}
                            }
                        }
                        return row
                    }
                }
                list.setSelection(0)
            }
            search.addTextChangedListener(object:TextWatcher{
                override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
                override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
                override fun afterTextChanged(s:Editable?)=filter()
            })
            filter()
        }
        browse(withLogo.isEmpty(),::exitBrands)
    }
    private fun details(profile:IrProfile,models:String="",custom:Boolean=false,
                        previous:()->Unit=::home,index:Int=0,count:Int=1,move:(Int)->Unit={}){
        val body=page(getString(R.string.test_title),previous)
        body.add(label(profile.title,18f,accent))
        if(models.contains(" / "))body.add(label(getString(R.string.same_models, models),13f,Color.LTGRAY).apply {
            maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
            setOnClickListener { maxLines=if(maxLines==2)Int.MAX_VALUE else 2 }
        })
        if(count>1){
            body.add(label(getString(R.string.profile_number, index+1, count),14f))
            body.pair(button(getString(R.string.previous_group)){move((index+count-1)%count)},button(getString(R.string.next_group)){move((index+1)%count)})
        }
        body.add(label(if(capable)getString(R.string.test_help) else getString(R.string.no_emitter),14f,Color.LTGRAY))
        fun test(key:IrKey):View{
            val signal=profile.keys[key]
            val enabled=signal!=null && IrDevice.supported(this,signal)
            val hint=if(signal==null)" · "+getString(R.string.missing_code) else if(capable && !enabled)" · "+getString(R.string.unsupported_frequency) else ""
            return button(keyLabel(key)+hint){
                fun send(){IrDevice.send(this,signal!!){if(it)toast(getString(R.string.sent))}}
                if(key==IrKey.POWER)confirm(getString(R.string.power_confirm),::send) else send()
            }.apply {isEnabled=enabled;alpha=if(enabled)1f else .48f}
        }
        body.pair(test(IrKey.DOWN),test(IrKey.UP))
        body.pair(test(IrKey.MUTE),test(IrKey.POWER))
        val name=tv
        val power=CheckBox(this).apply{
            text=getString(R.string.power_tap);setTextColor(Color.WHITE)
            isChecked=name!=null && IrDevice.saved(context,name)==profile && IrDevice.power(context,name)
        }
        if(IrKey.POWER in profile.keys)body.add(power)
        body.add(label(getString(R.string.fallback),14f,Color.LTGRAY))
        body.add(button(if(name==null)getString(R.string.choose_first) else getString(R.string.bind_tv, name),true){
            if(name==null || !TelevisionList(this).saved(name)){toast(getString(R.string.select_paired));home();return@button}
            if(!power.isChecked && profile.keys.keys.all{it==IrKey.POWER}){toast(getString(R.string.power_only));return@button}
            if(capable && profile.keys.any{(k,v)->(k!=IrKey.POWER || power.isChecked) && !IrDevice.supported(this,v)}){
                toast(getString(R.string.bad_frequency));return@button
            }
            if(fromSetup && !profile.hasVolume){toast(getString(R.string.setup_missing));return@button}
            IrDevice.bind(this,name,profile,power.isChecked)
            toast(if(capable)getString(R.string.bound_tv, name) else getString(R.string.saved_no_ir))
            if(fromSetup)finish() else home()
        })
        body.pair(button(getString(R.string.edit_save)){edit(profile)},button(getString(R.string.export_action)){export(profile)})
        if(custom)body.add(button(getString(R.string.delete_preset)){confirm(getString(R.string.delete_confirm)){IrDevice.delete(this,profile);home()}})
    }

    private fun edit(profile:IrProfile?){
        val body=page(if(profile==null)getString(R.string.add_manually) else getString(R.string.edit_remote),::home)
        val title=field(getString(R.string.remote_name)).apply{setText(profile?.title.orEmpty())}
        body.add(title)
        body.add(label(getString(R.string.raw_help),14f,Color.LTGRAY))
        val inputs=IrKey.entries.associateWith{k->
            body.add(label(keyLabel(k)))
            val input=field(getString(R.string.paste_code)).apply{
                isSingleLine=false;maxLines=4
                profile?.keys?.get(k)?.let{setText(it.hz.toString()+":"+it.pulses.joinToString(" "))}
            }
            body.add(input)
            input
        }
        body.add(button(getString(R.string.save_remote),true){
            try{
                val name=title.text.toString().trim()
                require(name.isNotEmpty() && name.length<=180){getString(R.string.name_required)}
                val keys=linkedMapOf<IrKey,IrSignal>()
                inputs.forEach{(k,input)->
                    val raw=input.text.toString().trim()
                    if(raw.isNotEmpty()){
                        val signal=try{require(raw.length<=65536);IrCodec.manual(raw)}catch(_:Exception){
                            throw IllegalArgumentException(keyLabel(k)+" · "+getString(R.string.bad_signal))
                        }
                        val old=profile?.keys?.get(k)
                        keys[k]=if(old!=null && old.copy(alternate=null)==signal)old else signal
                    }
                }
                require(keys.isNotEmpty()){getString(R.string.key_required)}
                require(keys.values.distinct().size==keys.size){getString(R.string.duplicate_keys)}
                val result=IrProfile(name,keys)
                fun save(){IrDevice.save(this,result);details(result,custom=true)}
                if(IrDevice.custom(this).any{it.title==name})confirm(getString(R.string.overwrite),::save)
                else save()
            }catch(e:IllegalArgumentException){toast(e.message?:getString(R.string.invalid_format))}
        })
    }
    private fun pick(){
        val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        runCatching{startActivityForResult(intent,41)}.onFailure{toast(getString(R.string.no_picker))}
    }
    private fun export(profile:IrProfile){
        AlertDialog.Builder(this).setTitle(getString(R.string.export_format)).setItems(arrayOf("Flipper .ir","TapRemote JSON")){_,which->
            exporting=if(which==0)profile.export() else IrDevice.json(profile)
            val filename=profile.title.replace('/','-').take(60)+if(which==0)".ir" else ".json"
            val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(if(which==0)"application/octet-stream" else "application/json")
                .putExtra(Intent.EXTRA_TITLE,filename)
            runCatching{startActivityForResult(intent,42)}.onFailure{toast(getString(R.string.no_picker))}
        }.show()
    }
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        val uri=data?.data ?: return
        if(result!=RESULT_OK || request !in 41..42)return
        if(request==42){
            val content=exporting ?: return
            exporting=null
            io.execute{
                val ok=runCatching{checkNotNull(contentResolver.openOutputStream(uri,"wt")).use{it.write(content.toByteArray())}}.isSuccess
                runOnUiThread{if(!isDestroyed)toast(if(ok)getString(R.string.exported) else getString(R.string.write_failed))}
            }
            return
        }
        io.execute{
            val problems=mutableSetOf<String>()
            val read=runCatching{
                val bytes=ByteArrayOutputStream()
                checkNotNull(contentResolver.openInputStream(uri)).use{stream->
                    val buffer=ByteArray(8192)
                    while(true){
                        val n=stream.read(buffer)
                        if(n<0)break
                        require(bytes.size()+n<=524288)
                        bytes.write(buffer,0,n)
                    }
                }
                val text=bytes.toString("UTF-8").removePrefix("\uFEFF").trim()
                if(text.startsWith("{"))IrDevice.parseJson(text)
                else {
                    val keys=IrCodec.parse(text){problems.add(it)}
                    require(keys.isNotEmpty())
                    val displayName=runCatching{
                        contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
                            if(it.moveToFirst())it.getString(0) else null
                        }
                    }.getOrNull()?.substringBeforeLast('.')?.trim()?.take(100)
                    IrProfile(displayName?.takeIf{it.isNotEmpty()}?:getString(R.string.imported_remote),keys)
                }
            }
            runOnUiThread{
                if(isDestroyed || isFinishing)return@runOnUiThread
                val p=read.getOrNull()
                if(p==null)toast(getString(R.string.read_failed))
                else {
                    edit(p)
                    if(problems.isNotEmpty())toast(getString(R.string.partial_import))
                }
            }
        }
    }
}
