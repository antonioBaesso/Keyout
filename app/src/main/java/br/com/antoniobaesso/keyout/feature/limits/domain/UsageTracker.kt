package br.com.antoniobaesso.keyout.feature.limits.domain

data class UsageEvent(val timeMs: Long, val kind: Kind, val packageName: String = "", val className: String = "") {
    enum class Kind {
        Resumed,
        Paused,
        Stopped,

        /** A tela apagou ou o aparelho desligou: nada mais está em uso. */
        AllClosed,

        /** O Android está avisando que o app tocado está bloqueado. Não diz qual. */
        BlockedNoticeShown,

        /** O aviso saiu da frente. */
        BlockedNoticeClosed,
    }
}

/**
 * Soma ao uso em [base] o tempo de cada app em [day] a partir de [countFromMs], pelos eventos do sistema. Um app em pausa mas ainda visível
 * (janela flutuante ou tela dividida) continua contando até parar.
 */
class UsageTracker(
    val day: Day,
    private val countFromMs: Long = day.startMs,
    base: Map<String, Long> = emptyMap(),
) {
    private data class Screen(val packageName: String, val className: String)

    /** [resumedAtMs] é null se a tela só está pausada, desde [pausedAtMs]. [leaving]: uma cópia pausada que ainda vai parar. */
    private data class Visible(val resumedAtMs: Long?, val leaving: Boolean, val pausedAtMs: Long = 0)

    private val visible = mutableMapOf<Screen, Visible>()
    private val openSince = mutableMapOf<String, Long>()
    private val totals = base.toMutableMap()
    private var recent = emptySet<UsageEvent>()
    private var noticeClosedAtMs: Long? = null
    private var allClosedAtMs: Long? = null

    val open: Set<String> get() = openSince.keys.toSet()

    /** Apps com a tela em uso, sem os que estão só visíveis, em pausa. */
    val resumed: Set<String> get() = visible.filterValues { it.resumedAtMs != null }.keys.map { it.packageName }.toSet()

    /**
     * Apps em pausa há um tempo e ainda visíveis, como um vídeo em janela flutuante. A espera descarta os que só
     * estão sendo cobertos por outra tela e ainda vão parar.
     */
    fun floating(nowMs: Long): Set<String> = visible.entries.groupBy({ it.key.packageName }, { it.value })
        .filterValues { screens -> screens.all { it.resumedAtMs == null && nowMs - it.pausedAtMs >= FLOATING_MS } }.keys

    /** Os eventos podem chegar atrasados: a mesma janela pode ser relida, e os repetidos são ignorados. */
    fun add(events: List<UsageEvent>) {
        events.filterNot { it in recent }.forEach(::add)
        recent = events.toSet()
    }

    private fun add(event: UsageEvent) {
        val screen = Screen(event.packageName, event.className)
        when (event.kind) {
            UsageEvent.Kind.Resumed -> {
                visible[screen] = Visible(event.timeMs, leaving = visible[screen] != null)
                openSince.getOrPut(event.packageName) { event.timeMs }
            }
            UsageEvent.Kind.Paused -> if (screen in visible) visible[screen] = Visible(null, leaving = true, event.timeMs)
            // Pode ser a cópia antiga de uma tela reaberta. Um app que trava também para sem passar pela pausa.
            UsageEvent.Kind.Stopped -> if (visible[screen].isReplacedAt(event.timeMs)) {
                visible[screen] = visible.getValue(screen).copy(leaving = false)
            } else {
                visible -= screen
                if (visible.keys.none { it.packageName == event.packageName }) close(event.packageName, event.timeMs)
            }
            UsageEvent.Kind.AllClosed -> {
                visible.clear()
                noticeClosedAtMs = null // o aviso saiu porque a tela apagou
                allClosedAtMs = event.timeMs
                open.forEach { close(it, event.timeMs) }
            }
            UsageEvent.Kind.BlockedNoticeShown -> noticeClosedAtMs = null
            UsageEvent.Kind.BlockedNoticeClosed -> if (event.timeMs >= countFromMs && !isScreenOffAt(event.timeMs)) {
                noticeClosedAtMs = event.timeMs
            }
        }
    }

    fun usedMs(nowMs: Long): Map<String, Long> = (totals.keys + openSince.keys).associateWith {
        (totals[it] ?: 0) + (openSince[it]?.let { since -> insideDay(since, nowMs) } ?: 0)
    }.filterValues { it > 0 }

    /**
     * Recomeça em [fromMs] depois de uma mudança na hora do aparelho, com os mesmos apps abertos. O tempo já
     * somado entra em [base], em vez de ser relido: os eventos antigos foram deslocados e podem ter saído do dia.
     */
    fun restart(day: Day, fromMs: Long, base: Map<String, Long>) = UsageTracker(day, fromMs, base).also {
        it.visible += visible
        openSince.keys.forEach { app -> it.openSince[app] = fromMs }
    }

    /**
     * Se um aviso de app bloqueado foi fechado desde a última resposta positiva. Espera [NOTICE_SETTLE_MS] porque
     * girar a tela fecha e reabre o aviso, e apagá-la também o fecha.
     */
    fun takeNotice(nowMs: Long): Boolean {
        val closedAt = noticeClosedAtMs ?: return false
        if (nowMs - closedAt < NOTICE_SETTLE_MS) return false
        noticeClosedAtMs = null
        return true
    }

    /** Descarta avisos antigos, de antes de o monitoramento começar. */
    fun dropNotice() {
        noticeClosedAtMs = null
    }

    /** O fechamento pode ser registrado logo depois de a tela apagar. */
    private fun isScreenOffAt(timeMs: Long) = allClosedAtMs?.let { timeMs - it in 0..NOTICE_SETTLE_MS } == true

    private fun Visible?.isReplacedAt(timeMs: Long) =
        this?.resumedAtMs != null && leaving && timeMs - resumedAtMs < REPLACE_MS

    private fun close(packageName: String, atMs: Long) {
        val since = openSince.remove(packageName) ?: return
        totals[packageName] = (totals[packageName] ?: 0) + insideDay(since, atMs)
    }

    private fun insideDay(fromMs: Long, toMs: Long) =
        (toMs.coerceAtMost(day.endMs) - fromMs.coerceAtLeast(maxOf(day.startMs, countFromMs))).coerceAtLeast(0)

    companion object {
        /** A cópia antiga para logo depois de a nova aparecer. */
        private const val REPLACE_MS = 10_000L

        const val NOTICE_SETTLE_MS = 500L
        const val FLOATING_MS = 3_000L
    }
}
