package com.tapremote.android

import android.app.Activity
import android.app.AlertDialog
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

private const val LANGUAGE="uiLanguage"
private val choices=linkedMapOf(
    "zh-Hans" to "简体中文","zh-Hant" to "繁體中文","en" to "English",
    "ja" to "日本語","ko" to "한국어","de" to "Deutsch","fr" to "Français",
    "es" to "Español","it" to "Italiano","pt" to "Português","ru" to "Русский",
    "ar" to "العربية","th" to "ไทย","vi" to "Tiếng Việt","id" to "Bahasa Indonesia"
)

// App language must not determine the storefront or the TV recommendation region.
internal fun systemCountry():String=Resources.getSystem().configuration.locales[0].country

private fun Context.selectedLanguage():String{
    if(Build.VERSION.SDK_INT<33)return options.getString(LANGUAGE,"").orEmpty()
    val list=getSystemService(LocaleManager::class.java).applicationLocales
    if(list.isEmpty)return ""
    val locale=list[0]
    if(locale.language=="zh")return if(locale.script=="Hant" || locale.country in listOf("TW","HK","MO"))"zh-Hant" else "zh-Hans"
    return locale.toLanguageTag().substringBefore('-')
}

internal fun Context.uiContext():Context{
    if(Build.VERSION.SDK_INT>=33)return this
    val tag=selectedLanguage()
    if(tag.isEmpty())return this
    val config=Configuration(resources.configuration)
    config.setLocale(Locale.forLanguageTag(tag))
    return createConfigurationContext(config)
}

abstract class LocalizedActivity:Activity(){
    private var attachedLanguage=""
    override fun attachBaseContext(base:Context){
        if(Build.VERSION.SDK_INT>=33 && base.options.contains(LANGUAGE)){
            val manager=base.getSystemService(LocaleManager::class.java)
            val tag=base.selectedLegacyLanguage()
            if(manager.applicationLocales.isEmpty && tag in choices)
                manager.applicationLocales=LocaleList.forLanguageTags(tag)
            base.options.edit().remove(LANGUAGE).apply()
        }
        attachedLanguage=base.selectedLanguage()
        super.attachBaseContext(base.uiContext())
    }
    private fun Context.selectedLegacyLanguage()=options.getString(LANGUAGE,"").orEmpty()
    override fun onResume(){
        super.onResume()
        if(Build.VERSION.SDK_INT<33 && attachedLanguage!=selectedLanguage())recreate()
    }
}

internal fun Activity.languageLabel()=choices[selectedLanguage()]?:getString(R.string.follow_system)

internal fun Activity.chooseLanguage(beforeChange:()->Unit={}){
    val tags=listOf("")+choices.keys
    val current=selectedLanguage()
    val labels=(listOf(getString(R.string.follow_system))+choices.values).toTypedArray()
    AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
        .setTitle(R.string.language)
        .setSingleChoiceItems(labels,tags.indexOf(current)){dialog,i->
            dialog.dismiss()
            if(tags[i]!=current){
                beforeChange()
                if(Build.VERSION.SDK_INT>=33){
                    getSystemService(LocaleManager::class.java).applicationLocales=LocaleList.forLanguageTags(tags[i])
                }else{
                    options.edit().putString(LANGUAGE,tags[i]).apply()
                    recreate()
                }
                if(!watch)RemoteWidget.refresh(applicationContext)
            }
        }.setNegativeButton(R.string.cancel,null).show()
}
