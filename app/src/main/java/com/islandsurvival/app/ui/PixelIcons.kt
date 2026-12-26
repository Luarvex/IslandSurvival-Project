package com.islandsurvival.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** Full-colour pixel badges for game values and shop items (coins, streak, HP, items, gifts). */
enum class Badge(rows: List<String>) {
    COIN(listOf(
        "............", "...eeeeee...", "..eYYYYYYe..", ".eYYyyyYYYe.", ".eYyYYYYYYe.", ".eYyYeeYYYe.",
        ".eYyYeeYYYe.", ".eYYYYYYYYe.", ".eYYYYYYYYe.", "..eYYYYYYe..", "...eeeeee...", "............",
    )),
    /** What the island's coins look like in the research build: a pile of logs. */
    LOGS(listOf(
        "............", "....WWWW....", "...WyyyyW...", "...WyffyW...", "...WyffyW...", ".WWWWyyWWWW.",
        "WyyyyWWyyyyW", "WyffyWWyffyW", "WyffyWWyffyW", "WyyyyWWyyyyW", ".WWWW..WWWW.", "............",
    )),
    FLAME(listOf(
        ".....F......", "....FF......", "....FFF.....", "...FFfF.....", "...FFffF....", "..FFffffF...",
        "..FFfyyfFF..", ".FFfyyyyfF..", ".FFfyyyyfF..", ".FFffyyffF..", "..FFffffF...", "...FFFFF....",
    )),
    HEART(listOf(
        "............", ".RRR..RRR...", "RRrrRRRRRR..", "RrrRRRRRRR..", "RRRRRRRRRR..", "RRRRRRRRRR..",
        ".RRRRRRRR...", "..RRRRRR....", "...RRRR.....", "....RR......", "............", "............",
    )),
    STAR(listOf(
        ".....YY.....", ".....YY.....", "....YYYY....", "YYYYYyyYYYYY", ".YYYyyyyYYY.", "..YYYyyYYY..",
        "...YYYYYY...", "...YYYYYY...", "..YYY..YYY..", "..YY....YY..", ".YY......YY.", "............",
    )),
    FLAG(listOf(
        "..K.........", "..KRRRRR....", "..KRRrRRR...", "..KRRRRRRR..", "..KRRRRRR...", "..KRRRRR....",
        "..K.........", "..K.........", "..K.........", "..K.........", ".KKK........", "............",
    )),
    CHEST(listOf(
        "............", "..WWWWWWWW..", ".WwwwwwwwwW.", "WwwwwwwwwwwW", "WWWWWYYWWWWW", "WwwwwYYwwwwW",
        "WwwwwwwwwwwW", "WWWWWWWWWWWW", "WwwwwwwwwwwW", "WwwwwwwwwwwW", "WWWWWWWWWWWW", "............",
    )),
    DIAMOND(listOf(
        "............", "...NNNNNN...", "..NccCcCcN..", ".NcCCcCCcCN.", "NNNNNNNNNNNN", ".NCCcCCcCCN.",
        "..NCcCCcCN..", "...NCcCcN...", "....NCCN....", ".....NN.....", "............", "............",
    )),
    POTION(listOf(
        "....KKKK....", ".....WW.....", ".....WW.....", "....VVVV....", "...VrRRRV...", "..VRRRRRRV..",
        "..VRrRRRRV..", "..VRRRRRRV..", "..VRRRRRRV..", "...VRRRRV...", "....VVVV....", "............",
    )),
    SPROUT(listOf(
        ".....g.g....", "....gGgGg...", ".....GG.....", ".....G......", "...WWWWWW...", "..WwwwwwwW..",
        "..WwGGGGwW..", "..WwGggGwW..", "..WwGGGGwW..", "..WwwwwwwW..", "...WWWWWW...", "............",
    )),
    TICKET(listOf(
        "............", "............", "YYYYYYYYYYYY", "YyyyyYyyyyyY", "YyRRyYyyyyyY", ".yRRyYyKKKy.",
        ".yyyyYyyyyy.", "YyyyyYyKKKyY", "YyyyyYyyyyyY", "YYYYYYYYYYYY", "............", "............",
    )),
    /** 1.0.6: the 副本券 (a purple ticket with a sword; TICKET is the 休息券). */
    RAID_TICKET(listOf(
        "............", "PPPPPPPPPPPP", "PpppPpppppSP", "PppppppppSpP", "PpYpPpYpSppP", ".YYYpppYppp.",
        "PpYpPpKpYppP", "PppppKpppppP", "PpppPppppppP", "PPPPPPPPPPPP", "............", "............",
    )),
    /** 1.0.0: the force-update screen (a phone with a download arrow). */
    UPDATE(listOf(
        "..DDDDDDDD..", "..DCCCCCCD..", "..DCCggCCD..", "..DCCGGCCD..", "..DCCGGCCD..", "..DGGGGGGD..",
        "..DCGGGGCD..", "..DCCGGCCD..", "..DCCCCCCD..", "..DDDDDDDD..", "..DDDssDDD..", "..DDDDDDDD..",
    )),
    /** 1.0.0: the monthly and special passes (TICKET stays the 休息券). */
    PASS(listOf(
        "..N......N..", "...N....N...", "....NSSN....", "..PPPPPPPP..", "..PppYYppP..", "..PYYYYYYP..",
        "..PpYYYYpP..", "..PpYppYpP..", "..PppppppP..", "..PpVVVVpP..", "..PPPPPPPP..", "............",
    )),
    CHARM(listOf(
        "....KKKK....", "....K..K....", "...PPPPPP...", "...PyyyyP...", "...PyRRyP...", "...PyRRyP...",
        "...PyyyyP...", "...PyRRyP...", "...PyyyyP...", "...PPPPPP...", "....R..R....", "....R..R....",
    )),
    CROWN(listOf(
        "............", "............", "Y....Y....Y.", "YY..YYY..YY.", "YYYYYYYYYYY.", "YyYYYRYYYyY.",
        "YYYYYYYYYYY.", "YRYYYYYYYRY.", "YYYYYYYYYYY.", "eeeeeeeeeee.", "............", "............",
    )),
    FOOD(listOf(
        "............", "......WWW...", ".....WwwwW..", "....WwwwwwW.", "....WwwwwwW.", "....WwwwwW..",
        "...VWwwwW...", "..VVVWWW....", ".VV.V.......", "VV..........", ".V..........", "............",
    )),
    TEA(listOf(
        "...s..s.....", "....s..s....", "...s..s.....", "............", ".DDDDDDDD...", ".DgggggGDDD.",
        ".DGGGGGGD.D.", ".DVGGGGGD.D.", ".DVVGGGGDDD.", "..DVVVVD....", ".DDDDDDDDD..", "............",
    )),
    MAGNET(listOf(
        "............", "..ss....ss..", "..ss....ss..", "..RR....RR..", "..RR....RR..", "..RR....RR..",
        "..RRr...RR..", "..RRRr.RRR..", "...RRRRRR...", "....RRRR....", "............", "............",
    )),
    BOOK(listOf(
        "............", "..NNNNNNNN..", ".NCCCCCCCN..", ".NCYYYYCCN..", ".NCCCCCCCN..", ".NCYYYCCCN..",
        ".NCCCCCCCN..", ".NCCCCCCCN..", ".NCCCCCCCN..", ".NNNNNNNNNN.", ".NVVVVVVVVN.", "..NNNNNNNN..",
    )),
    SHIELD(listOf(
        "............", ".NNNNNNNNNN.", ".NCCCCYCCCN.", ".NCCCCYCCCN.", ".NCCYYYYYCN.", ".NCCCCYCCCN.",
        ".NCCCCYCCCN.", "..NCCCYCCN..", "..NCCCCCCN..", "...NCCCCN...", "....NCCN....", ".....NN.....",
    )),
    CLOVER(listOf(
        "............", "..GG...GG...", ".GggG.GggG..", ".GgggGgggG..", "..GGgGgGG...", "....GGG.....",
        "..GGgGgGG...", ".GgggGgggG..", ".GggG.GggG..", "..GG.G.GG...", ".....G......", "....G.......",
    )),
    DROP(listOf(
        ".....C......", ".....C......", "....CCC.....", "....CCC.....", "...CcCCC....", "...CcCCC....",
        "..CcCCCCC...", "..CcCCCCC...", "..CCCCCCC...", "...CCCCC....", "....CCC.....", "............",
    )),
    LAMP(listOf(
        "............", ".....yy.....", "....yYYy....", "...DDYYDD...", "..DffffffD..", ".DffffffffD.",
        ".DffffffffD.", "DDDDDDDDDDDD", "DSSSSSSSSSSD", "DDDDDDDDDDDD", "............", "............",
    )),
    /** 1.0.0 會員勳章, bronze (domain/Roles.kt MemberMedal). */
    MEMBER_MEDAL_1(listOf(
        "..RR....RR..", "...RR..RR...", "....RRRR....", ".....RR.....", "....KKKK....", "...KWWWWK...",
        "..KWWwWWWK..", "..KWwwwWWK..", "..KWWwWWWK..", "...KWWWWK...", "....KKKK....", "............",
    )),
    /** 1.0.0 會員勳章, silver (domain/Roles.kt MemberMedal). */
    MEMBER_MEDAL_2(listOf(
        "..NN....NN..", "...NN..NN...", "....NNNN....", ".....NN.....", "....DDDD....", "...DSSSSD...",
        "..DSSsSSSD..", "..DSsssSSD..", "..DSSsSSSD..", "...DSSSSD...", "....DDDD....", "............",
    )),
    /** 1.0.0 會員勳章, gold (domain/Roles.kt MemberMedal). */
    MEMBER_MEDAL_3(listOf(
        "..RR....RR..", "...RR..RR...", "....RRRR....", ".....RR.....", "....eeee....", "...eYYYYe...",
        "..eYYyYYYe..", "..eYyyyYYe..", "..eYYyYYYe..", "...eYYYYe...", "....eeee....", "............",
    )),
    /** 1.0.0 會員勳章, platinum (domain/Roles.kt MemberMedal). */
    MEMBER_MEDAL_4(listOf(
        "..PP....PP..", "...PP..PP...", "....PPPP....", ".....PP.....", "....SSSS....", "...SssssS...",
        "..SssVsssS..", "..SsVVVssS..", "..SssVsssS..", "...SssssS...", "....SSSS....", "............",
    )),
    /** 1.0.0 會員勳章, diamond (domain/Roles.kt MemberMedal). */
    MEMBER_MEDAL_5(listOf(
        "..NN....NN..", "...NN..NN...", "....NNNN....", ".....NN.....", "....NNNN....", "...NCCCCN...",
        "..NCCcCCCN..", "..NCcccCCN..", "..NCCcCCCN..", "...NCCCCN...", "....NNNN....", "............",
    )),
    /** 1.0.0: 榮譽身份組, by the name (a gold star in a laurel). */
    GLORY(listOf(
        ".....yy.....", "....eYYe....", "eeeeYYYYeeee", ".eYYYyYYYYe.", "..eYYYYYYe..", "...eYYYYe...",
        "..eYYeeYYe..", "..eYe..eYe..", ".ee......ee.", "G..........G", ".GG......GG.", "...GGGGGG...",
    )),
    MEDAL(listOf(
        "..RR....RR..", "...RR..RR...", "....RRRR....", ".....RR.....", "....eeee....", "...eYYYYe...",
        "..eYYyYYYe..", "..eYyyyYYe..", "..eYYyYYYe..", "...eYYYYe...", "....eeee....", "............",
    )),
    COUPON(listOf(
        "............", "............", "YYYYYYYYYYYY", "YyyyyYyKyyyY", "YyyyyYyKRRyY", ".yyyyYyKRRy.",
        ".yyyyYyKyyy.", "YyyyyYyKyyyY", "YyyyyYyyyyyY", "YYYYYYYYYYYY", "............", "............",
    )),
    PILL(listOf(
        "............", "........DD..", ".......DkkD.", "......DkkkkD", ".....DkkkkkD", "....DVDkkkD.",
        "...DVVVDkD..", "..DVVVVVD...", ".DVsVVVD....", ".DVVVVD.....", "..DDDD......", "............",
    )),
    ELIXIR(listOf(
        "....KKKK....", ".....ss.....", ".....ss.....", "....ssss....", "...sPPPPs...", "..sPpPPPPs..",
        "..sPPPPPPs..", "..sPPpPPPs..", "..sPPPPPPs..", "...sPPPPs...", "....ssss....", "............",
    )),
    COINS(listOf(
        "............", "......eeee..", ".....eYYYYe.", "....eYyYYYYe", "..eeeeYYYYYe", ".eYYYYeYYYe.",
        "eYyYYYYeee..", "eYyYeeYYe...", "eYYYYYYYe...", ".eYYYYYYe...", "..eeeeee....", "............",
    )),
    ONIGIRI(listOf(
        "............", ".....VV.....", "....VVVV....", "...VVVVVV...", "...VVVVVV...", "..VVVVVVVV..",
        "..VVVVVVVV..", ".VVBBBBBBVV.", ".VVBBBBBBVV.", ".VVBBBBBBVV.", "..VVVVVVVV..", "............",
    )),
    BENTO(listOf(
        "............", "............", "KKKKKKKKKKKK", "KVVVVKRRRrRK", "KVVVVKRRRRRK", "KVVRVKKKKKKK",
        "KVVVVKggGggK", "KVVVVKgGGgGK", "KKKKKKKKKKKK", ".K........K.", "............", "............",
    )),
    CAKE(listOf(
        "......R.....", "......V.....", "....kkkkk...", "...kkVkkVk..", "..VVVVVVVVV.", "..yyyyyyyyy.",
        "..kkkkkkkkk.", "..yyyyyyyyy.", "..VVVVVVVVV.", "..yyyyyyyyy.", ".KKKKKKKKKKK", "............",
    )),
    /** 0.83.4 堆肥: a heap of dark soil with a seedling. */
    COMPOST(listOf(
        "............", "......g.....", ".....gGg....", "......G.....", "....WWWW....", "...WwKwwW...",
        "..WwwwKwwW..", "..WKwwwwKW..", ".WwwwKwwwwW.", ".WwKwwwwKwW.", "KKKKKKKKKKKK", "............",
    )),
    /** 0.83.4 有機肥料: a tied sack with a leaf on it. */
    FERTILIZER_SACK(listOf(
        "............", "...K....K...", "...KwwwwK...", "....KwwK....", "...WwwwwW...", "..WwwwwwwW..",
        "..WwwGgwwW..", "..WwGggGwW..", "..WwwGGwwW..", "..WwwwwwwW..", "...WWWWWW...", "............",
    )),
    /** 0.83.4 黃金沃土: rich soil glittering with gold. */
    GOLDEN_SOIL(listOf(
        ".....Y......", "....YyY.....", ".....Y...Y..", "........YyY.", "....WWWW.Y..", "...WwYwwW...",
        "..WwwwwYwW..", "..WYwwwwwW..", ".WwwwYwwwYW.", ".WwYwwwwwwW.", "KKKKKKKKKKKK", "............",
    )),
    /** Vacation ticket: a beach umbrella on the sand. */
    VACATION(listOf(
        "........Y...", "...RRVVRRY..", "..RRVVRRVV..", ".RRVVRRVVRR.", "RRVVRRVVRRVV", "......t.....",
        "......t.....", "......t.....", "..BB..t.....", ".BbBB.t.....", "EEEEEEEEEEEE", "EeEEEEEEEeEE",
    )),
    GIFT(listOf(
        "...RR..RR...", "..R..RR..R..", "...RRRRRR...", ".PPPPRRPPPP.", ".PPPPRRPPPP.", ".pppPRRPppp.",
        "..PPPRRPPP..", "..PPPRRPPP..", "..PPPRRPPP..", "..PPPRRPPP..", "..PPPRRPPP..", "............",
    )),
    ;

    val grid: List<String> = rows.map { it.padEnd(12, '.').take(12) }

    companion object {
        /** The coins one builds with. */
        val MONEY: Badge get() = if (com.islandsurvival.app.domain.Exp.on) LOGS else COIN

        val palette = mapOf(
            'Y' to Color(0xFFFFC83D), 'y' to Color(0xFFFFF1A8), 'e' to Color(0xFFC07A12),
            'F' to Color(0xFFF4511E), 'f' to Color(0xFFFFA726),
            'R' to Color(0xFFE53935), 'r' to Color(0xFFFFCDD2), 'K' to Color(0xFF5D4037),
            'W' to Color(0xFF8D5A2B), 'w' to Color(0xFFB07A44),
            'N' to Color(0xFF1565C0), 'C' to Color(0xFF4FC3F7), 'c' to Color(0xFFE1F5FE), 'V' to Color(0xFFFAFAFA),
            'G' to Color(0xFF2E7D32), 'g' to Color(0xFF81C784), 'P' to Color(0xFF7E57C2),
            'D' to Color(0xFF37474F), 'S' to Color(0xFF90A4AE), 's' to Color(0xFFECEFF1), 'p' to Color(0xFFD1C4E9),
            'k' to Color(0xFFF48FB1), 'B' to Color(0xFF212121),
        )
    }
}

@Composable
fun BadgeIcon(badge: Badge, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = IconSize.md) {
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image }
    } else {
        Modifier
    }
    Canvas(modifier.size(size).then(semantics)) {
        val px = this.size.width / 12f
        badge.grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                val color = Badge.palette[c] ?: return@forEachIndexed
                drawRect(color, Offset(x * px, y * px), Size(px + 0.5f, px + 0.5f))
            }
        }
    }
}
