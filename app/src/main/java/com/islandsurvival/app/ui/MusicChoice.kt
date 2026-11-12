package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.DayPhase
import com.islandsurvival.app.platform.Bgm

/** Which background music a screen plays (競賽版 0.60.10). */
object MusicChoice {
    fun track(signIn: Boolean, gameOver: Boolean, focusing: Boolean, tab: Tab, phase: DayPhase, vacation: Boolean = false): Bgm? = when {
        gameOver -> null // the Game Over jingle plays alone
        signIn -> Bgm.TITLE // sign-in, first launch and the story
        vacation -> Bgm.FOCUS // 度假模式: the calm one
        focusing || tab == Tab.FOCUS -> Bgm.FOCUS
        tab == Tab.SHOP -> Bgm.SHOP
        phase == DayPhase.NIGHT || phase == DayPhase.LATE_NIGHT -> Bgm.NIGHT
        else -> Bgm.ISLAND
    }
}
