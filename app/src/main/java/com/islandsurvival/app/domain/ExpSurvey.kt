package com.islandsurvival.app.domain

import org.json.JSONArray
import org.json.JSONObject

/** PRE right after the code (sending it starts the participant's 21 days), POST when they are over. */
enum class ExpSurveyKind { PRE, POST }

enum class ExpAsk { SINGLE, MULTI, SCALE, TEXT }

/**
 * One question. The answer kept is the option's Chinese text (SINGLE), a list of them (MULTI),
 * 1–5 (SCALE) or what was typed (TEXT). The admin site names the columns by [id].
 */
class ExpQuestion(
    val id: String, val text: Txt, val ask: ExpAsk, val options: List<Txt> = emptyList(),
    val optional: Boolean = false,
    /** Can't go together with any other option ("none of these"). */
    val alone: Txt? = null,
    /** Odd participants see the first two options the other way round. */
    val swap: Boolean = false,
) {
    fun optionsFor(no: Int): List<Txt> = if (swap && no % 2 == 1) listOf(options[1], options[0]) + options.drop(2) else options

    fun answered(a: JSONObject): Boolean = optional || when (ask) {
        ExpAsk.MULTI -> (a.optJSONArray(id)?.length() ?: 0) > 0
        ExpAsk.SCALE -> a.optInt(id) in 1..5
        else -> a.optString(id).isNotBlank()
    }

    /** What the answers are after [option] of a MULTI question was tapped. */
    fun toggled(a: JSONObject, option: Txt): JSONArray {
        val old = a.optJSONArray(id)?.let { l -> (0 until l.length()).map { l.getString(it) } }.orEmpty()
        val new = when {
            option.zh in old -> old - option.zh
            option == alone -> listOf(option.zh)
            else -> old - setOfNotNull(alone?.zh) + option.zh
        }
        return JSONArray(new)
    }
}

/** [noBack]: once here, the pages before it can't be changed any more. */
class ExpSurveyPage(val title: Txt, val intro: Txt?, val questions: List<ExpQuestion>, val noBack: Boolean = false, val shown: (JSONObject) -> Boolean = { true })

object ExpSurvey {
    private fun one(id: String, text: Txt, vararg o: Txt, swap: Boolean = false) = ExpQuestion(id, text, ExpAsk.SINGLE, o.toList(), swap = swap)
    private fun many(id: String, text: Txt, alone: Txt, vararg o: Txt) = ExpQuestion(id, text, ExpAsk.MULTI, o.toList() + alone, alone = alone)
    private fun scale(id: String, zh: String, en: String) = ExpQuestion(id, Txt(zh, en), ExpAsk.SCALE)

    private val focus = ExpSurveyPage(
        Txt("讀書時的狀況", "When you study"), Txt("請依照最近兩週的情況回答。", "Think of the last two weeks."),
        listOf(
            scale("f1", "讀書時，我常忍不住想看手機。", "When studying, I often can’t resist looking at my phone."),
            scale("f2", "手機一有通知，我就想馬上看。", "When a notification comes, I want to look at once."),
            scale("f3", "我能照自己預定的時間專心讀完。", "I can stay focused for as long as I planned."),
            scale("f4", "我常在讀書計畫還沒完成時就放棄。", "I often give up before finishing what I planned to study."),
            scale("f5", "讀書時，我很容易分心。", "I’m easily distracted when studying."),
            scale("f6", "我對自己目前的專注程度感到滿意。", "I’m satisfied with how well I focus now."),
        ),
    )

    val pre = listOf(
        ExpSurveyPage(
            Txt("基本資料", "About you"), null,
            listOf(
                one("grade", Txt("你的年級", "Your grade"), Txt("國一", "Grade 7"), Txt("國二", "Grade 8"), Txt("國三", "Grade 9"), Txt("高一", "Grade 10"), Txt("高二", "Grade 11"), Txt("高三", "Grade 12")),
                one("sex", Txt("你的性別", "Your gender"), Txt("男", "Male"), Txt("女", "Female"), Txt("其他", "Other"), Txt("不願透露", "Prefer not to say")),
            ),
        ),
        ExpSurveyPage(
            Txt("使用手機的習慣", "Your phone habits"), null,
            listOf(
                one("phone_hours", Txt("平日（星期一到五）你每天大約用手機多久？", "On weekdays, about how long do you use your phone a day?"), Txt("少於 1 小時", "Under 1 hour"), Txt("1～2 小時", "1–2 hours"), Txt("2～4 小時", "2–4 hours"), Txt("4～6 小時", "4–6 hours"), Txt("超過 6 小時", "Over 6 hours")),
                one("phone_place", Txt("讀書時，手機通常放在哪裡？", "Where is your phone when you study?"), Txt("手邊或桌上", "Within reach"), Txt("同一個房間，但拿不到", "Same room, out of reach"), Txt("別的房間或交給別人", "Another room, or with someone else"), Txt("不一定", "It varies")),
                one("pickups", Txt("最近一次讀書時，大約每 30 分鐘會拿起手機幾次？", "The last time you studied, how often did you pick up your phone per 30 minutes?"), Txt("0 次", "Never"), Txt("1～2 次", "1–2 times"), Txt("3～5 次", "3–5 times"), Txt("6 次以上", "6 or more")),
                one("games", Txt("你多常玩手機遊戲？", "How often do you play phone games?"), Txt("幾乎不玩", "Hardly ever"), Txt("每週 1～2 天", "1–2 days a week"), Txt("每週 3～5 天", "3–5 days a week"), Txt("幾乎每天", "Almost daily")),
                many("tools", Txt("你用過哪些幫助專注的工具？（可複選）", "Which focus tools have you used? (any number)"), Txt("都沒有用過", "None"), Txt("手機內建的專注模式", "The phone’s focus mode"), Txt("番茄鐘或計時器", "A pomodoro or other timer"), Txt("Forest", "Forest"), Txt("其他", "Other")),
            ),
        ),
        focus,
    )

    private val HAS_COINS = Txt("有", "Yes")

    val post = listOf(
        focus,
        ExpSurveyPage(
            Txt("使用 App 的感受", "Using the app"), Txt("請依照實際的感受回答，說不好用也沒關係。", "Please be honest; saying it was bad is fine."),
            listOf(
                scale("easy", "這個 App 很容易使用。", "The app is easy to use."),
                scale("fun", "使用這個 App 很有趣。", "Using the app is fun."),
                scale("pressure", "使用這個 App 讓我有壓力。", "Using the app puts pressure on me."),
                scale("helps", "這個 App 幫助我撐到設定的時間。", "The app helps me last the time I set."),
                scale("again", "實驗結束後，我還想繼續使用類似的 App。", "After the study I’d like to keep using an app like this."),
                many("quit_why", Txt("如果你曾經中途放棄，最常見的原因是？（可複選）", "If you ever gave up midway, why? (any number)"), Txt("我沒有中途放棄過", "I never gave up midway"), Txt("想用手機", "I wanted to use my phone"), Txt("有急事或被打斷", "Something urgent, or an interruption"), Txt("時間設太長", "I set it too long"), Txt("累了或不想讀了", "Tired, or didn’t feel like studying"), Txt("App 出問題", "A problem with the app"), Txt("其他", "Other")),
                ExpQuestion("guess", Txt("你覺得這個實驗想知道什麼？猜猜看就好（可以不填）", "What do you think this study wants to find out? Just guess (optional)"), ExpAsk.TEXT, optional = true),
            ),
        ),
        ExpSurveyPage(
            Txt("App 的畫面", "The app’s screens"), Txt("請回想實驗後半段的畫面。", "Think back to the later part of the study."),
            listOf(one("coins", Txt("你的 App 裡有沒有鑽石？", "Did your app have diamonds?"), HAS_COINS, Txt("沒有", "No"), Txt("不記得", "I don’t remember"))),
        ),
        ExpSurveyPage(
            Txt("關於鑽石", "About the diamonds"), null,
            listOf(
                one("coin_say", Txt("App 怎麼說明「寶庫」裡的鑽石？", "What did the app say about the diamonds in the vault?"), Txt("專注可以多加鑽石", "Focusing adds more diamonds"), Txt("專注可以少扣鑽石", "Focusing means fewer diamonds are taken"), Txt("不記得", "I don’t remember"), swap = true),
                scale("coin_lost", "我會擔心失去寶庫裡的鑽石。", "I worry about losing the diamonds in the vault."),
                scale("coin_matter", "對我來說，寶庫裡的鑽石很重要。", "The diamonds in the vault matter to me."),
            ),
        ) { it.optString("coins") == HAS_COINS.zh },
        ExpSurveyPage(
            Txt("實驗期間的情況", "During the study"), null,
            listOf(
                many("happened", Txt("實驗期間，你遇過哪些情況？（可複選）", "Did any of these happen during the study? (any number)"), Txt("都沒有", "None"), Txt("段考或重要考試", "Midterms or an important exam"), Txt("生病或請假好幾天", "Ill or away for several days"), Txt("App 故障或閃退", "The app broke or crashed"), Txt("換手機或重新安裝 App", "Changed phones or reinstalled the app"), Txt("有讀書，但常忘記打開 App", "Studied but often forgot to open the app")),
                one("seen_others", Txt("你有沒有看過其他參加者的 App 畫面，或討論過畫面哪裡不同？", "Did you see another participant’s app, or talk about how the screens differ?"), Txt("有", "Yes"), Txt("沒有", "No")),
                ExpQuestion("comment", Txt("還有什麼想告訴我們的嗎？（可以不填）", "Anything else to tell us? (optional)"), ExpAsk.TEXT, optional = true),
            ),
        ),
        // Shows both rules, so it comes last and nothing before it can be changed afterwards.
        ExpSurveyPage(
            Txt("最後一題：想像一下", "Last one: imagine"), Txt("這是想像的情況，跟你用過的 App 不一定一樣。鑽石在結束時有用處，越多越好。", "This is made up and may differ from the app you used. Diamonds are useful at the end; more is better."),
            listOf(
                one("rule_pick", Txt("下面兩種規則，哪一種會讓你更想專注？", "Which of these rules would make you want to focus more?"), Txt("從 0 開始，每天有專注就加鑽石", "Start with 0; focusing each day adds diamonds"), Txt("一開始就有 10,080 鑽石，每天沒專注就扣", "Start with 10,080 diamonds; not focusing takes some each day"), Txt("兩種差不多", "About the same"), swap = true),
                ExpQuestion("rule_why", Txt("為什麼？（可以不填）", "Why? (optional)"), ExpAsk.TEXT, optional = true),
            ),
            noBack = true,
        ),
    )

    const val MAX_TEXT = 500

    fun pages(kind: ExpSurveyKind): List<ExpSurveyPage> = if (kind == ExpSurveyKind.PRE) pre else post

    /** Only the questions that were asked: going back and changing 有 to 沒有 drops the coin answers. */
    fun final(kind: ExpSurveyKind, a: JSONObject): JSONObject {
        val out = JSONObject()
        pages(kind).filter { it.shown(a) }.flatMap { it.questions }.forEach { q -> if (a.has(q.id) && a.get(q.id).toString().isNotBlank()) out.put(q.id, a.get(q.id)) }
        return out
    }
}
