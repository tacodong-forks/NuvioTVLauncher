package com.nuvio.tv.livetv.sports

import com.nuvio.tv.livetv.model.EpgProgram
import com.nuvio.tv.livetv.model.LiveChannel
import com.nuvio.tv.livetv.sports.SportsCatalog.hasWord
import com.nuvio.tv.livetv.sports.SportsCatalog.norm
import com.nuvio.tv.livetv.sports.SportsMatcher.Terms
import com.nuvio.tv.livetv.sports.SportsMatcher.Companion.GENERIC_EVENT_WORDS
import com.nuvio.tv.livetv.sports.SportsMatcher.Companion.HOUR
import com.nuvio.tv.livetv.sports.SportsMatcher.Companion.MATCHUP
import com.nuvio.tv.livetv.sports.SportsMatcher.Companion.MANY_SPACES
import com.nuvio.tv.livetv.sports.SportsMatcher.Companion.NAME_NOISE
import com.nuvio.tv.livetv.sports.SportsMatcher.Companion.NAME_PREFIX
import com.nuvio.tv.livetv.sports.SportsMatcher.Companion.cleanTitle

/** A wrestling show's own title: starts with one of the league's names, or names the promotion. */
internal fun SportsMatcher.wrestlingTitle(title: String, league: League): Boolean {
    val t = norm(title)
    if (listOf("wwe", "aew", "tna", "njpw", "all elite wrestling", "impact wrestling").any { hasWord(t, it) }) return true
    val start = t.trim()
    return league.guideWords.any { w ->
        val n = norm(w).trim()
        start == n || start.startsWith("$n ") || start.startsWith("friday night $n") || start.startsWith("monday night $n")
    }
}
/** A channel name without "US:" and quality words, for comparing with show titles. */
internal fun SportsMatcher.nameNorm(name: String): String =
    norm(name.replace(NAME_PREFIX, "")).replace(NAME_NOISE, " ").replace(MANY_SPACES, " ")
/** Channels' and shows' names cleaned up for comparing, each worked out once: one pass meets the same ones over and over. */
internal class Names(private val matcher: SportsMatcher) {
    private inner class Station(ch: LiveChannel) {
        val is247 = com.nuvio.tv.livetv.data.LiveTvPosterResolver.is247(ch)
        val padded = matcher.nameNorm(ch.name)
        val name = padded.trim()
    }
    private inner class Title(title: String) {
        val name = matcher.nameNorm(SportsMatcher.cleanTitle(title)).trim()
        val matchup by lazy(LazyThreadSafetyMode.NONE) {
            MATCHUP.containsMatchIn(" " + norm(title.replace("@", " at ")).trim() + " ")
        }
    }
    private val stations = HashMap<String, Station>()
    private val titles = HashMap<String, Title>()

    private fun station(ch: LiveChannel) = stations.getOrPut(ch.key) { Station(ch) }
    fun of(ch: LiveChannel): String = station(ch).padded

    /**
     * Not a real broadcast of a game or show: a 24/7 channel, a block of 6 hours or more, or a
     * listing that's just the channel's own name ("CINE PRO NXT" on CINE PRO NXT).
     */
    fun fillerOrLoop(ch: LiveChannel, p: EpgProgram): Boolean {
        val station = station(ch)
        if (station.is247) return true
        if (p.stopMs - p.startMs >= 6 * HOUR) return true
        val title = titles.getOrPut(p.title) { Title(p.title) }
        val t = title.name
        val c = station.name
        if (t.isEmpty() || c.isEmpty()) return t.isEmpty()
        if (t == c) return true
        // The listing repeats the whole (multi-word) channel name: filler ("CINE PRO NXT"). But a
        // team's own channel ("ATLANTA HAWKS") showing its game ("Atlanta Hawks @ Orlando
        // Magic") is a real game, not the channel's name repeated.
        return c.contains(' ') && c.length >= 8 && " $t ".contains(" $c ") && !title.matchup
    }
}

internal fun SportsMatcher.termsFor(ev: SportsEvent): Terms {
    val league = SportsCatalog.league(ev.leagueId)
    val leagueWords = league?.guideWords.orEmpty().map { norm(it).trim() }.filter { it.length >= 2 }
    val away = ev.away
    val home = ev.home
    if (league != null && away != null && home != null) {
        val (a, aw) = SportsCatalog.teamNames(away.team, league)
        val (b, bw) = SportsCatalog.teamNames(home.team, league)
        fun ab(t: TeamInfo) = norm(t.abbr).trim().takeIf { it.length in 2..4 }
        return Terms(a, aw, b, bw, ab(away.team), ab(home.team), leagueWords, emptyList(), (a + b).distinct())
    }
    // A wrestling show: its own name ("RAW #1743" -> "raw", "SmackDown", "NXT"), so a channel
    // called "LIVE EVENT 01 - WWE Monday Night RAW" is found.
    if (league?.sport == Sport.WRESTLING) {
        val show = norm(wrestlingHeadline(ev.title)).trim()
        val words = listOf(show).filter { it.length >= 3 }
        if (words.isNotEmpty()) return Terms(emptyList(), emptyList(), emptyList(), emptyList(), null, null, leagueWords, words, (words + leagueWords).distinct())
    }
    // One event (a race, a fight card, a tournament): its own words ("mexico city", "pantoja").
    val core = norm(ev.title).trim()
        .split(" vs ", " v ", " at ")
        .flatMap { part -> listOf(part.trim()) + part.trim().split(' ').filter { it.length >= 5 } }
        .map { it.trim() }
        .filter { it.length >= 4 && it !in GENERIC_EVENT_WORDS && leagueWords.none { lw -> lw == it } }
        .distinct()
        .take(8)
    // A fight ("Canelo Álvarez vs Christian Mbilli"): event channels are named after the two
    // fighters and rarely say "Boxing", so naming both is enough.
    val fight = if (league?.sport == Sport.FIGHTING) SportsCatalog.fightSides(ev.title) else null
    return Terms(
        emptyList(), emptyList(), emptyList(), emptyList(), null, null, leagueWords, core,
        (core + leagueWords + fight?.first.orEmpty() + fight?.second.orEmpty()).filter { it.length >= 3 }.distinct(),
        fightA = fight?.first.orEmpty(),
        fightB = fight?.second.orEmpty()
    )
}
