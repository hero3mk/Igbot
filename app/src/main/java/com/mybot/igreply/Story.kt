package com.mybot.igreply

import android.content.Context
import org.json.JSONObject

/**
 * "الراديو" — a hand-written text adventure: four chapters, 7 endings, three choices at
 * every step. An Alexandria flat, a radio that switches itself on at 2:14, and a promise
 * made in 1973. Written for this app line by line: nothing generated, no server.
 */
object Story {
    private const val STATE = "story_state_v1"
    private const val ENDS = "story_ends_v1"

    private fun lang(c: Context) = Lang.code(c)
    private fun t(c: Context, ar: String, en: String) = BotLoc.t(c, ar, en)
    private fun tf(c: Context, ar: String, en: String, vararg a: Any) = BotLoc.f(c, ar, en, *a)

    private data class Choice(val n: String, val ar: String, val en: String, val next: String)
    private data class Node(val id: String, val ar: String, val en: String, val choices: List<Choice>)

    private val total = 7
    private val nodes: Map<String, Node> = listOf(
        Node("start","🌙 *الراديو* — الفصل الأول: الشقة\n\nورثت شقة جدك في إسكندرية، عمارة قديمة قدام البحر. أول ليلة، 2:14، الراديو في الأوضة اللي مليانة تراب بيشتغل لوحده.\nصوت ست بيقرا أسماء. وواحد من الأسماء اسمك.","🌙 *The Radio* — Chapter One: The Flat\n\nYou inherited your grandfather's flat in Alexandria, an old building facing the sea. On the first night, 2:14, the dusty radio in the back room switches itself on.\nA woman's voice is reading names. One of them is yours.",listOf(Choice("1","تدخل الأوضة","go into the room","room"), Choice("2","تقطع الكهربا","cut the power","unplug"), Choice("3","تسمع من بره","listen from outside","listen"))),
        Node("room","🚪 ريحة شمع ونفتالين. الراديو على الكومودينو والمفتاح لسه مدوّر، جنبه صورة قديمة لست شبهك، ودرج مش مقفول.","🚪 Candle wax and mothballs. The radio sits on the nightstand, dial still turned, an old photo of a woman who looks like you beside it, and an unlocked drawer.",listOf(Choice("1","تشغل الراديو","switch it on","play"), Choice("2","تفتح الدرج","open the drawer","drawer"), Choice("3","تخرج","leave","escape"))),
        Node("escape","🚶 قفلت باب الأوضة وخرجت للصالة. الراديو لسه بيتكلم من ورا الباب، والصوت بقى أهدى، زي حد بيستنى حد يرجع.","🚶 You shut the room and went back to the living room. The radio kept talking behind the door, quieter now, like someone waiting for you to come back.",listOf(Choice("1","تخرج من الشقة","leave the flat","night"), Choice("2","ترجع للأوضة","go back in","room"), Choice("3","تقفل باب الشقة وتنزل","lock up and go down","night"))),
        Node("unplug","🔌 شديت الفيشة. سكت. هوا بارد جاي من تحت الباب، وبعدها خبطتين على باب الشقة.","🔌 You pulled the plug. Silence. Cold air under the door, then two knocks.",listOf(Choice("1","تفتح الباب","open the door","door"), Choice("2","تبص من العين السحرية","use the peephole","peep"), Choice("3","تستخبى","hide","night"))),
        Node("listen","🎙 الصوت بيقرا أسماء ومواعيد زي نشرة للي مش موجودين. في الآخر قال اسمك، وتاريخ النهارده، وقال: «تعالى خد حاجتك».","🎙 The voice reads names and times like a bulletin for people who are not here. Then your name, today's date, and: \"Come and take what is yours.\"",listOf(Choice("1","ترد عليه","answer it","talk"), Choice("2","تسجله","record it","record"), Choice("3","تقفله","switch it off","night"))),
        Node("play","📻 الراديو فتح على أغنية من 1973. لما خلصت، صوت ست: «أخيرًا رجعت. مستنياك من زمان.»","📻 It opened on a song from 1973. When it ended, a woman's voice: \"You're finally back. I have waited a long time.\"",listOf(Choice("1","تكلمها","talk to her","talk"), Choice("2","تسأل عن جدك","ask about your grandfather","letters"), Choice("3","تطلع","leave","night"))),
        Node("drawer","🗄 جوابات مربوطة بمطاط، صورة نفس الست، ومفتاح صغير مش بتاع الشقة.","🗄 Letters tied with a rubber band, the same woman's photo, and a small key that fits nothing in the flat.",listOf(Choice("1","تقرا الجواب","read the letter","letters"), Choice("2","تاخد المفتاح","take the key","key"), Choice("3","تسيب كل حاجة","leave it all","night"))),
        Node("door","🚪 جارتك العجوزة: «إنت سامع الراديو ده؟ بقاله عشرين سنة مبيشتغلش. جدك قفله يوم ما ساب البلد.»","🚪 Your elderly neighbour: \"You hear that radio? It has not worked in twenty years. Your grandfather switched it off the day he left.\"",listOf(Choice("1","تقولها إنه شغال","tell her it is on","truth"), Choice("2","تسألها عن جدك","ask about him","letters"), Choice("3","تقفل الباب","close the door","night"))),
        Node("peep","👁 مفيش حد. بس نور السلم مولّع وظل واقف مش متحرك، والراديو جوه بقى أعلى.","👁 Nobody. But the stair light is on and a shadow stands perfectly still. Inside, the radio gets louder.",listOf(Choice("1","تفتح بسرعة","open quickly","door"), Choice("2","ترجع للراديو","go back","play"), Choice("3","تنزل للبواب","go to the doorman","bawab"))),
        Node("talk","🗣 قلت «مين؟». الصوت رد بنفس كلامك بنفس نغمتك بس بصوت ست: «أنا اللي كنت بتسمعها وإنت صغير.»","🗣 \"Who is this?\" The voice repeated your words in your own tone, in a woman's voice: \"I am the one you heard as a child.\"",listOf(Choice("1","تسألها مين","ask who","truth"), Choice("2","تقفله وتنزل","switch off and go down","bawab"), Choice("3","تكمل تسمع","keep listening","end_listen"))),
        Node("record","📱 سجلت ست دقايق. الصبح التسجيل فاضي غير نفسك، بس في 5:58 صوت بيقول اسمك بهدوء.","📱 Six minutes recorded. In the morning the file holds only your breathing, except at 5:58, a voice saying your name.",listOf(Choice("1","ترجع للشقة","go back","key"), Choice("2","تمسح التسجيل","delete it","night"), Choice("3","تسمع تاني بالليل","listen again at night","play"))),
        Node("letters","✉️ جوابات بخط جدك 1973: أخته نعمة، مذيعة في راديو الإسكندرية، اختفت يوم مطرة أثناء بث مباشر. سمع صوتها بعد أسبوع، قفل الراديو، وسافر.","✉️ Letters in your grandfather's hand, 1973: his sister Ne'ma, an announcer at Alexandria radio, vanished on a rainy day during a live broadcast. He heard her a week later, switched the radio off, and left.",listOf(Choice("1","تدور على نعمة","search for Ne'ma","search"), Choice("2","تسأل الجيران","ask the neighbours","door"), Choice("3","تنسى الحكاية","forget it","night"))),
        Node("key","🔑 المفتاح مش بتاع باب الشقة. لفيت البيت كله، ولقيت باب صغير مخفي ورا الدولاب، والمفتاح دخل من أول مرة.","🔑 The key fits no door in the flat. You searched everywhere and found a small hidden door behind the wardrobe. It turned first try.",listOf(Choice("1","تفتحه","open it","room2"), Choice("2","تخبط الأول","knock first","end_knock"), Choice("3","تسيب المفتاح","leave the key","night"))),
        Node("bawab","🧹 البواب: «شقة جدك؟ فاضية من 2003. بنفتحها كل عيد ننضفها. الراديو ده محدش بيقرب له.»","🧹 The doorman: \"Your grandfather's flat? Empty since 2003. We open it every Eid to clean. Nobody goes near that radio.\"",listOf(Choice("1","تصعد وتفتح الدرج","go up to the drawer","drawer"), Choice("2","تسأله عن نعمة","ask him about Ne'ma","search"), Choice("3","تنام","sleep","night"))),
        Node("truth","👵 «اسمها نعمة. يوم ما اختفت، الراديو فضل شغال لوحده أسبوع. جدك كان بيقول إنها لسه بتكلمه.»","👵 \"Her name was Ne'ma. The week she disappeared the radio played on its own for seven days. Your grandfather said she was still talking to him.\"",listOf(Choice("1","تقرا الجوابات","read the letters","letters"), Choice("2","تنزل تقفله","go down and switch it off","night"), Choice("3","ترجع تسمع","go back and listen","end_listen"))),
        Node("search","🔎 نعمة: مذيعة، 26 سنة، اختفت 4 نوفمبر 1973 أثناء بث مباشر. المحطة ورا الكورنيش اتقفلت بعدها بأسبوع، ومحدش شال الأجهزة.","🔎 Ne'ma: announcer, 26, vanished 4 November 1973 during a live broadcast. The station behind the Corniche closed a week later and nobody removed the equipment.",listOf(Choice("1","تروح المحطة","go to the station","station"), Choice("2","تنزل البدروم","go to the basement","basement"), Choice("3","تسأل البواب عن مفتاح","ask the doorman for a key","bawab2"))),
        Node("room2","🚪 *الفصل التاني: اللي ورا الدولاب*\n\nأوضة قد دولاب. كرسي متخشب قدام راديو تاني، وكوباية شاي لسه سخنة. على الحيطة أسماء وتواريخ محفورة، آخر واحد تاريخ النهارده.","🚪 *Chapter Two: Behind the Wardrobe*\n\nA room the size of a closet. A wooden chair facing another radio, a glass of tea still warm. Names and dates scratched into the wall, the last one today's.",listOf(Choice("1","تقعد على الكرسي","sit in the chair","chair"), Choice("2","تقرا الحيطة","read the wall","wall"), Choice("3","تطلع وتتصل بحد","go out and call someone","call"))),
        Node("chair","🪑 قعدت. الراديو شغّل صوتك وإنت عنده سبع سنين: «فين نعمة؟». الصوت اللي رد مش صوت جدك.","🪑 You sat. The radio played your own voice at seven: \"Where is Ne'ma?\" The voice that answered was not your grandfather's.",listOf(Choice("1","تكلم","speak","speak"), Choice("2","تسكت","stay quiet","quiet"), Choice("3","تقوم","get up","room2"))),
        Node("wall","🧱 أسماء وتواريخ: 1973، 1981، 1994، 2003، وكل اسم جنبه 2:14. في النص اسم نعمة وساعة فاضية.","🧱 Names and dates: 1973, 1981, 1994, 2003, each with 2:14 beside it. In the middle, Ne'ma's name and an empty clock.",listOf(Choice("1","تصور الحيطة","photograph it","photo"), Choice("2","تحفر بمفتاح","scrape it","plate"), Choice("3","تطلع","leave","room2"))),
        Node("call","📞 أمك سمعت صوت التليفزيون في الخلفية وبعدين سكتت: «إنت في الشقة؟ اطلع منها دلوقتي. مش وقته.»","📞 Your mother, TV in the background, then silence: \"You're in the flat? Get out now. It is not the time.\"",listOf(Choice("1","تسمع كلامها","obey her","night"), Choice("2","تسألها عن نعمة","ask about Ne'ma","mother"), Choice("3","تقفل السكة","hang up","room2"))),
        Node("speak","🗣 «نعمة؟» — «أنا مسبتش المكان. الراديو مش بيسجل الأصوات، بيسجل اللي مستني.»","🗣 \"Ne'ma?\" — \"I never left. A radio does not record voices. It records whoever is waiting.\"",listOf(Choice("1","تسألها إزاي","ask how","how"), Choice("2","تقفله","switch it off","off"), Choice("3","تنزل البدروم","go to the basement","basement"))),
        Node("quiet","🤫 سكتّ. بعد دقيقة كوباية الشاي بقت فاضية، والكرسي بقى دافي، والباب اللي وراك اتقفل لوحده.","🤫 You stayed quiet. A minute later the tea was gone, the chair was warm, and the door behind you had closed itself.",listOf(Choice("1","تدور في الأوضة","search the room","tapes"), Choice("2","تقعد تاني","sit again","chair"), Choice("3","تطلع","leave","room2"))),
        Node("photo","📷 في الصورة: نفس الأوضة، وفي الكرسي حد قاعد. مش إنت.","📷 The photo shows this room, and someone sitting in the chair. Not you.",listOf(Choice("1","تقرب","look closer","closer"), Choice("2","تمسحها","delete it","plate"), Choice("3","تطلع تجري","run","night"))),
        Node("closer","🔍 اللي قاعد لابس هدومك، وباين إنه بيبصلك من جوه الصورة.","🔍 The person wears your clothes, and is looking out of the photo at you.",listOf(Choice("1","تلف وراك","turn around","end_room"), Choice("2","تحرق الصورة","burn it","plate"), Choice("3","تجري","run","night"))),
        Node("plate","🔩 تحت المحارة لوحة نحاسية: تردد 88.8، وتحته كلمة «البدروم»، ووراها ورقة: «المفتاح مع البواب».","🔩 Under the plaster a brass plate: frequency 88.8, the word \"basement\", and behind it a note: \"the key is with the doorman\".",listOf(Choice("1","تنزل البدروم","go to the basement","basement"), Choice("2","تسأل البواب","ask the doorman","bawab2"), Choice("3","تطلع من العمارة","leave the building","night"))),
        Node("tapes","📦 تحت الكرسي صندوق شرايط 1973 بخط جدك، وفوقه شريط مكتوب عليه «نعمة — آخر بث».","📦 Under the chair a box of tapes marked 1973 in your grandfather's hand, and on top one labelled \"Ne'ma — last broadcast\".",listOf(Choice("1","تشغل الشريط","play the tape","tape"), Choice("2","تاخد الصندوق","take the box","plate"), Choice("3","تطلع","leave","room2"))),
        Node("night","🏚 بتّ عند البواب. الصبح حكى إن العمارة كان فيها محطة راديو صغيرة في الخمسينات، واتقفلت بعد ما نعمة اختفت.","🏚 You slept at the doorman's. In the morning he told you the building had a small radio station in the fifties, closed after Ne'ma disappeared.",listOf(Choice("1","تنزل معاه","go down with him","basement"), Choice("2","تتصل بالرقم اللي في الجواب","call the number in the letter","call2"), Choice("3","تطلع من البلد","leave town","end_leave"))),
        Node("mother","📞 نعمة كانت آخر صوت على الميكروفون ليلة المطرة. البث اتقطع في نص جملة، والجملة دي اتسمعت تاني بعد أسبوع من غير إذاعة.","📞 Ne'ma was the last voice on the microphone that rainy night. The broadcast cut mid-sentence, and that sentence was heard again a week later from no station at all.",listOf(Choice("1","تروح المحطة","go to the station","station"), Choice("2","تسمع الشريط","hear the tape","tape"), Choice("3","ترجع للشقة","go back to the flat","room2"))),
        Node("how","🎚 «كل راديو في البلد بيوصل لنفس السلك. اللي بيسكت في مكان، بيسمع في مكان تاني. جدك عرف يوصلني، وقفل الباب وراه.»","🎚 \"Every radio in this city reaches the same wire. Whoever goes quiet in one place is heard in another. Your grandfather learned to reach me, and locked the door behind him.\"",listOf(Choice("1","تقفله","switch it off","off"), Choice("2","تنزل البدروم","go to the basement","basement"), Choice("3","تروح المحطة","go to the station","station"))),
        Node("off","⏻ دوّرت المفتاح. النور قطع والراديو سكت. في الضلمة حسيت بإيد على كتفك، خفيفة زي حد بيسندك.","⏻ You turned the dial. The lights died and the radio went silent. In the dark, a hand on your shoulder, light, like someone steadying you.",listOf(Choice("1","تلف","turn around","end_knock"), Choice("2","تجري","run","night"), Choice("3","تثبت","stand still","end_silence"))),
        Node("call2","☎️ الرقم رد ومفيش كلام: نفس البث، نفس صوت الست، بيقرا أسماء ويقفل السكة.","☎️ The number answered with no words: the same broadcast, the same woman reading names, then the line went dead.",listOf(Choice("1","تكلم","speak","live"), Choice("2","تسمع","listen","end_listen"), Choice("3","تقفل","hang up","night"))),
        Node("bawab2","🔑 البواب طلع مفتاح من علبة صفيح: «ده بتاع البدروم. جدك إداهولي وقال متديش لحد. إنت شبهه، خده.»","🔑 The doorman took a key from a tin box: \"This is the basement. Your grandfather told me never to hand it over. You look like him. Take it.\"",listOf(Choice("1","تنزل البدروم","go to the basement","basement"), Choice("2","تروح المحطة","go to the station","station"), Choice("3","تطلع","leave","night"))),
        Node("basement","🔦 *الفصل التالت: البدروم*\n\nالبدروم مش مخزن: استوديو بث قديم، أجهزة لسه بتلمع، ميكروفون على طرابيزة، وليد أحمر شغال.","🔦 *Chapter Three: The Basement*\n\nNot a storeroom: an old broadcast studio, equipment still polished, a microphone on a table, and a red light on.",listOf(Choice("1","تشغل الجهاز","switch the transmitter on","live"), Choice("2","تقرا دفتر البث","read the log","log"), Choice("3","تطلع","go back up","night"))),
        Node("station","📻 *الفصل الرابع: المحطة*\n\nالشارع زي ما هو في الجواب. الباب مفتوح، جوه ضلمة وتكييف قديم لسه شغال. على الحيطة: «راديو الإسكندرية — استوديو 3».","📻 *Chapter Four: The Station*\n\nThe street is as the letter described. The door is open, dark inside, an old air conditioner still running. On the wall: \"Alexandria Radio — Studio 3\".",listOf(Choice("1","تدخل الاستوديو","enter the studio","booth"), Choice("2","تقرا دفتر البث","read the log","log"), Choice("3","تطلع","leave","end_leave"))),
        Node("log","📓 دفتر البث مفتوح على 4 نوفمبر 1973. آخر سطر: «البث اتقطع. نعمة مش هنا. أنا قافل المحطة ومش هفتحها تاني.» وتحت السطر توقيع جدك.","📓 The log lies open at 4 November 1973. Last line: \"Broadcast cut. Ne'ma is not here. I am closing the station and will not open it again.\" Under it, your grandfather's signature.",listOf(Choice("1","تدخل الاستوديو","enter the studio","booth"), Choice("2","تشغل البث","switch the transmitter on","live"), Choice("3","تطلع","leave","end_leave"))),
        Node("booth","🎙 كرسيين: واحد مليان تراب والتاني دافي. الميكروفون شغال، والليد الأحمر مولّع، وورقة على الطرابيزة: «اقرا الأسماء».","🎙 Two chairs: one dusty, one warm. The microphone is live, the red light on, a sheet on the table: \"Read the names\".",listOf(Choice("1","تقعد وتقرا","sit and read","live"), Choice("2","تشغل الشريط","play the tape","tape"), Choice("3","تطلع","leave","end_leave"))),
        Node("tape","📼 صوت نعمة بيقرا نشرة، وفي آخرها: «لو حد سمعني، أنا هنا. مستنية حد يفتح الميكروفون تاني.» وبعدها سكوت 26 سنة.","📼 Ne'ma reading a bulletin, ending: \"If anyone hears me, I am here. Waiting for someone to open the microphone again.\" Then twenty-six years of silence.",listOf(Choice("1","ترد عليها","answer her","live"), Choice("2","ترجع الشريط","rewind","log"), Choice("3","تقفله","stop it","end_silence"))),
        Node("live","🔴 *البث شغال*\n\nالليد الأحمر قدامك، الميكروفون مفتوح، والسماعة بتقول «إحنا على الهوا». البلد كلها ممكن تسمع، أو مفيش حد خالص.","🔴 *You are live*\n\nRed light, open microphone, the earpiece saying \"we are on air\". The whole city might hear, or nobody at all.",listOf(Choice("1","تقول اسم نعمة","say Ne'ma's name","end_neema"), Choice("2","تقول اسمك","say your own name","end_dj"), Choice("3","تسكت","say nothing","end_silence"))),
        Node("end_listen","🎧 *نهاية: اللي سمع*\n\nقعدت تسمع لحد الفجر. الصوت قرا أسماء اليوم، ولما وصل لاسمك سكت. الصبح الراديو كان ساقع والشقة ريحتها نعناع. من يومها بتسمع نفس الصوت كل ليلة 2:14، وبقيت تستنى.","🎧 *Ending: The one who listened*\n\nYou listened until dawn. The voice read the day's names, and when it reached yours it stopped. By morning the radio was cold and the flat smelled of mint. Since then you hear it every night at 2:14, and you have started to wait.",listOf()),
        Node("end_room","🚪 *نهاية: الأوضة اللي ورا الدولاب*\n\nلفيت وراك، مفيش حد. رجعت للصورة: الكرسي فاضي والأوضة مقفولة. طلعت للصالة والدولاب رجع مكانه، والمفتاح مش في جيبك، والراديو بيقول اسمك من جوه.","🚪 *Ending: The room behind the wardrobe*\n\nYou turned: nobody. The photo now shows an empty chair and a shut room. Back in the living room the wardrobe was in place, the key was gone from your pocket, and the radio was saying your name from inside.",listOf()),
        Node("end_knock","✊ *نهاية: اللي خبط*\n\nخبطت، واللي جوه خبط بنفس الإيقاع. خبطت تاني، رد بنفس الإيقاع. قعدت تخبط لحد ما لقيت إيد بتخبط وإيد بتسمع. الباب فضل مقفول، والصوت بقى من جوه دماغك.","✊ *Ending: The one who knocked*\n\nYou knocked, and something inside knocked back in exactly your rhythm. You kept going until one hand was knocking and the other was listening. The door stayed shut and the sound moved inside your head.",listOf()),
        Node("end_leave","🌅 *نهاية: اللي مشي*\n\nقفلت الشقة وبعتها لراجل غريب دفع كاش ومش سأل عن الراديو. سنة بعدها وصلتك رسالة صوتية من رقم غريب: تسجيل للراديو، وفيه صوتك إنت.","🌅 *Ending: The one who left*\n\nYou locked the flat and sold it to a stranger who paid cash and never asked about the radio. A year later a voice note arrived from an unknown number: a recording of the radio, and in it, your own voice.",listOf()),
        Node("end_silence","🔇 *نهاية: الصمت*\n\nسكتّ. البث شغّل السكوت عشر دقايق واتقفل لوحده. المحطة قفلت تاني والبدروم رجع مخزن. بس كل مرة حد في العمارة يشغل راديو قديم، بيسمع نفس الست بتسأل: «فيه حد؟»","🔇 *Ending: The silence*\n\nYou said nothing. The broadcast carried the silence for ten minutes and closed itself. The station shut again and the basement became a storeroom. But whenever anyone in the building switches on an old radio, they hear the same woman asking: \"Is anyone there?\"",listOf()),
        Node("end_neema","🤍 *نهاية: اللي رجّعها*\n\nقلت «نعمة» في الميكروفون. البث اتقطع، وبعد ثانية سمعت صوتها جنبك في الاستوديو مش في السماعة: «شكرًا. الوعد اتنفذ.» الكرسي التراب بقى دافي، والدافي بقى تراب. طلعت والساعة 2:15.","🤍 *Ending: The one who brought her back*\n\nYou said \"Ne'ma\" into the microphone. The broadcast cut, and a second later her voice was beside you in the studio, not in the speaker: \"Thank you. The promise is kept.\" The dusty chair turned warm and the warm one turned to dust. You walked out at 2:15.",listOf()),
        Node("end_dj","🎙 *نهاية: اللي بقى الصوت*\n\nقلت اسمك. البث رجع لورا 1973 ووقف. الصبح المحطة كانت مقفولة من جوه، وإنت في الشقة بتسمع راديو بيقول اسمك. اللي جاي في العمارة بقى يسمع صوتين.","🎙 *Ending: The one who became the voice*\n\nYou said your own name. The broadcast ran back to 1973 and stopped. By morning the station was locked from inside and you were in the flat listening to a radio saying your name. Whoever comes next in that building hears two voices now.",listOf()),
    ).associateBy { it.id }

    val commands = setOf("!story", "!s1", "!s2", "!s3")
    fun isCmd(cmd: String) = cmd in commands

    private fun state(c: Context): JSONObject =
        try { JSONObject(Store.getS(c, STATE, "{}")) } catch (e: Exception) { JSONObject() }

    private fun put(c: Context, sender: String, node: String?) {
        val all = state(c)
        if (node == null) all.remove(sender) else all.put(sender, JSONObject().put("n", node))
        Store.setS(c, STATE, all.toString())
    }

    private fun found(c: Context): MutableSet<String> = try {
        org.json.JSONArray(Store.getS(c, ENDS, "[]")).let { a -> (0 until a.length()).map { a.getString(it) }.toMutableSet() }
    } catch (e: Exception) { mutableSetOf() }

    private fun render(c: Context, node: Node): String {
        val body = BotLoc.t(c, node.ar, node.en)
        if (node.choices.isEmpty()) {
            return body + "\n\n" + t(c, "نهايات لقيتها: " + found(c).size + " من " + total,
                "Endings found: " + found(c).size + " of " + total) +
                "\n" + t(c, "من الأول: ", "From the start: ") + cmd("!s")
        }
        val opts = node.choices.joinToString("\n") { ch ->
            cmd("!s" + ch.n) + "  " + (BotLoc.t(c, ch.ar, ch.en))
        }
        return body + "\n\n" + opts
    }

    fun handle(c: Context, sender: String, message: String): String? {
        val cmd = message.trim().split(Regex("\\s+")).first().lowercase()
        if (cmd == "!story") {
            put(c, sender, "start")
            return render(c, nodes.getValue("start"))
        }
        val pick = when (cmd) { "!s1" -> "1"; "!s2" -> "2"; "!s3" -> "3"; else -> return null }
        val cur = state(c).optJSONObject(sender)?.optString("n", "") ?: ""
        val node = nodes[cur] ?: run {
            put(c, sender, "start")
            return t(c, "مفيش قصة شغالة. دي البداية:", "No story running. Here is the start:") +
                "\n\n" + render(c, nodes.getValue("start"))
        }
        val choice = node.choices.firstOrNull { it.n == pick }
            ?: return t(c, "مفيش اختيار بالرقم ده في المشهد الحالي.", "No such choice in this scene.")
        val next = nodes[choice.next] ?: return null
        put(c, sender, if (next.choices.isEmpty()) null else next.id)
        val out = render(c, next)
        if (next.choices.isEmpty()) {
            val seen = found(c)
            if (seen.add(next.id)) {
                Store.setS(c, ENDS, org.json.JSONArray(seen.toList()).toString())
                GameEngine.addScore(c, sender, 3)
                return out + "\n\n" + t(c, "+3 نقاط لأول مرة توصل للنهاية دي.", "+3 points for reaching this ending for the first time.")
            }
        }
        return out
    }
}
