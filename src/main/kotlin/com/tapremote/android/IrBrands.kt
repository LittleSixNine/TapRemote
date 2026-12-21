package com.tapremote.android

internal object IrBrands {
    // Explicit readings avoid polyphonic names such as 长虹 and 乐视.
    private val names = """
        10moons 天敏 tianmin
        abramtek 艾特铭客 aitemingke
        acer 宏碁 hongqi
        adcom 爱琴 aiqin
        admiral 阿德米拉尔 ademilaer
        advante 海得曼 haideman
        aiwa 爱华 aihua
        akai 赤井 chijing
        akira 阿基拉 ajila
        akura 阿库拉 akula
        alba 阿尔巴 aerba
        albatron 青云 qingyun
        alllike 奥莱克 aolaike
        alpine 阿尔派 aerpai
        alteclansing 奥特蓝星 aotelanxing
        altus 奥特斯 aotesi
        amazon 亚马逊 yamaxun
        amazonbasics 亚马逊倍思 yamaxunbeisi
        amoi 夏新 xiaxin
        amstrad 阿姆斯特拉德 amusitelade
        andersson 安德松 andesong
        android 安卓 anzhuo
        anhua 安华 anhua
        anthem 圣歌 shengge
        anthemav 圣歌 shengge
        aoc 冠捷 guanjie
        aol 美国在线 meiguozaixian
        aolijia 奥利佳 aolijia
        aolingpu 奥林普 aolinpu
        aolinpiya 奥林匹亚 aolinpiya
        aolinpu 奥林普 aolinpu
        apple 苹果 pingguo
        apple4077 苹果 pingguo
        aragon 阿拉贡 alagong
        arcelik 阿奇立克 aqilike
        asano 朝野科技 chaoyekeji
        asus 华硕 huashuo
        atlanta 亚特兰大 yatelanda
        audioengine 声擎 shengqing
        audiolab 傲立 aoli
        audioresearch 美国声研 meiguoshengyan
        audiosonic 奥迪欧索尼克 aodiousuonike
        audiotechnica 铁三角 tiesanjiao
        audiovox 欧迪福斯 oudifusi
        aux 奥克斯 aokesi
        avlight 爱浪 ailang
        baihehua 百合花 baihehua
        baihua 百花 baihua
        baile 白乐 baile
        baileb 百乐 baile
        baird 贝尔德 beide
        baofengtv 暴风电视 baofengdianshi
        baohuashi 宝华视 baohuashi
        baolichuang 宝立创 baolichuang
        baosheng 宝生 baosheng
        bbk 步步高 bubugao
        beijing 北京 beijing
        beko 倍科 beike
        bellhowell 贝尔豪威尔 beierhaoweier
        benq 明基 mingji
        blaupunkt 蓝宝 lanbao
        bluestar 蓝星 lanxing
        boe 京东方 jingdongfang
        boigle 博一格数码 boyigeshuma
        bose 博士 boshi
        boston 波士顿 boshidun
        bostonacoustics 波士顿声学 boshidunshengxue
        bowersandwilkins 宝华韦健 baohuaweijian
        bowerswilkins 宝华韦健 baohuaweijian
        brandt 白朗 bailang
        brionvega 布里昂维加 buliangweijia
        bush 布什 bushen
        cailing 彩凌 cailing
        caishi 彩诗 caishi
        caixun 彩迅 caixun
        calix 可利士 kelishi
        cambridgeaudio 剑桥音响 jianqiaoyinxiang
        camellia 山茶 shancha
        can 看尚 kanshang
        canca 创佳 chuangjia
        canton 金榜 jinbang
        cantv 看尚 kanshang
        carrefour 家乐福 jialefu
        carver 卡弗 kafu
        casio 卡西欧 kaxiou
        changfei 长飞 changfei
        changfeng 长风 changfeng
        changhai 长海 changhai
        changhong 长虹 changhong
        chaohong 朝虹 zhaohong
        chengdu 成都 chengdou
        chigo 志高 zhigao
        chimei 奇美 qimei
        chiq 长虹启客 changhongqike
        chunfeng 春风 chunfeng
        chunghsin 中新科技 zhongxinkeji
        chunlan 春兰 chunlan
        chunsun 春笋 chunsun
        citizen 西铁城 xitiecheng
        coby 高飞 gaofei
        conrowa 高路华 gaoluhua
        continentaledison 大陆爱迪生 daluaidisheng
        coocaa 酷开 kukai
        craig 克雷格 keleige
        crazyboa 电蟒 dianmang
        creative 创新 chuangxin
        crosley 克罗斯利 keluosili
        curtis 柯蒂斯 kedisi
        cybercom 赛博康 saibokang
        cybermaxx 赛博麦克斯 saibomaikesi
        cytron 赛特隆 saitelong
        daewoo 大宇 dayu
        danix 丹尼克斯 dannikesi
        dantax 丹特声 dantesheng
        deawoo 大宇 dayu
        decca 迪卡 dika
        degraaf 德格拉夫 degelafu
        dejiala 德加拉 dejiala
        delilong 得丽珑 delilong
        dell 戴尔 daier
        denon 天龙 tianlong
        denstar 电城 diancheng
        denver 丹佛 danfo
        dicksmith 迪克史密斯 dikeshimisi
        digitec 德基德克 dejideke
        dinaisi 迪耐斯 dinaisi
        dinex 迪耐斯 dinaisi
        dingke 鼎科 dingke
        disney 迪士尼 dishini
        dl 东林 donglin
        dongda 东大 dongda
        donghai 东海 donghai
        donglin 东林 donglin
        dongling 冬凌 dongling
        dq 瀚丽美 hanlimei
        dual 杜尔 duer
        dueros 小度 xiaodu
        durabrand 杜拉布兰德 dulabulande
        dynaudio 丹拿 danna
        dynex 迪耐斯 dinaisi
        dynice 迪耐斯 dinaisi
        dyon 迪昂 diang
        earise 雅兰仕 yalanshi
        eastkit 东杰 dongjie
        edifier 漫步者 manbuzhe
        eiki 爱其 aiqi
        elac 意力 yili
        electrohome 伊莱克特罗霍姆 yilaiketeluohuomu
        elite 精英 jingying
        emerson 艾默生 aimosheng
        emeson 艾默生 aimosheng
        envision 易美逊 yimeixun
        epson 爱普生 aipusheng
        erisson 埃里松 ailisong
        evergreen 松柏 songbai
        excellentlanasi 优拉纳斯 youlanasi
        feige 飞歌 feige
        feilang 飞浪 feilang
        feilu 飞鹿 feilu
        feiyan 飞燕 feiyan
        feiyue 飞跃 feiyue
        ferguson 弗格森 fugesen
        ffalcon 雷鸟 leiniao
        finlux 飞力 feili
        fisher 费舍尔 feisheer
        fortress 丰泽 fengze
        fory 福日 furi
        foxconn 富士康 fushikang
        frestec 新飞 xinfei
        frigidaire 富及第 fujidi
        fujitsu 富士通 fushitong
        funai 福奈 funai
        funtv 风行 fengxing
        furi 福日 furi
        furrion 富瑞昂 furuiang
        galuha 高路华 gaoluhua
        gangtai 港泰 gangtai
        gangtail 港泰 gangtai
        ganxin 赣新 ganxin
        gaomin 高敏氏 gaominshi
        gaominshi 高敏氏 gaominshi
        gateway 捷威 jiewei
        ge 通用电气 tongyongdianqi
        geneva 日内瓦之声 rineiwazhisheng
        gigabyte 技嘉 jijia
        godrej 戈德瑞治 gederuizhi
        goldstar 金星社 jinxingshe
        gome 国美 guomei
        goodmans 好人士 haorenshi
        gorenje 古洛尼 guluoni
        granada 格拉纳达 gelanada
        grandin 格兰丁 gelanding
        greatwall 长城 changcheng
        grundig 根德 gende
        grunding 根德 gende
        gsmr 架势 jiashi
        haier 海尔 haier
        haihong 海虹 haihong
        haile 海乐 haile
        haiyan 海燕 haiyan
        hannsg 瀚视奇 hanshiqi
        hannspree 瀚斯宝丽 hansibaoli
        harmankardon 哈曼卡顿 hamankadun
        heran 禾联 helian
        herosonic 禾聊硕 heliaoshuo
        hiplus 画佳 huajia
        hisense 海信 haixin
        hitachi 日立 rili
        hiteker 海泰克 haitaike
        hivi 惠威 huiwei
        hkc 惠科 huike
        honeywell 霍尼韦尔 huoniweier
        hongmei 红梅 hongmei
        hongmei2040 红梅 hongmei
        hongyan 红岩 hongyan
        honor 荣耀 rongyao
        horion 皓丽 haoli
        hp 惠普 huipu
        hpc 惠浦 huipu
        hpp 锋派 fengpai
        huafa 华发 huafa
        huanghaimei 黄海美 huanghaimei
        huanghe 黄河 huanghe
        huanglong 黄龙 huanglong
        huangshan 黄山 huangshan
        huanyu 环宇 huanyu
        huaqiang 华强 huaqiang
        huari 华日 huari
        huawei 华为 huawei
        huaxia 华夏 huaxia
        huijiaban 汇佳板 huijiaban
        huiju 慧居 huiju
        huipu 惠浦 huipu
        huiwei 惠威 huiwei
        humax 休马克斯 xiumakesi
        huoda 豁达特技 huodateji
        huyu 环宇 huanyu
        hyundai 现代 xiandai
        imation 怡敏信 yiminxin
        imgo 爱芒果 aimangguo
        indesit 意黛喜 yidaixi
        infinity 燕飞利仕 yanfeilishi
        infocus 富可视 fukeshi
        insignia 影雅 yingya
        inspur 浪潮 langchao
        intel 英特尔 yingteer
        intex 英特克斯 yingtekesi
        itt 国际电话电报 guojidianhuadianbao
        jcpenney 彭尼百货 pengnibaihuo
        jean 美齐 meiqi
        jensen 詹森 zhansen
        jiahua 嘉华 jiahua
        jialicai 佳丽彩 jialicai
        jianya 健亚 jianya
        jinfeng 金凤 jinfeng
        jinhai 金海 jinhai
        jinlipu 金利普 jinlipu
        jinpin 金品 jinpin
        jinque 金鹊 jinque
        jinta 金塔 jinta
        jinxinban 金鑫板 jinxinban
        jinxing 金星 jinxing
        juhua 菊花 juhua
        jvc 杰伟世 jieweishi
        kaige 凯歌 kaige
        kaihong 凯红 kaihong
        kanghong 康虹 kanghong
        kangli 康丽 kangli
        kangxia 康下 kangxia
        kangyi 康艺 kangyi
        karcher 凯驰 kaichi
        kawa 嘉华 jiahua
        kbro 凯擘 kaibo
        kendo 肯多 kenduo
        kenwood 建伍 jianwu
        klipsch 杰士 jieshi
        kogan 科根 kegen
        kolin 歌林 gelin
        kongque 孔雀 kongque
        konka 康佳 kangjia
        kontakt 康泰克 kangtaike
        koss 高斯 gaosi
        krell 奇力 qili
        ktc 康冠 kangguan
        kuaile 快乐 kuaile
        kulunqi 库伦旗 kulunqi
        kunlun 昆仑 kunlun
        lanbao 蓝宝 lanbao
        leader 统帅 tongshuai
        lenco 伦科 lunke
        lenovo 联想 lianxiang
        letv 乐视 leshi
        lexicon 莱斯康 laisikang
        lifetec 莱福泰克 laifutaike
        lihua 利华 lihua
        linn 莲 lian
        linsar 林萨 linsa
        liyin 丽音 liyin
        loewe 勒维 leiwei
        logik 洛吉克 luojike
        logitech 罗技 luoji
        longjiang 龙江 longjiang
        luxman 力士 lishi
        luxor 卢克索 lukesuo
        mag 美格 meige
        magnasonic 麦格纳索尼克 maigenasuonike
        magnavox 美格福斯 meigefusi
        magnum 马格兰 magelan
        maidilong 麦迪龙 maidilong
        majestic 马杰斯蒂克 majiesidike
        malata 万利达 wanlida
        manhattan 曼哈顿 manhadun
        manta 曼塔 manta
        mantianxing 满天星 mantianxing
        marantz 马兰士 malanshi
        marklevinson 马克莱文森 makelaiwensen
        marshall 马歇尔 maxieer
        matsui 松井 songjing
        matsushita 松下 songxia
        mcintosh 麦景图 maijingtu
        mclaren 麦拿伦 mainalun
        medion 麦迪龙 maidilong
        melody 美乐 meile
        mengmei 梦寐 mengmei
        meridian 英国之宝 yingguozhibao
        mermaid 梦寐 mengmei
        metz 美兹 meizi
        microlab 麦博 maibo
        micromax 迈克麦克斯 maikemaikesi
        microsoft 微软 weiruan
        microstar 微软之星 weiruanzhixing
        mitsubishi 三菱 sanling
        mitsubushi 三菱 sanling
        mivar 米瓦尔 miwaer
        montgomeryward 蒙哥马利沃德 menggemaliwode
        motorola 摩托罗拉 motuoluola
        mudan 牡丹 mudan
        naim 茗 ming
        nakamichi 中道 zhongdao
        nanbao 南宝 nanbao
        nansheng 南声 nansheng
        nec 日电 ridian
        neckermann 内克曼 neikeman
        netgear 网件 wangjian
        nevir 内维尔 neiweier
        newstar 新思达 xinsida
        nikko 日高 rigao
        nikon 尼康 nikang
        nintaus 金正 jinzheng
        noblex 诺布莱克斯 nuobulaikesi
        nokia 诺基亚 nuojiya
        nonwood 非木 feimu
        nordmende 诺德曼 nuodeman
        npc 鲜柚 xianyou
        nsignia 影雅 yingya
        oboni 欧宝丽 oubaoli
        okeywell 卡维 kawei
        oki 冲电气 chongdianqi
        olevia 奥丽维亚 aoliweiya
        oneida 奥奈达 aonaida
        oneplus 一加 yijia
        onida 奥尼达 aonida
        onkyo 安桥 anqiao
        optoma 奥图码 aotuma
        optpma 奥图码 aotuma
        orion 欧丽安 oulian
        osaoki 大崎 daqi
        ottoversand 奥托 aotuo
        oulin 欧琳 oulin
        ouling 欧凌 ouling
        packardbell 帕卡德贝尔 pakadebeier
        palsonic 帕尔索尼克 paersuonike
        panasonic 松下 songxia
        panavox 帕纳沃克斯 panawokesi
        panda 熊猫 xiongmao
        pangoo 盘古 pangu
        parasound 宝丽音 baoliyin
        pascmio 松电 songdian
        pengcheng 鹏程 pengcheng
        philco 飞歌 feige
        philips 飞利浦 feilipu
        pioneer 先锋 xianfeng
        planar 平达 pingda
        playmates 彩星 caixing
        polaroid 宝丽来 baolilai
        polk 普乐之声 pulezhisheng
        polkaudio 普乐之声 pulezhisheng
        polycom 宝利通 baolitong
        prima 厦华 xiahua
        primare 翩美 pianmei
        proscan 普罗斯坎 puluosikan
        prosonic 普罗索尼克 puluosuonike
        protech 保迪 baodi
        proton 普腾 puteng
        proview 唯冠 weiguan
        pyle 派尔 paier
        qisheng 奇声 qisheng
        radioshack 睿侠 ruixia
        rca 美国无线电 meiguowuxiandian
        realme 真我 zhenwo
        redmi 红米 hongmi
        rega 君子 junzi
        revox 瑞华士 ruihuashi
        rihong 日红 rihong
        ripai 日派 ripai
        risheng 日声 risheng
        risun 理想 lixiang
        rizhi 日芝 rizhi
        rockfordfosgate 来福 laifu
        roland 罗兰 luolan
        rolsen 罗尔森 luoersen
        roof 卢孚 lufu
        rotel 路遥 luyao
        rowa 乐华 yuehua
        royalstar 荣事达 rongshida
        runco 润科 runke
        ruyi 如意 ruyi
        saba 萨巴 saba
        sagem 萨基姆 sajimu
        saige 塞格 saige
        salora 萨洛拉 saluola
        samos 东门子 dongmenzi
        sampo 声宝 shengbao
        samsung 三星 sanxing
        sangean 山进 shanjin
        sanjian 三键 sanjian
        sanjian2 三键 sanjian
        sanken 三垦 sanken
        sanling 三灵 sanling
        sansui 山水 shanshui
        sanyo 三洋 sanyang
        sanyuan 三源 sanyuan
        sast 先科 xianke
        sceptre 赛普特 saipute
        schaublorenz 绍布洛伦兹 shaobuluolunzi
        schneider 施耐德 shinaide
        sears 西尔斯 xiersi
        seleco 视丽 shili
        sencor 森科 senke
        sennheiser 森海塞尔 senhaisaier
        shanghai 上海 shanghai
        shaofeng 韶峰 shaofeng
        sharp 夏普 xiapu
        shencai 神彩 shencai
        shengli 胜利 shengli
        shengya 声雅 shengya
        shenyang 沈阳 shenyang
        sherwood 狮龙 shilong
        shinco 新科 xinke
        shivaki 希瓦基 xiwaji
        siemens 西门子 ximenzi
        sirius 天狼星 tianlangxing
        siriusxm 天狼星 tianlangxing
        siskin 金雀 jinque
        skyworth 创维 chuangwei
        smsl 双木三林 shuangmusanlin
        soaiy 索爱 suoai
        soniq 声光 shengguang
        sony 索尼 suoni
        southpo 南宝 nanbao
        soyea 数源 shuyuan
        soyea491 数源 shuyuan
        soyo 梅捷 meijie
        sungpo 声宝 shengbao
        sunstech 桑斯泰克 sangsitaike
        suoying 索映 suoying
        sva 上广电 shangguangdian
        swan 天鹅 tiane
        sylvania 西凡尼亚 xifanniya
        symphonic 辛弗尼克 xinfunike
        synco 新格 xinge
        tailin 台林 tailin
        taishan 泰山 taishan
        taiyin 太尹 taiyin
        tandberg 腾博 tengbo
        tandy 坦迪 tandi
        tatung 大同 datong
        teac 蒂雅克 diyake
        technics 松下音响 songxiayinxiang
        technika 泰克尼卡 taikenika
        teco 东元 dongyuan
        teknika 特克尼卡 tekenika
        telefunken 德律风根 delvfenggen
        terratec 德国坦克 deguotanke
        teufel 德斐尔 defeier
        tevion 特维昂 teweiang
        thakral 德加拉 dejiala
        thetadspro 大鹰 daying
        thomson 汤姆逊 tangmuxun
        thorn 索恩 suoen
        thtf 清华同方 qinghuatongfang
        tiangengban 天庚板 tiangengban
        tiankeban 天科板 tiankeban
        tobo 东宝 dongbao
        tomico 东凌 dongling
        tongguang 通广 tongguang
        topcon 拓普康 tapukang
        toshiba 东芝 dongzhi
        trevi 特雷维 teleiwei
        tsingtao 青岛 qingdao
        tuntex 东帝士 dongdishi
        tyd 东洋 dongyang
        universum 乌尼韦尔苏姆 wuniweiersumu
        ushida 优视达 youshida
        velodyne 威力登 weilideng
        venturer 文图拉 wentula
        vestel 维斯特 weisite
        victor 胜利 shengli
        videocon 维迪康 weidikang
        viewsonic 优派 youpai
        vityaz 维佳兹 weijiazi
        vivax 维瓦克斯 weiwakesi
        vivitek 丽讯 lixun
        vizio 维济奥 weijiao
        walton 华顿 huadun
        watson 沃特森 wotesen
        weige 威格 weige
        weipai 威派 weipai
        westinghouse 西屋 xiwu
        westpoint 西点 xidian
        whaley 微鲸 weijing
        wharfedale 乐富豪 lefuhao
        winner 天逸 tianyi
        xgimi 极米 jimi
        xiangyang 襄阳 xiangyang
        xiangyu 翔宇 xiangyu
        xiaomi 小米 xiaomi
        xiaomifeng 小蜜蜂 xiaomifeng
        xihu 西湖 xihu
        xinfu 新抚 xinfu
        xingfu 幸福 xingfu
        xinghai 星海 xinghai
        xinmeng 鑫萌 xinmeng
        xinmengban 鑫萌板 xinmengban
        xinrisong 新日松 xinrisong
        xinshidai 新视代 xinshidai
        xuelian 雪莲 xuelian
        yamaha 雅马哈 yamaha
        yingge 莺歌 yingge
        yofc 长飞 changfei
        yongbao 永宝 yongbao
        yonggu 永固 yonggu
        yuhang 余杭 yuhang
        zanussi 扎努西 zhanuxi
        zinwell 兆赫 zhaohe
    """.trimIndent().lines().associate {
        val (id,zh,pinyin)=it.split(" ")
        id to (zh to pinyin)
    }
    fun id(name:String)=name.lowercase().filter{it.isLetterOrDigit()}
    private val traditionalNames by lazy {
        """
        abramtek 艾特銘客
        adcom 愛琴
        admiral 阿德米拉爾
        aiwa 愛華
        akura 阿庫拉
        alba 阿爾巴
        albatron 青雲
        alllike 奧萊克
        alpine 阿爾派
        alteclansing 奧特藍星
        altus 奧特斯
        amazon 亞馬遜
        amazonbasics 亞馬遜倍思
        anhua 安華
        anthem 聖歌
        anthemav 聖歌
        aol 美國在線
        aolijia 奧利佳
        aolingpu 奧林普
        aolinpiya 奧林匹亞
        aolinpu 奧林普
        apple 蘋果
        apple4077 蘋果
        aragon 阿拉貢
        asus 華碩
        atlanta 亞特蘭大
        audioengine 聲擎
        audioresearch 美國聲研
        audiosonic 奧迪歐索尼克
        audiotechnica 鐵三角
        audiovox 歐迪福斯
        aux 奧克斯
        avlight 愛浪
        baile 白樂
        baileb 百樂
        baird 貝爾德
        baofengtv 暴風電視
        baohuashi 寶華視
        baolichuang 寶立創
        baosheng 寶生
        bellhowell 貝爾豪威爾
        blaupunkt 藍寶
        bluestar 藍星
        boe 京東方
        boigle 博一格數碼
        boston 波士頓
        bostonacoustics 波士頓聲學
        bowersandwilkins 寶華韋健
        bowerswilkins 寶華韋健
        brionvega 布里昂維加
        caishi 彩詩
        cambridgeaudio 劍橋音響
        canca 創佳
        carrefour 家樂福
        casio 卡西歐
        changfei 長飛
        changfeng 長風
        changhai 長海
        changhong 長虹
        chiq 長虹啓客
        chunfeng 春風
        chunlan 春蘭
        chunsun 春筍
        citizen 西鐵城
        coby 高飛
        conrowa 高路華
        continentaledison 大陸愛迪生
        coocaa 酷開
        crazyboa 電蟒
        creative 創新
        crosley 克羅斯利
        cybercom 賽博康
        cybermaxx 賽博麥克斯
        cytron 賽特隆
        dantax 丹特聲
        delilong 得麗瓏
        dell 戴爾
        denon 天龍
        denstar 電城
        dl 東林
        dongda 東大
        donghai 東海
        donglin 東林
        dq 瀚麗美
        dual 杜爾
        durabrand 杜拉布蘭德
        earise 雅蘭仕
        eastkit 東傑
        eiki 愛其
        electrohome 伊萊克特羅霍姆
        envision 易美遜
        epson 愛普生
        excellentlanasi 優拉納斯
        feige 飛歌
        feilang 飛浪
        feilu 飛鹿
        feiyan 飛燕
        feiyue 飛躍
        ffalcon 雷鳥
        finlux 飛力
        fisher 費捨爾
        fortress 豐澤
        frestec 新飛
        funtv 風行
        galuha 高路華
        ganxin 贛新
        ge 通用電氣
        geneva 日內瓦之聲
        gome 國美
        granada 格拉納達
        grandin 格蘭丁
        greatwall 長城
        gsmr 架勢
        haier 海爾
        haile 海樂
        hannsg 瀚視奇
        hannspree 瀚斯寶麗
        harmankardon 哈曼卡頓
        heran 禾聯
        herosonic 禾聊碩
        hiplus 畫佳
        honeywell 霍尼韋爾
        hongmei 紅梅
        hongmei2040 紅梅
        hongyan 紅岩
        honor 榮耀
        horion 皓麗
        hpp 鋒派
        huafa 華發
        huanghaimei 黃海美
        huanghe 黃河
        huanglong 黃龍
        huangshan 黃山
        huanyu 環宇
        huaqiang 華強
        huari 華日
        huawei 華為
        huaxia 華夏
        huijiaban 匯佳板
        humax 休馬克斯
        huoda 豁達特技
        huyu 環宇
        hyundai 現代
        imgo 愛芒果
        infinity 燕飛利仕
        infocus 富可視
        intel 英特爾
        itt 國際電話電報
        jcpenney 彭尼百貨
        jean 美齊
        jiahua 嘉華
        jialicai 佳麗彩
        jianya 健亞
        jinfeng 金鳳
        jinque 金鵲
        jvc 傑偉世
        kaige 凱歌
        kaihong 凱紅
        kangli 康麗
        kangyi 康藝
        karcher 凱馳
        kawa 嘉華
        kbro 凱擘
        klipsch 傑士
        kuaile 快樂
        kulunqi 庫倫旗
        kunlun 崑崙
        lanbao 藍寶
        leader 統帥
        lenco 倫科
        lenovo 聯想
        letv 樂視
        lexicon 萊斯康
        lifetec 萊福泰克
        lihua 利華
        linn 蓮
        linsar 林薩
        liyin 麗音
        loewe 勒維
        logitech 羅技
        longjiang 龍江
        luxor 盧克索
        magnasonic 麥格納索尼克
        magnum 馬格蘭
        maidilong 麥迪龍
        majestic 馬傑斯蒂克
        malata 萬利達
        manhattan 曼哈頓
        mantianxing 滿天星
        marantz 馬蘭士
        marklevinson 馬克萊文森
        marshall 馬歇爾
        mcintosh 麥景圖
        mclaren 麥拿倫
        medion 麥迪龍
        melody 美樂
        mengmei 夢寐
        meridian 英國之寶
        mermaid 夢寐
        metz 美茲
        microlab 麥博
        micromax 邁克麥克斯
        microsoft 微軟
        microstar 微軟之星
        mivar 米瓦爾
        montgomeryward 蒙哥馬利沃德
        motorola 摩托羅拉
        nanbao 南寶
        nansheng 南聲
        nec 日電
        neckermann 內克曼
        netgear 網件
        nevir 內維爾
        newstar 新思達
        noblex 諾布萊克斯
        nokia 諾基亞
        nordmende 諾德曼
        npc 鮮柚
        oboni 歐寶麗
        okeywell 卡維
        oki 衝電氣
        olevia 奧麗維亞
        oneida 奧奈達
        onida 奧尼達
        onkyo 安橋
        optoma 奧圖碼
        optpma 奧圖碼
        orion 歐麗安
        ottoversand 奧托
        oulin 歐琳
        ouling 歐凌
        packardbell 帕卡德貝爾
        palsonic 帕爾索尼克
        panavox 帕納沃克斯
        panda 熊貓
        pangoo 盤古
        parasound 寶麗音
        pascmio 松電
        pengcheng 鵬程
        philco 飛歌
        philips 飛利浦
        pioneer 先鋒
        planar 平達
        polaroid 寶麗來
        polk 普樂之聲
        polkaudio 普樂之聲
        polycom 寶利通
        prima 廈華
        proscan 普羅斯坎
        prosonic 普羅索尼克
        proton 普騰
        pyle 派爾
        qisheng 奇聲
        radioshack 睿俠
        rca 美國無線電
        redmi 紅米
        revox 瑞華士
        rihong 日紅
        risheng 日聲
        rockfordfosgate 來福
        roland 羅蘭
        rolsen 羅爾森
        roof 盧孚
        rotel 路遙
        rowa 樂華
        royalstar 榮事達
        runco 潤科
        saba 薩巴
        sagem 薩基姆
        salora 薩洛拉
        samos 東門子
        sampo 聲寶
        sangean 山進
        sanjian 三鍵
        sanjian2 三鍵
        sanken 三墾
        sanling 三靈
        sceptre 賽普特
        schaublorenz 紹布洛倫茲
        sears 西爾斯
        seleco 視麗
        sennheiser 森海塞爾
        shengli 勝利
        shengya 聲雅
        shenyang 瀋陽
        sherwood 獅龍
        siemens 西門子
        skyworth 創維
        smsl 雙木三林
        soaiy 索愛
        soniq 聲光
        southpo 南寶
        soyea 數源
        soyea491 數源
        sungpo 聲寶
        sva 上廣電
        swan 天鵝
        sylvania 西凡尼亞
        tandberg 騰博
        technics 松下音響
        teco 東元
        telefunken 德律風根
        terratec 德國坦克
        teufel 德斐爾
        tevion 特維昂
        thetadspro 大鷹
        thomson 湯姆遜
        thtf 清華同方
        tobo 東寶
        tomico 東凌
        tongguang 通廣
        toshiba 東芝
        trevi 特雷維
        tsingtao 青島
        tuntex 東帝士
        tyd 東洋
        universum 烏尼韋爾蘇姆
        ushida 優視達
        venturer 文圖拉
        vestel 維斯特
        victor 勝利
        videocon 維迪康
        viewsonic 優派
        vityaz 維佳茲
        vivax 維瓦克斯
        vivitek 麗訊
        vizio 維濟奧
        walton 華頓
        westpoint 西點
        whaley 微鯨
        wharfedale 樂富豪
        xgimi 極米
        xiangyang 襄陽
        xinfu 新撫
        xinshidai 新視代
        xuelian 雪蓮
        yamaha 雅馬哈
        yingge 鶯歌
        yofc 長飛
        yongbao 永寶
        yuhang 餘杭
        """.trimIndent().lines().associate { it.substringBefore(' ') to it.substringAfter(' ') }
    }
    fun title(name:String,zh:Boolean,traditional:Boolean=false):String {
        if(!zh)return name
        val key=id(name)
        if(traditional)traditionalNames[key]?.let{return it}
        return names[key]?.first ?: name
    }
    fun order(name:String,zh:Boolean)=if(zh) names[id(name)]?.second ?: id(name) else id(name)
    fun split(sorted:List<String>,logos:Set<String>)=sorted.partition{id(it) in logos}
    private val popular=listOf("samsung","hisense","tcl","lg","xiaomi","sony",
        "skyworth","philips","panasonic","sharp","toshiba","vizio")

    // Empty rows are section titles. Letter jumps always target the complete grid.
    fun grid(sorted:List<String>,zh:Boolean):Pair<List<List<String>>,Map<Char,Int>>{
        val byId=sorted.associateBy(::id)
        val shortcuts=popular.mapNotNull(byId::get).chunked(3)
        val rows=mutableListOf<List<String>>()
        val jumps=linkedMapOf<Char,Int>()
        if(shortcuts.isNotEmpty()){
            jumps['★']=0
            rows.add(emptyList())
            rows.addAll(shortcuts)
            rows.add(emptyList())
        }
        sections(sorted,zh).forEach{(letter,index)->jumps[letter]=rows.size+index/3}
        rows.addAll(sorted.chunked(3))
        return rows to jumps
    }

    fun initial(name:String,zh:Boolean)=order(name,zh).firstOrNull()
        ?.takeIf{it in 'a'..'z'}?.uppercaseChar() ?: '#'
    fun sections(sorted:List<String>,zh:Boolean):Map<Char,Int> = buildMap {
        sorted.forEachIndexed{i,name->putIfAbsent(initial(name,zh),i)}
    }
    // Additional search spellings only. These do not combine remote profiles.
    private val aliases=mapOf(
        "lg" to "乐金 lejin", "goldstar" to "高士达 gaoshida 金星",
        "heran" to "禾联硕 禾聯 禾聯碩 helianshuo", "jean" to "美齊",
        "synco" to "新格牌", "proton" to "普騰", "kolin" to "歌林电视",
        "panasonic" to "乐声 lesheng National", "akai" to "雅佳 yajia",
        "olevia" to "奥利维亚 aoliweiya", "acer" to "宏基",
        "baile" to "百乐", "shencai" to "神采", "yuhang" to "宇航",
        "sanjian" to "三键", "sanjian2" to "三键二", "soyea491" to "数源科技",
        "gorenje" to "戈兰尼 gelanni",
        "amoi" to "厦新", "letv" to "乐视电视 LeEco", "baofengtv" to "暴风TV BFTV",
        "prima" to "厦华电子 XOCECO", "ffalcon" to "雷鸟电视", "funtv" to "风行电视",
        "kangli" to "康力 康立", "sanyuan" to "三元", "baosheng" to "宝声",
        "hongmei" to "虹美", "jinque" to "金雀", "weipai" to "威牌",
        "delilong" to "德丽珑", "huoda" to "豁达", "soyea" to "数源科技",
        "thtf" to "同方", "leader" to "统帅电器"
    )
    // Transliterations assist lookup and do not imply an official Chinese trade name.
    private val transliterated=setOf(
        "admiral","akira","akura","alba","andersson","audiosonic","baird","brionvega",
        "carver","craig","crosley","cybercom","cybermaxx","cytron","degraaf","denver",
        "durabrand","dyon","electrohome","erisson","ferguson","furrion","grandin","hiteker",
        "humax","intex","kendo","kogan","lenco","lifetec","linsar","logik",
        "magnasonic","majestic","manta","micromax","mivar","neckermann","nevir","noblex",
        "onida","palsonic","panavox","proscan","prosonic","pyle","rolsen","runco",
        "salora","schaublorenz","sencor","shivaki","sunstech","symphonic","technika","teknika",
        "tevion","thorn","trevi","universum","venturer","vestel","videocon","vityaz",
        "vivax"
    )
    fun isTransliterated(name:String)=id(name) in transliterated
    fun matches(name:String,q:String):Boolean {
        val key=id(name)
        return name.contains(q,true) || traditionalNames[key]?.contains(q)==true || aliases[key]?.contains(q,true)==true ||
            names[key]?.let{it.first.contains(q) || it.second.contains(q,true)}==true
    }
}
