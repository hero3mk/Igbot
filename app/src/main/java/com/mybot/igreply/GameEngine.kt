package com.mybot.igreply

import android.content.Context
import org.json.JSONObject
import kotlin.random.Random

/** Local per-sender mini-game engine. It only handles explicit game commands or replies during an active game. */
object GameEngine {
    private const val STATE_KEY = "replix_game_states_v2"
    private const val SCORE_KEY = "replix_game_scores_v2"
    private data class Q(val q:String,val a:String,val choices:String="")
    private val trivia get() = GameBanks.trivia.map { Q(it[0], it[1], it[2]) }
    private val emojiQuestions = listOf(
        Q("🐝 + 🍯 = ؟","عسل النحل"), Q("🌧️ + 🌈 = ؟","قوس قزح"), Q("🌙 + ⭐ = ؟","الليل"),
        Q("🐟 + 👑 = ؟","السمكة الملكية"), Q("🔥 + 🏠 = ؟","حريق")
    )
    private val scrambles = listOf("مكتبة" to "ةبتكم", "مدرسة" to "ةسردم", "كمبيوتر" to "رتويبمك", "تفاحة" to "ةحافت", "إنترنت" to "تنرتنا")

    private fun states(c:Context)=try{JSONObject(Store.getS(c,STATE_KEY,"{}"))}catch(_:Exception){JSONObject()}
    private fun scores(c:Context)=try{JSONObject(Store.getS(c,SCORE_KEY,"{}"))}catch(_:Exception){JSONObject()}
    private fun save(c:Context,o:JSONObject)=Store.setS(c,STATE_KEY,o.toString())
    private fun state(c:Context,s:String?)=if(s==null)null else states(c).optJSONObject(s)
    private val stateLock=Any()
    private fun putState(c:Context,s:String?,o:JSONObject?) = synchronized(stateLock) { if(s==null) return@synchronized; val all=states(c); if(o==null) all.remove(s) else all.put(s,o); save(c,all) }
    private fun addPoint(c:Context,s:String,n:Int=1){
        // a chat name is not a player: never store points under a group title
        if(Users.isGroupTitle(c,s)) return
        val k=Users.key(c,s)
        val a=scores(c);a.put(k,a.optInt(k,0)+n);Store.setS(c,SCORE_KEY,a.toString())
    }
    /** Move points saved under an old display name or nickname to the registered username. */
    fun mergeScore(c:Context,from:String,to:String):Int{
        val a=scores(c);val fk=from.trim();val tk=to.trim()
        if(fk.equals(tk,true)) return 0
        val v=a.optInt(fk,0)
        if(v==0){ if(a.has(fk)) a.remove(fk); Store.setS(c,SCORE_KEY,a.toString()); return 0 }
        a.put(tk,a.optInt(tk,0)+v);a.remove(fk);Store.setS(c,SCORE_KEY,a.toString());return v
    }
    fun addScore(c:Context,s:String,n:Int){ addPoint(c,s,n); if(n>0) Economy.recordWin(c,s) }
    /** Points without counting a win (quest rewards, shop spending, challenge transfers). */
    fun award(c:Context,s:String,n:Int)=addPoint(c,s,n)
    fun totalScore(c:Context)=scores(c).optInt("__total",0)
    fun score(c:Context,sender:String)=scores(c).optInt(Users.key(c,sender),0)
    fun enabled(c:Context)=Store.getB(c,"gamesOn",true)
    /** One line for a game command that arrives without a conversation id. */
    private fun noChatId(c:Context)=BotLoc.t(c,
        "🎮 مش قادر أفتح لعبة هنا: إندرويد مبعتليش رقم المحادثة، فمش هعرف أفصل لعبة الجيم ده عن غيره.",
        "🎮 I cannot start a game here: Android did not give me a conversation id, so I cannot keep this group's game apart from any other.")

    private fun safe(c:Context,tag:String,f:()->String?):String? =
        try { f() } catch(e:Throwable) { Crash.note(c,tag,e); null }

    private val starters=mapOf("!guess" to "guess","!rps" to "rps","!trivia" to "trivia","!emoji" to "emoji","!scramble" to "scramble","!math" to "math","!truefalse" to "tf","!tf" to "tf","!wordchain" to "wordchain","!xo" to "xo")
    fun handle(c:Context,sender:String,message:String,conv:String=sender,chatId:String?=null):String? {
        if(!enabled(c)) return null
        // short forms first: "!gs" is the same message as "!games solo"
        val msg = Short.expand(message)
        Lang.conv = conv
        val head = msg.trim().split(Regex("\\s+")).first().lowercase()
        if(Retired.isRetired(head)) return Retired.msg(c)
        Lang.handle(c, conv, msg)?.let { return it }
        safe(c,"story"){ Story.handle(c,sender,msg) }?.let { return it }
        // one broken module must never stop the bot from answering
        safe(c,"mine"){ Mine.handle(c,sender,conv,msg) }?.let { return it }
        safe(c,"economy"){ Economy.handle(c,sender,conv,msg) }?.let { return it }
        safe(c,"games"){ GameExtras.handle(c,sender,msg,conv,chatId) }?.let { return it }
        safe(c,"pack"){ GamePack.handle(c,sender,conv,msg) }?.let { return it }
        safe(c,"tools"){ Tools.handle(c,sender,msg) }?.let { return it }
        // a game needs to know which chat it is in; without that it neither starts nor moves
        val gkNow = Store.gameKey(chatId, sender)
        if (gkNow == null) {
            val headNow = msg.trim().split(Regex("\\s+")).first().lowercase()
            if (GameExtras.isGameCmd(headNow) || GamePack.isCmd(headNow)) return noChatId(c)
        }
        val reply=handleCore(c,sender,msg,conv,chatId) ?: return null
        val l=msg.trim().lowercase().removeSuffix(" start").removeSuffix(" new")
        val key=starters[l]
        if(key!=null) Economy.recordPlay(c,sender,key)
        val intro=if(key!=null) GameExtras.intro(c,key) else null
        return if(intro!=null) intro+"\n\n"+reply else reply
    }
    private fun handleCore(c:Context,sender:String,message:String,conv:String,chatId:String?):String? {
        if(!enabled(c)) return null
        // a game lives in one chat: two groups can run two games for the same player at once
        val gk=Store.gameKey(chatId,sender)
        val t=message.trim(); val l=t.lowercase()
        MafiaEngine.handle(c,sender,message)?.let { return it }
        if(l=="!games"||l=="!game"||l=="/games") return help(c)
        if(l=="!score") return "🏆 نقاطك الحالية: ${score(c,sender)}"
        if(l=="!game stop"||l=="!game quit"||l=="!guess stop") { val existed=state(c,gk)!=null;putState(c,gk,null);return if(existed) "تم إنهاء اللعبة. ابعت !g لاختيار لعبة تانية." else "مفيش لعبة شغالة حاليًا. ابعت !g." }
        if(l.startsWith("!guess")) {
            if(l=="!guess"||l=="!guess start"||l=="!guess new") {val n=Random.nextInt(1,101);putState(c,gk,JSONObject().put("type","guess").put("n",n).put("tries",0));return "🎯 اخترت رقم من 1 لـ 100. ابعت تخمينك كرقم. للإلغاء: !game stop"}
        }
        if(l=="!rps"||l=="!rps start") {putState(c,gk,JSONObject().put("type","rps"));return "✊ حجر ولا 📄 ورقة ولا ✂️ مقص؟ ابعت: حجر أو ورقة أو مقص"}
        if(l=="!trivia"||l=="!trivia start") {val q=trivia.random();putState(c,gk,JSONObject().put("type","trivia").put("a",q.a).put("q",q.q));return "🧠 سؤال معلومات عامة:\n${q.q}\nالاختيارات: ${q.choices}\nابعت إجابتك."}
        if(l=="!emoji"||l=="!emoji start") {val q=emojiQuestions.random();putState(c,gk,JSONObject().put("type","emoji").put("a",q.a));return "😎 فك شفرة الإيموجي:\n${q.q}\nإيه الإجابة؟"}
        if(l=="!scramble"||l=="!scramble start") {val p=scrambles.random();putState(c,gk,JSONObject().put("type","scramble").put("a",p.first));return "🔤 رتب الحروف دي عشان تطلع كلمة مفهومة:\n${p.second}"}
        if(l=="!coin") return "🪙 ${if(Random.nextBoolean()) "صورة" else "كتابة"}! ابعت !coin تاني لرمي العملة مرة أخرى."
        if(l=="!dice") return "🎲 النتيجة: ${Random.nextInt(1,7)}"
        if(l=="!math"||l=="!math start") {val a=Random.nextInt(2,21);val b=Random.nextInt(2,13);val op=if(Random.nextBoolean()) "+" else "×";val ans=if(op=="+")a+b else a*b;putState(c,gk,JSONObject().put("type","math").put("a",ans));return "➗ تحدي الحساب السريع: $a $op $b = ؟"}
        if(l=="!truefalse"||l=="!tf") {val q= listOf(Triple("الشمس نجم.","صح",true),Triple("الخفاش من الطيور.","غلط",false),Triple("الماء يتجمد عند صفر مئوية تقريبًا.","صح",true),Triple("عدد أيام الأسبوع 8.","غلط",false)).random();putState(c,gk,JSONObject().put("type","tf").put("a",q.second));return "✅❌ صح ولا غلط؟\n${q.first}\nابعت صح أو غلط."}
        if(l=="!wordchain"||l=="!wordchain start") {putState(c,gk,JSONObject().put("type","wordchain").put("last",""));return "🔗 سلسلة الكلمات بدأت! ابعت أي كلمة عربية، والرد التالي لازم يبدأ بآخر حرف من كلمتك. اكتب !game stop للإيقاف."}
        if(l=="!xo"||l=="!xo start") {putState(c,gk,JSONObject().put("type","xo").put("board","........."));return "⭕ XO ضد البوت! اختار خانة من 1 لـ 9:\n${board(".........")}"}
        val st=state(c,gk)?:return null
        val type=st.optString("type")
        if(type=="wordchain") {val prev=st.optString("last");if(t.isBlank())return null;if(prev.isNotEmpty()&&t.first()!=prev.last())return "لازم كلمتك تبدأ بحرف «${prev.last()}». جرّب تاني.";st.put("last",t);putState(c,gk,st);return "حلو! كلمتك اتقبلت. دلوقتي ابعت كلمة تبدأ بحرف «${t.last()}»."}
        if(type=="rps") {val user=when(l){"حجر","rock"->0;"ورقة","paper"->1;"مقص","scissors","قص"->2;else->-1};if(user<0)return "اختار حجر أو ورقة أو مقص.";val bot=Random.nextInt(3);val names=listOf("حجر","ورقة","مقص");val result=when{user==bot->"تعادل!";(user-bot+3)%3==1->"كسبت الجولة! 🏆";else->"البوت كسب الجولة!"};if(user!=bot&&(user-bot+3)%3==1)addPoint(c,sender);putState(c,gk,null);return "أنت: ${names[user]}\nالبوت: ${names[bot]}\n$result\nابعت !rps للعب تاني."}
        if(type=="xo") {val pos=t.toIntOrNull()?.minus(1)?:return "ابعت رقم خانة من 1 لـ 9.";if(pos !in 0..8)return "اختار رقم من 1 لـ 9.";val b=st.optString("board",".........").toCharArray();if(b[pos]!='.')return "الخانة دي مش فاضية. اختار غيرها.\n${board(String(b))}";b[pos]='X';if(winner(b,'X')){putState(c,gk,null);addPoint(c,sender,2);return "🎉 كسبت XO!\n${board(String(b))}\n+2 نقطة"};if(b.none{it=='.'}){putState(c,gk,null);return "تعادل!\n${board(String(b))}"};val move=bestMove(b);b[move]='O';if(winner(b,'O')){putState(c,gk,null);return "البوت كسب المرة دي!\n${board(String(b))}"};if(b.none{it=='.'}){putState(c,gk,null);return "تعادل!\n${board(String(b))}"};st.put("board",String(b));putState(c,gk,st);return "دورك!\n${board(String(b))}\nاختار خانة فاضية من 1 لـ 9."}
        val answer=st.optString("a");val normalized=l.replace("أ","ا").replace("إ","ا").replace("آ","ا").trim();val expected=answer.lowercase().replace("أ","ا").replace("إ","ا").replace("آ","ا").trim()
        if(type=="guess") {val g=t.toIntOrNull()?:return "ابعت رقم من 1 لـ 100.";if(g !in 1..100)return "الرقم لازم يكون من 1 لـ 100.";val target=st.optInt("n");val tries=st.optInt("tries")+1;if(g==target){putState(c,gk,null);addPoint(c,sender);return "🎉 صح! الرقم كان $target. عرفته في $tries محاولة. +1 نقطة\nابعت !guess للعب تاني."};st.put("tries",tries);putState(c,gk,st);return if(g<target) "⬆️ الرقم أكبر من $g. المحاولات: $tries" else "⬇️ الرقم أصغر من $g. المحاولات: $tries"}
        if(normalized==expected || (type=="tf"&&((normalized=="صح"&&expected=="صح")||(normalized=="غلط"&&expected=="غلط")))) {putState(c,gk,null);addPoint(c,sender);return "✅ إجابة صحيحة! +1 نقطة\nابعت !g للعب لعبة تانية."}
        putState(c,gk,null);return "❌ مش دي الإجابة. الإجابة الصحيحة: $answer\nابعت !g للعب من جديد."
    }
    private fun help(c:Context)=GameExtras.menu(c)
    private fun board(b:String)="1️⃣ ${b[0]} | 2️⃣ ${b[1]} | 3️⃣ ${b[2]}\n4️⃣ ${b[3]} | 5️⃣ ${b[4]} | 6️⃣ ${b[5]}\n7️⃣ ${b[6]} | 8️⃣ ${b[7]} | 9️⃣ ${b[8]}"
    private val lines=listOf(listOf(0,1,2),listOf(3,4,5),listOf(6,7,8),listOf(0,3,6),listOf(1,4,7),listOf(2,5,8),listOf(0,4,8),listOf(2,4,6))
    private fun winner(b:CharArray,p:Char)=lines.any{b[it[0]]==p&&b[it[1]]==p&&b[it[2]]==p}
    private fun bestMove(b:CharArray):Int {for(i in b.indices)if(b[i]=='.'){b[i]='O';if(winner(b,'O')){b[i]='.';return i};b[i]='.'};for(i in b.indices)if(b[i]=='.'){b[i]='X';if(winner(b,'X')){b[i]='.';return i};b[i]='.'};if(b[4]=='.')return 4;return b.indices.first{b[it]=='.'}}
}
