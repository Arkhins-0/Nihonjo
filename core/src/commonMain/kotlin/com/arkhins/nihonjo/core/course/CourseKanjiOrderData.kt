package com.arkhins.nihonjo.core.course

// Made by dictionary/kanji_order.py: change the script and run it again rather than editing this.

/** Each level's kanji in teaching order, theme by theme, look-alikes apart (see [CourseKanjiOrder]). */
internal object CourseKanjiOrderData {

    val N5: List<KanjiTheme> = listOf(
        KanjiTheme("Numbers and money", "数とお金",
            "一二三四五六七八九十百千万円"),
        KanjiTheme("Time", "時間",
            "日月年時間分半今午前後毎"),
        KanjiTheme("People and school", "人と学校",
            "人男女子父母友名先生学校誰"),
        KanjiTheme("Places and directions", "場所と方角",
            "上下中外東西南北右国"),
        KanjiTheme("Nature and the days of the week", "自然と曜日",
            "山川天気雨水火木金土"),
        KanjiTheme("Size and description", "大きさと様子",
            "大小高長白"),
        KanjiTheme("Verbs", "動き",
            "行来見聞食読書話休入出貼"),
        KanjiTheme("The rest", "その他",
            "何語本電車左丈無")
    )

    val N4: List<KanjiTheme> = listOf(
        KanjiTheme("Numbers and amounts", "数と量",
            "度多少"),
        KanjiTheme("Time and the calendar", "時間と暦",
            "元朝早去夜週春秋夏夕曜冬昼"),
        KanjiTheme("People and family", "人と家族",
            "者主族私自親弟兄姉坊員妹"),
        KanjiTheme("Body and health", "体と健康",
            "手死足病口医目体"),
        KanjiTheme("Food and drink", "食べ物と飲み物",
            "飲肉茶魚味飯"),
        KanjiTheme("Home and daily life", "家と暮らし",
            "家室紙服屋"),
        KanjiTheme("School, study and language", "学校と言葉",
            "問言題教文画知研究楽試験英写字答音歌習勉漢"),
        KanjiTheme("Work, business and money", "仕事とお金",
            "社業売品料工店仕買"),
        KanjiTheme("Society, government and law", "社会と法律",
            "公世院界堂"),
        KanjiTheme("Places, travel and directions", "場所と移動",
            "発方場京通近道町着帰図館駅旅"),
        KanjiTheme("Nature, weather and animals", "自然と天気と動物",
            "地野田海空銀風花洋鳥牛犬"),
        KanjiTheme("Feelings and the mind", "気持ちと心",
            "意思心考"),
        KanjiTheme("Actions and movement", "動作",
            "会立開代動作用持集別使始運終台住有建急止送切転起待注借貸歩走"),
        KanjiTheme("Qualities, colours and shapes", "様子と色と形",
            "同新力明強安重正特広真古悪赤青黒色痩"),
        KanjiTheme("Ideas and other words", "その他の言葉",
            "事不以物計質理映凄")
    )

    val N3: List<KanjiTheme> = listOf(
        KanjiTheme("Numbers and amounts", "数と量",
            "全数共両規程号余努皆偶幾"),
        KanjiTheme("Time and the calendar", "時間と暦",
            "期初次昨歳落候降亡倒更暮晩頃昔"),
        KanjiTheme("People and family", "人と家族",
            "民係身夫若客師彼婦王妻婚老君娘祖才粧籠"),
        KanjiTheme("Body and health", "体と健康",
            "首指面害声頭背薬徒息痛寝吸歯顔吹疲腹眠耳髪尻膝頂"),
        KanjiTheme("Food and drink", "食べ物と飲み物",
            "米果酒鍋餌杯"),
        KanjiTheme("Home and daily life", "家と暮らし",
            "表解局職宅席段座園具庭洗窓箱靴袖"),
        KanjiTheme("School, study and language", "学校と言葉",
            "部受報告論談説術識科辞覚等絵謎"),
        KanjiTheme("Work, business and money", "仕事とお金",
            "市記済利確費収労働福値積処給払畑財富"),
        KanjiTheme("Society, government and law", "社会と法律",
            "政戦法制治和権交組任官式役神警例殺罪犯盗礼"),
        KanjiTheme("Places, travel and directions", "場所と移動",
            "内経都点資際所過乗伝渡横様側港達路飛寄返宿険船途遠戻越到脇挨拶"),
        KanjiTheme("Nature, weather and animals", "自然と天気と動物",
            "実支産放石葉景望光馬冷熱草陽雪煙寒猫溺"),
        KanjiTheme("Feelings and the mind", "気持ちと心",
            "信感情疑想念好種申苦愛類喜幸恐欲笑迷夢悲頼忘慣怒鳴怖忙恥偉戚"),
        KanjiTheme("Actions and movement", "動作",
            "連合選決化当成取続進加得勝引求増投示変打演争置流与供割付消番備配育訪追商退負失末" +
            "守助観呼突登敗除完捕迎舞許抜留散浮絶押曲招刻賛抱願探逃遊閉折掛暗泳"),
        KanjiTheme("Qualities, colours and shapes", "様子と色と形",
            "相回最平容常難形美直深良満太易速単危適精遅雑互貧静"),
        KanjiTheme("Ideas and other words", "その他の言葉",
            "議対定関現調約性的要務機活予向反判原認参在件必能位格状球可構由優断違残然限差命非" +
            "察他否存破責因未込便勤居欠束似列緒晴御誤諦僅困")
    )

    val N2: List<KanjiTheme> = listOf(
        KanjiTheme("Numbers and amounts", "数と量",
            "総各算量諸倍億複双零"),
        KanjiTheme("Time and the calendar", "時間と暦",
            "再歴換久齢季翌泉秒"),
        KanjiTheme("People and family", "人と家族",
            "旧将仲孝童幼臣孫姓児"),
        KanjiTheme("Body and health", "体と健康",
            "革額脳含療患裏血香骨臓皮胸腕毛肩寿乳腰涙匹毒汗鼻肌胃膚枯麓嗅肘"),
        KanjiTheme("Food and drink", "食べ物と飲み物",
            "油焼塩甘菜卵喫粉隻辛麦沸菓釜皿丼餅煎"),
        KanjiTheme("Home and daily life", "家と暮らし",
            "門管戸装針帯布宇札柱筆掃袋棒糸綿瓶板缶灯筒衣濯帽拭巾床箋机枕"),
        KanjiTheme("School, study and language", "学校と言葉",
            "技課史録券編印芸層版著誌刊像巻跡章封刷訓詞"),
        KanjiTheme("Work, business and money", "仕事とお金",
            "税農賞蔵販署囲庁庫雇漁宝鉱貿耕畜伺損貨預貯"),
        KanjiTheme("Society, government and law", "社会と法律",
            "党区県府委軍団勢領境州武域村兵省講禁乱卒城令述仏則寺籍律祭祝拝"),
        KanjiTheme("Places, travel and directions", "場所と移動",
            "輸欧辺復階湾橋央航陸練角底届詰殿郊隅塔舟塞遡"),
        KanjiTheme("Nature, weather and animals", "自然と天気と動物",
            "島象谷岸竹森介根林河鉄植玉波狙岩池温星坂震照群片砂液荷凍炭雲湖虫湯溶枝氷銅咲蒸泥" +
            "灰涼貝曇"),
        KanjiTheme("Feelings and the mind", "気持ちと心",
            "希触栄奥快敬悩恋勇祈憎稽宛"),
        KanjiTheme("Actions and movement", "動作",
            "改営防補担造低移捜採競般劇圧停爆延伸承順了募築混郵燃昇紹贈刺掘捨沈踊塗泊叫拾磨粒" +
            "挟滴斬捻潰召"),
        KanjiTheme("Qualities, colours and shapes", "様子と色と形",
            "細丸短輪清普厚永巨汚枚豊弱薄純荒硬緑柔濃黄浅軟紅珍干鋭乾湿脂燥鈍"),
        KanjiTheme("Ideas and other words", "その他の言葉",
            "協設査減比導副線準被個極型況専接効周材超並幅逆暴占均羽固測略軽績依包駐替簡傾絡埋" +
            "浴賢兆尊冊械軒畳符肯瓦爪芯匂蹴蓋桁羨遜隙")
    )

    val N1: List<KanjiTheme> = listOf(
        KanjiTheme("Numbers and amounts", "数と量",
            "独須庶弥伯寡朕"),
        KanjiTheme("Time and the calendar", "時間と暦",
            "抑節既暫陥恒旬暇墜亜鎮即跳暦宵旦弐"),
        KanjiTheme("People and family", "人と家族",
            "氏士修郎雄皇己僕帝倫輩添紋稚嫁謙后娠賓昆媛妃盲媒叔雌姻帥嬢翁瞳嫡侯婆謁侶璽"),
        KanjiTheme("Body and health", "体と健康",
            "訴健創筋崩傷項還露携誕顧甲症肝剤脚冒酔穂癒睡飽慌舌又尺痕逝襟裾喉咽骸"),
        KanjiTheme("Food and drink", "食べ物と飲み物",
            "盤稲斎旨酸腐潮糧豆糖釣煮飢炊汁酢湧麺瘍鉢餓汎酌酎"),
        KanjiTheme("Home and daily life", "家と暮らし",
            "邦壁郷賄卓浄錦搭俵鏡垣墨傘紳枢衡扉笛塀幽鍵升膳椅"),
        KanjiTheme("School, study and language", "学校と言葉",
            "応検票模標宣紀刑描訳綱奏句塾拍級稿帳詩謡款譜唄謄丙楷詠"),
        KanjiTheme("Work, business and money", "仕事とお金",
            "価製益恵債購銭倉稼秩舗酬堤貢俸曹倹綻租賃貴"),
        KanjiTheme("Society, government and law", "社会と法律",
            "派裁井宮監審義憲隊僚儀闘司康陣懸属郡奪宗是典妥誠旗泰慶陳簿緯里廷諭矛宰盆宴僧唐掌" +
            "窃屯尉劾婿囚吏爵刹詣"),
        KanjiTheme("Places, travel and directions", "場所と移動",
            "閣渉遺江削載街邸浦紛至津翼巡丁偏往艇径拓廊碁亭傍畿舶鍛旋坪胴悠帆斑楼剝"),
        KanjiTheme("Nature, weather and animals", "自然と天気と動物",
            "幹岡影松融振浜沖射揮鹿樹華熊竜礎炎牲輝梨岳没壌栃岐暑駒沼雷丘漂浪涯阜虎駄忍珠凝獣" +
            "猿紺羊豚恨殻沙嵐峠闇礁侮汽渓霜冥昧曖"),
        KanjiTheme("Feelings and the mind", "気持ちと心",
            "志慮賀祉誉歓喚懇驚嫌祥憶泣誇恩胆霊脈懐魔幻憂惜悼如哀恭魂悦辱娯敢慨享篤崇愉煩惧慕" +
            "愁衷畏虞傲彙慄羞臆"),
        KanjiTheme("Actions and movement", "動作",
            "保結提挙援施護展視張撃佐請討攻催摘批従拡就遣臨踏維壊継逮聴脱締救執撤措為幕択償拠" +
            "致尾掲躍棄需端獲併徹析挑控握撮括駆看隠沿唱襲柄貫敷騒尽彩摩蓄阻撲漏揚潜黙遇鑑飼随" +
            "尋啓屈抽披翻覧顕遭呈仰征砕伏殴奉赴搬循垂眺呉憩刈錯狩伐薫挫扶戯奔嘱挿陪遷侍逓捉抹" +
            "匿殉罷剖怨玩逐斥頒戴附乞遵墾勃塡弄捗毀錮"),
        KanjiTheme("Qualities, colours and shapes", "様子と色と形",
            "環姿衆異緊昭吉善染鈴裕堅豪隆詳茂繁圏膨狭朗丹玄淡繊肥紫穏疎潔朴佳潤寸凶虜粗訂蛇凡" +
            "弊窮麗宜羅粋斗迅淑幣渇甚肪禍庸醜矯厄堆褐憧旺采梗氾貌"),
        KanjiTheme("Ideas and other words", "その他の言葉",
            "統第案基企藤沢証態鮮策条率衛株核評整響阪推器韓崎督授及離激系盟織故弁献厳塁抗素廃" +
            "盛興源障葬避迫惑博房密我奈秀徴弾功拒塚繰喪伴秘養契縮枠緩充却埼衝焦災譲称納誘促慎" +
            "宙俊渋銃操侵診謝透仮裂敏排芝扱託戒勧閥縄揺免薦隣訟範徳哲杉釈威滞微忠妙索俳麻瀬趣" +
            "仙慰序兼聖柳舎偽較覇抵脅犠距雅飾網茨潟敵魅斉罰擁滅梅桜滑孤賠鋼頑鎖励縦軸瞬砲噴唆" +
            "堀菊絞縁唯矢耐猛芳懲剣彰棋曽仁克概拘墓雰諮亀炉牧殊殖艦穴奇慢鶴謀暖寛覆胞隔肺貞陰" +
            "銘烈棟漫粘悟妊熟騰遂狂陛培衰准奨浸剰虚悔惨据徐盾滝軌妨虐擦鯨荘諾勘栽拐冠斜詐壇勲" +
            "卸奮欄逸眼尚獄彫巧欺葛粛愚架鬼滋姫誓把践剛疾嘆菌鎌巣頻琴班棚酷寂俗漠邪晶洞履劣那" +
            "怪穫乏該桑髄壮疫累痴郭尿吐陶鐘憾磁芽騎寧怠寮鉛苗匠澄縫溝穀柿陵霧腎臭刃縛轄弦窒洪" +
            "摂冗桃朱渦碑刀鼓裸猶塊弓膜扇腸槽慈漬糾墳峡厘峰醸弔乙尼遍猟閲偵喝胎酵憤遮硫赦泡紡" +
            "忌濁肖朽藩鶏禅迭椎絹暁傑奴錠拳拙俺堪叙吟妖漆岬癖賭擬唇睦閑卑鋳隷酪茎蛍痢坑藍賊搾" +
            "臼畔孔呂拷廉牙謹窯褒堕桟某虹泌漸藻呪串嚇凸腫蚊韻硝箸勅棺儒摯眉薪賜繕栓蜜凹艶股錬" +
            "蜂詔妄蚕脊嗣嫉肢恣畝抄爽惰蛮壱瑠弧訃但芋倣緻哺罵蔑繭且斤賦痘耗伎箇瞭冶汰璃塑濫勾" +
            "唾喩嘲妬崖憬拉柵沃淫璧窟腺舷苛萎蔽詮諧貪踪辣醒頰鬱賂頓顎"),
        KanjiTheme("Mostly in names", "主に名前の漢字",
            "伊智弘彦阿李浩宏之昌靖也磯聡曙萩栗嘉旭辰霞淳鳩桂晋晃桐鷹猪紘庄敦祐鵬亘笹綾毅稔楊" +
            "駿亮椿圭蓮瑞伍蘭秦茅郁楠玲輔翔肇亨嶺喬寅乃洲樺槙巌胡峻槻蝶琢蕉琉朋遼橘漱苑巽杜欣" +
            "巴禎稜倭斐魁鴻於赳葵禄孟尭巳暢芹杏鳳馨慧彬匡欽嵯綜翠鮎榛惣蔦隼渚稀芙皐雛佑耀黛惟" +
            "渥惇脩甫嬉蒼暉只檀凱彗梓丑汐絢朔叶伽黎冴萌偲允蒔鯉遥舜瑛彪卯綺茜凌皓洸毬緋鯛怜邑" +
            "碧啄穣酉悌柚楓哉栞亦詢紗眸玖錘颯諄倖笙侃裟洵爾昴銑莞伶碩宥滉晏迪綸竣晨燦麿頌琳梧" +
            "澪匁晟衿凪梢茄勺恕蕗瑚燎柊侑嵩捺蓉茉袈燿誼勁菖椋叡紬胤凜亥脹麟莉瑶瑳耶椰絃丞奎昂" +
            "柾熙菫諒鞠崚捷")
    )

}
